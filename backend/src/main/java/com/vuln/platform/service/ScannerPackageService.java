package com.vuln.platform.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import lombok.Generated;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScannerPackageService {
   private static final Set<String> ALLOWED_EXT = Set.of("zip", "gz", "tgz");
   private static final long MAX_BYTES = 209715200L;
   private static final String STORED_NAME = "package.bin";
   private static final String META_NAME = "meta.json";
   private static final String STAMP_NAME = ".package-stamp";
   private static final String KIND = "sonar-scanner";
   private final ObjectMapper objectMapper;
   @Value("${vuln.storage.dir:./data}")
   private String storageDir;
   @Value("${vuln.sonar.scanner-home:}")
   private String externalScannerHome;

   public Map<String, Object> info() {
      Map<String, Object> meta = this.readMeta();
      Map<String, Object> out = new LinkedHashMap<>();
      out.put("kind", "sonar-scanner");
      out.put("scope", "builtin");
      boolean present = Files.isRegularFile(this.packagePath());
      out.put("present", present);
      out.put("originalFileName", meta.get("packageFileName"));
      out.put("version", meta.get("version"));
      out.put("notes", meta.get("notes"));
      out.put("sizeBytes", meta.get("sizeBytes"));
      out.put("uploadedAt", meta.get("uploadedAt"));
      if (present) {
         try {
            out.put("sizeBytes", Files.size(this.packagePath()));
         } catch (IOException var5) {
         }
      }

      out.put("runtimeReady", Files.isDirectory(this.runtimeDir()) && findScannerHome(this.runtimeDir()) != null);
      return out;
   }

   public boolean packagePresent() {
      return Files.isRegularFile(this.packagePath());
   }

   public boolean scannerAvailable() {
      return this.resolveExternalScannerHome() != null ? true : this.packagePresent();
   }

   public synchronized Path ensureScannerHome() {
      Path external = this.resolveExternalScannerHome();
      if (external != null) {
         return external;
      } else if (!Files.isRegularFile(this.packagePath())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "尚未上传平台内置 Scanner 安装包，请先在「集成配置」上传，或通过 VULN_SONAR_SCANNER_HOME 指定本机 Scanner");
      } else {
         Path runtime = this.runtimeDir();
         Path stampFile = runtime.resolve(".package-stamp");

         try {
            String stamp = Files.getLastModifiedTime(this.packagePath()).toMillis() + ":" + Files.size(this.packagePath());
            if (Files.isRegularFile(stampFile) && stamp.equals(Files.readString(stampFile).trim())) {
               Path home = findScannerHome(runtime);
               if (home != null) {
                  finishUnixScanner(home);
                  return home;
               }
            }

            Path existing = findScannerHome(runtime);
            if (existing != null && Files.isRegularFile(existing.resolve("bin").resolve("sonar-scanner.bat"))) {
               Files.createDirectories(runtime);
               Files.writeString(stampFile, stamp);
               finishUnixScanner(existing);
               return existing;
            } else {
               Path staging = this.runtimeDir().resolveSibling("runtime-staging-" + System.currentTimeMillis());
               deleteRecursive(staging);
               Files.createDirectories(staging);

               Path var9;
               try {
                  this.extractPackage(this.packagePath(), this.metaFileNameHint(), staging);
                  Path stagedHome = findScannerHome(staging);
                  if (stagedHome == null) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Scanner 安装包解压后未找到 bin/sonar-scanner，请确认上传的是官方 sonar-scanner-cli 包");
                  }

                  deleteRecursive(runtime);
                  Files.move(staging, runtime, StandardCopyOption.REPLACE_EXISTING);
                  Files.writeString(runtime.resolve(".package-stamp"), stamp);
                  Path home = findScannerHome(runtime);
                  if (home == null) {
                     throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Scanner runtime 切换失败");
                  }

                  finishUnixScanner(home);
                  var9 = home;
               } finally {
                  deleteRecursive(staging);
               }

               return var9;
            }
         } catch (ResponseStatusException var15) {
            throw var15;
         } catch (IOException var16) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Scanner 安装包解压失败: " + var16.getMessage());
         }
      }
   }

   private Path resolveExternalScannerHome() {
      if (this.externalScannerHome != null && !this.externalScannerHome.isBlank()) {
         Path p = Path.of(this.externalScannerHome.trim()).toAbsolutePath().normalize();
         return isScannerHome(p) ? p : null;
      } else {
         return null;
      }
   }

   private static boolean isScannerHome(Path p) {
      return p != null
         && Files.isDirectory(p)
         && (Files.isRegularFile(p.resolve("bin").resolve("sonar-scanner.bat")) || Files.isRegularFile(p.resolve("bin").resolve("sonar-scanner")));
   }

   private String metaFileNameHint() {
      Object name = this.readMeta().get("packageFileName");
      return name == null ? "sonar-scanner.zip" : String.valueOf(name);
   }

   private void extractPackage(Path archive, String originalName, Path dest) throws IOException {
      String lower = originalName.toLowerCase(Locale.ROOT);
      if (!lower.endsWith(".tar.gz") && !lower.endsWith(".tgz") && !lower.endsWith(".gz")) {
         extractZip(archive, dest);
      } else {
         extractTarGz(archive, dest);
      }
   }

   private static void finishUnixScanner(Path home) throws IOException {
      if (home != null && !isWindows()) {
         markBinExecutables(home);
         if (Files.isRegularFile(Path.of("/etc/alpine-release"))) {
            disableEmbeddedJre(home);
         }
      }
   }

   private static boolean isWindows() {
      return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
   }

   private static void markBinExecutables(Path home) throws IOException {
      List<Path> bins = new ArrayList<>();
      collectRegularFiles(home.resolve("bin"), bins);
      collectRegularFiles(home.resolve("jre").resolve("bin"), bins);
      Path jspawn = home.resolve("jre").resolve("lib").resolve("jspawnhelper");
      if (Files.isRegularFile(jspawn)) {
         bins.add(jspawn);
      }

      for (Path file : bins) {
         String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
         if (!name.endsWith(".bat") && !name.endsWith(".cmd") && !name.endsWith(".dll")) {
            try {
               HashSet<PosixFilePermission> perms = new HashSet<>(Files.getPosixFilePermissions(file));
               perms.add(PosixFilePermission.OWNER_EXECUTE);
               perms.add(PosixFilePermission.GROUP_EXECUTE);
               perms.add(PosixFilePermission.OTHERS_EXECUTE);
               Files.setPosixFilePermissions(file, perms);
            } catch (UnsupportedOperationException var7) {
               return;
            }
         }
      }
   }

   private static void collectRegularFiles(Path dir, List<Path> out) throws IOException {
      if (Files.isDirectory(dir)) {
         try (Stream<Path> stream = Files.list(dir)) {
            for (Path file : stream.toList()) {
               if (Files.isRegularFile(file)) {
                  out.add(file);
               }
            }
         }
      }
   }

   private static void disableEmbeddedJre(Path home) throws IOException {
      Path bin = home.resolve("bin");
      if (Files.isDirectory(bin)) {
         try (Stream<Path> stream = Files.list(bin)) {
            for (Path script : stream.toList()) {
               String name = script.getFileName().toString();
               if (name.startsWith("sonar-scanner") && !name.endsWith(".bat")) {
                  String text = Files.readString(script);
                  String updated = text.replace("use_embedded_jre=true", "use_embedded_jre=false");
                  if (!updated.equals(text)) {
                     Files.writeString(script, updated);
                  }
               }
            }
         }
      }
   }

   private static void extractZip(Path archive, Path dest) throws IOException {
      try {
         ZipFile zip = new ZipFile(archive.toFile());
         ZipFile secondary = zip;

         try {
            Enumeration<? extends ZipEntry> entries = zip.entries();

            while (entries.hasMoreElements()) {
               ZipEntry entry = entries.nextElement();
               Path target = safeResolve(dest, entry.getName());
               if (entry.isDirectory()) {
                  Files.createDirectories(target);
               } else {
                  Files.createDirectories(target.getParent());
                  Path tmp = target.resolveSibling(target.getFileName().toString() + ".extracting");

                  try (InputStream in = zip.getInputStream(entry)) {
                     Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
                  }

                  try {
                     Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                  } catch (IOException var14) {
                     Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                  }
               }
            }
         } catch (Throwable var16) {
            if (zip != null) {
               try {
                  secondary.close();
               } catch (Throwable var12) {
                  var16.addSuppressed(var12);
               }
            }

            throw var16;
         }

         if (zip != null) {
            zip.close();
         }
      } catch (IOException var17) {
         try {
            extractWithSystemTar(archive, dest);
         } catch (IOException var11) {
            var17.addSuppressed(var11);
            throw var17;
         }
      }
   }

   private static void extractWithSystemTar(Path archive, Path dest) throws IOException {
      ProcessBuilder pb = new ProcessBuilder("tar", "-xf", archive.toAbsolutePath().toString(), "-C", dest.toAbsolutePath().toString());
      pb.redirectErrorStream(true);
      Process p = pb.start();
      String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

      int code;
      try {
         code = p.waitFor();
      } catch (InterruptedException var7) {
         Thread.currentThread().interrupt();
         throw new IOException("解压被中断", var7);
      }

      if (code != 0) {
         throw new IOException("tar 解压失败: " + out);
      }
   }

   private static void extractTarGz(Path archive, Path dest) throws IOException {
      extractWithSystemTar(archive, dest);
   }

   private static Path safeResolve(Path dest, String entryName) throws IOException {
      Path target = dest.resolve(entryName).normalize();
      if (!target.startsWith(dest.normalize())) {
         throw new IOException("非法压缩条目: " + entryName);
      } else {
         return target;
      }
   }

   static Path findScannerHome(Path runtime) {
      if (runtime != null && Files.isDirectory(runtime)) {
         try {
            Path var2;
            try (Stream<Path> stream = Files.walk(runtime, 4)) {
               var2 = stream.filter(x$0 -> Files.isDirectory(x$0))
                  .filter(
                     p -> Files.isRegularFile(p.resolve("bin").resolve("sonar-scanner")) || Files.isRegularFile(p.resolve("bin").resolve("sonar-scanner.bat"))
                  )
                  .findFirst()
                  .orElse(null);
            }

            return var2;
         } catch (IOException var6) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static void deleteRecursive(Path root) throws IOException {
      if (Files.exists(root)) {
         try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
               try {
                  Files.deleteIfExists(p);
               } catch (IOException var2) {
               }
            });
         }
      }
   }

   Path runtimeDir() {
      return this.builtinDir().resolve("runtime");
   }

   public Path storageRoot() {
      return Path.of(this.storageDir).toAbsolutePath().normalize();
   }

   public Map<String, Object> upload(MultipartFile file, String version, String notes) {
      if (file != null && !file.isEmpty()) {
         if (file.getSize() > 209715200L) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "安装包不能超过 200MB");
         } else {
            String original = file.getOriginalFilename() == null ? "sonar-scanner.zip" : file.getOriginalFilename();
            String ext = extension(original);
            if (!ALLOWED_EXT.contains(ext)) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仅支持 zip / tar.gz（.gz/.tgz）安装包");
            } else {
               Path dir = this.builtinDir();

               try {
                  Files.createDirectories(dir);
                  Path target = dir.resolve("package.bin");

                  try (InputStream in = file.getInputStream()) {
                     Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                  }

                  Map<String, Object> meta = this.readMeta();
                  meta.put("packageFileName", sanitizeFileName(original));
                  meta.put("storedName", "package.bin");
                  meta.put("sizeBytes", Files.size(target));
                  meta.put("uploadedAt", OffsetDateTime.now().toString());
                  if (version != null && !version.isBlank()) {
                     meta.put("version", version.trim());
                  } else if (meta.get("version") == null) {
                     String guessed = guessVersion(original);
                     if (guessed != null) {
                        meta.put("version", guessed);
                     }
                  }

                  if (notes != null) {
                     String n = notes.trim();
                     if (n.isEmpty()) {
                        meta.remove("notes");
                     } else {
                        meta.put("notes", n);
                     }
                  }

                  this.writeMeta(meta);
                  return this.info();
               } catch (IOException var13) {
                  throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Scanner 安装包保存失败");
               }
            }
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择 Scanner 安装包文件");
      }
   }

   public Map<String, Object> updateMeta(String version, String notes) {
      Map<String, Object> meta = this.readMeta();
      if (version != null) {
         if (version.isBlank()) {
            meta.remove("version");
         } else {
            meta.put("version", version.trim());
         }
      }

      if (notes != null) {
         if (notes.isBlank()) {
            meta.remove("notes");
         } else {
            meta.put("notes", notes.trim());
         }
      }

      this.writeMeta(meta);
      return this.info();
   }

   public void delete() {
      try {
         Files.deleteIfExists(this.packagePath());
         Files.deleteIfExists(this.metaPath());
      } catch (IOException var2) {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "删除安装包失败");
      }
   }

   public Resource loadResource() {
      Path path = this.packagePath();
      if (!Files.isRegularFile(path)) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "尚未上传平台内置 Scanner 安装包");
      } else {
         return new FileSystemResource(path);
      }
   }

   public String downloadFileName() {
      Object name = this.readMeta().get("packageFileName");
      return name != null && !String.valueOf(name).isBlank() ? sanitizeFileName(String.valueOf(name)) : "sonar-scanner.zip";
   }

   private Map<String, Object> readMeta() {
      Path path = this.metaPath();
      if (!Files.isRegularFile(path)) {
         return new LinkedHashMap<>();
      } else {
         try {
            return (Map<String, Object>)this.objectMapper.readValue(path.toFile(), new TypeReference<Map<String, Object>>() {});
         } catch (IOException var3) {
            return new LinkedHashMap<>();
         }
      }
   }

   private void writeMeta(Map<String, Object> meta) {
      try {
         Files.createDirectories(this.builtinDir());
         this.objectMapper.writerWithDefaultPrettyPrinter().writeValue(this.metaPath().toFile(), meta);
      } catch (IOException var3) {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Scanner 元数据保存失败");
      }
   }

   private Path builtinDir() {
      return Path.of(this.storageDir).toAbsolutePath().normalize().resolve("scanners").resolve("builtin").resolve("sonar");
   }

   private Path packagePath() {
      return this.builtinDir().resolve("package.bin");
   }

   private Path metaPath() {
      return this.builtinDir().resolve("meta.json");
   }

   private static String extension(String name) {
      String lower = name.toLowerCase(Locale.ROOT);
      if (lower.endsWith(".tar.gz")) {
         return "gz";
      } else {
         int i = lower.lastIndexOf(46);
         return i < 0 ? "" : lower.substring(i + 1);
      }
   }

   private static String sanitizeFileName(String name) {
      String n = name.replace('\\', '/');
      int slash = n.lastIndexOf(47);
      if (slash >= 0) {
         n = n.substring(slash + 1);
      }

      n = n.replaceAll("[^a-zA-Z0-9._\\-]", "_");
      return n.isBlank() ? "sonar-scanner.zip" : n;
   }

   private static String guessVersion(String fileName) {
      Matcher m = Pattern.compile("(\\d+\\.\\d+(?:\\.\\d+)?(?:\\.\\d+)?)").matcher(fileName);
      return m.find() ? m.group(1) : null;
   }

   @Generated
   public ScannerPackageService(final ObjectMapper objectMapper) {
      this.objectMapper = objectMapper;
   }
}
