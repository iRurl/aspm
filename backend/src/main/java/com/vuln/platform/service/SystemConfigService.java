package com.vuln.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vuln.platform.domain.SystemConfig;
import com.vuln.platform.license.LicenseCrypto;
import com.vuln.platform.repository.SystemConfigRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.crypto.SecretKey;
import lombok.Generated;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SystemConfigService {
   public static final long CONFIG_ID = 1L;
   private static final Set<String> LOGO_EXT = Set.of("png", "jpg", "jpeg", "gif", "webp");
   private static final Set<String> LICENSE_EXT = Set.of("lic", "txt");
   private final SystemConfigRepository systemConfigRepository;
   private final ObjectMapper objectMapper;
   @Value("${vuln.storage.dir:./data}")
   private String storageDir;
   @Value("${vuln.license.aes-key:}")
   private String licenseAesKey;

   @Transactional
   public SystemConfig save(SystemConfig cfg) {
      cfg.setUpdatedAt(OffsetDateTime.now());
      return (SystemConfig)this.systemConfigRepository.save(cfg);
   }

   @Transactional(
      readOnly = true
   )
   public SystemConfig require() {
      return (SystemConfig)this.systemConfigRepository
         .findById(1L)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "系统配置未初始化"));
   }

   public Map<String, Object> toBranding(SystemConfig cfg) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("productName", cfg.getProductName());
      m.put("productVersion", cfg.getProductVersion());
      m.put("productIntro", cfg.getProductIntro() == null ? "" : cfg.getProductIntro());
      m.put("logoUrl", cfg.getLogoFileName() != null && !cfg.getLogoFileName().isBlank() ? "/api/v1/system/branding/logo" : null);
      return m;
   }

   @Transactional(
      readOnly = true
   )
   public boolean isLicenseValid() {
      return "ACTIVE".equals(resolveLicenseStatus(this.require()));
   }

   public Map<String, Object> toAdminView(SystemConfig cfg) {
      Map<String, Object> m = new LinkedHashMap<>(this.toBranding(cfg));
      m.put("hasLogo", cfg.getLogoFileName() != null && !cfg.getLogoFileName().isBlank());
      m.put("updatedAt", cfg.getUpdatedAt());
      return m;
   }

   @Transactional
   public SystemConfig updateProduct(String productName, String productVersion, String productIntro) {
      SystemConfig cfg = this.require();
      if (productName != null && !productName.isBlank()) {
         cfg.setProductName(productName.trim());
      }

      if (productVersion != null && !productVersion.isBlank()) {
         cfg.setProductVersion(productVersion.trim());
      }

      if (productIntro != null) {
         cfg.setProductIntro(productIntro.trim());
      }

      cfg.setUpdatedAt(OffsetDateTime.now());
      return (SystemConfig)this.systemConfigRepository.save(cfg);
   }

   @Transactional
   public SystemConfig updateLicense(String licenseKey, String licenseOrg, LocalDate expireAt) {
      if (licenseKey != null && !licenseKey.isBlank()) {
         String key = licenseKey.trim();
         if (key.length() < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "授权码长度不足");
         } else if (expireAt == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "授权文件中缺少到期日 expireAt");
         } else {
            SystemConfig cfg = this.require();
            cfg.setLicenseKey(key);
            cfg.setLicenseOrg(licenseOrg != null && !licenseOrg.isBlank() ? licenseOrg.trim() : null);
            cfg.setLicenseExpireAt(expireAt);
            cfg.setLicenseStatus(expireAt.isBefore(LocalDate.now()) ? "EXPIRED" : "ACTIVE");
            cfg.setLicenseUpdatedAt(OffsetDateTime.now());
            cfg.setUpdatedAt(OffsetDateTime.now());
            return (SystemConfig)this.systemConfigRepository.save(cfg);
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "授权文件中缺少 licenseKey");
      }
   }

   @Transactional
   public SystemConfig importLicenseFile(MultipartFile file) {
      if (file != null && !file.isEmpty()) {
         if (file.getSize() > 262144L) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "授权文件不能超过 256KB");
         } else {
            String original = file.getOriginalFilename() == null ? "license.lic" : file.getOriginalFilename();
            String ext = extension(original);
            if (!LICENSE_EXT.contains(ext)) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仅支持 .lic / .txt 加密授权文件");
            } else {
               String wire;
               try {
                  wire = new String(file.getBytes(), StandardCharsets.UTF_8).trim();
               } catch (IOException var15) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无法读取授权文件");
               }

               SecretKey key = LicenseCrypto.keyFromConfig(this.licenseAesKey);
               String content = LicenseCrypto.decrypt(wire, key);

               String licenseKey;
               String licenseOrg;
               LocalDate expireAt;
               try {
                  JsonNode root = this.objectMapper.readTree(content);
                  licenseKey = text(root, "licenseKey", "key", "code");
                  licenseOrg = text(root, "licenseOrg", "org", "organization", "company");
                  String expireRaw = text(root, "expireAt", "licenseExpireAt", "expiresAt", "expiry");
                  if (expireRaw == null || expireRaw.isBlank()) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "授权内容缺少 expireAt（YYYY-MM-DD）");
                  }

                  try {
                     expireAt = LocalDate.parse(expireRaw.trim().substring(0, Math.min(10, expireRaw.trim().length())));
                  } catch (DateTimeParseException var14) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "expireAt 格式应为 YYYY-MM-DD");
                  }
               } catch (ResponseStatusException var16) {
                  throw var16;
               } catch (Exception var17) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "授权内容解析失败");
               }

               SystemConfig saved = this.updateLicense(licenseKey, licenseOrg, expireAt);

               try {
                  Path dir = this.licenseDir();
                  Files.createDirectories(dir);
                  Files.writeString(dir.resolve("current.lic"), wire, StandardCharsets.UTF_8);
               } catch (IOException var13) {
               }

               return saved;
            }
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请上传授权文件");
      }
   }

   @Transactional
   public SystemConfig uploadLogo(MultipartFile file) {
      if (file != null && !file.isEmpty()) {
         if (file.getSize() > 2097152L) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Logo 不能超过 2MB");
         } else {
            String original = file.getOriginalFilename() == null ? "logo.png" : file.getOriginalFilename();
            String ext = extension(original);
            if (!LOGO_EXT.contains(ext)) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仅支持 png/jpg/gif/webp");
            } else {
               Path dir = this.logoDir();

               try {
                  Files.createDirectories(dir);
                  String stored = "logo." + ext;
                  Path target = dir.resolve(stored);

                  try (InputStream in = file.getInputStream()) {
                     Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                  }

                  try (Stream<Path> stream = Files.list(dir)) {
                     stream.filter(p -> {
                        String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
                        return name.startsWith("logo.") && !name.equals(stored);
                     }).forEach(p -> {
                        try {
                           Files.deleteIfExists(p);
                        } catch (IOException var2x) {
                        }
                     });
                  }

                  SystemConfig cfg = this.require();
                  cfg.setLogoFileName(stored);
                  cfg.setUpdatedAt(OffsetDateTime.now());
                  return (SystemConfig)this.systemConfigRepository.save(cfg);
               } catch (IOException var14) {
                  throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Logo 保存失败");
               }
            }
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择 Logo 文件");
      }
   }

   public Path resolveLogoFile() {
      SystemConfig cfg = this.require();
      if (cfg.getLogoFileName() != null && !cfg.getLogoFileName().isBlank()) {
         Path path = this.logoDir().resolve(cfg.getLogoFileName()).normalize();
         if (path.startsWith(this.logoDir().normalize()) && Files.isRegularFile(path)) {
            String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
            return name.endsWith(".svg") ? null : path;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private Path logoDir() {
      return Path.of(this.storageDir).toAbsolutePath().normalize().resolve("logo");
   }

   private Path licenseDir() {
      return Path.of(this.storageDir).toAbsolutePath().normalize().resolve("license");
   }

   private static String text(JsonNode root, String... keys) {
      for (String key : keys) {
         JsonNode n = root.get(key);
         if (n != null && !n.isNull()) {
            String v = n.asText();
            if (v != null && !v.isBlank()) {
               return v.trim();
            }
         }
      }

      return null;
   }

   private static String extension(String name) {
      int i = name.lastIndexOf(46);
      return i >= 0 && i != name.length() - 1 ? name.substring(i + 1).toLowerCase(Locale.ROOT) : "png";
   }

   private static String resolveLicenseStatus(SystemConfig cfg) {
      if (cfg.getLicenseKey() != null && !cfg.getLicenseKey().isBlank()) {
         if (cfg.getLicenseExpireAt() != null && cfg.getLicenseExpireAt().isBefore(LocalDate.now())) {
            return "EXPIRED";
         } else {
            return cfg.getLicenseStatus() == null ? "ACTIVE" : cfg.getLicenseStatus();
         }
      } else {
         return "NONE";
      }
   }

   private static String maskLicense(String key) {
      if (key != null && !key.isBlank()) {
         String k = key.trim();
         return k.length() <= 8 ? "****" : k.substring(0, 4) + "****" + k.substring(k.length() - 4);
      } else {
         return "";
      }
   }

   @Generated
   public SystemConfigService(final SystemConfigRepository systemConfigRepository, final ObjectMapper objectMapper) {
      this.systemConfigRepository = systemConfigRepository;
      this.objectMapper = objectMapper;
   }
}
