package com.vuln.platform.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Python 脚本执行器（子进程方式调用本机 python3 / python）。
 *
 * 支持两种脚本协议：
 *  A. 函数式（推荐）：定义 def pull(config): 返回列表/字典；可选 def test_connection(config) 返回 True。
 *  B. 线性脚本：直接在顶层使用已注入的 config（dict）与 action（"pull"/"validate"）变量编写逻辑，
 *     拉取结果赋给全局变量 items（或 result）。
 *
 * 用户脚本中的 print(...) 内容会作为调试日志捕获返回（不污染结果 JSON）。
 */
@Component
public class PythonScriptExecutor {
   private static final String MARKER = "__BUQUE_PY_RESULT__";
   private static final String WRAPPER_CODE = """
import json, sys, traceback

ctx = json.loads(sys.stdin.read())
config = ctx.get("config") or {}
action = ctx.get("action") or "pull"
ns = {"__name__": "buque_adapter", "config": config, "action": action}

try:
    code = open(sys.argv[1], "r", encoding="utf-8").read()
    exec(compile(code, "user_script.py", "exec"), ns)
    if action == "validate":
        if callable(ns.get("test_connection")):
            r = ns["test_connection"](config)
            out = True if r is None else r
        elif callable(ns.get("pull")):
            ns["pull"](config)
            out = True
        else:
            out = True
    else:
        if callable(ns.get("pull")):
            out = ns["pull"](config)
        else:
            out = ns.get("items", ns.get("result", []))
except Exception:
    sys.stderr.write(traceback.format_exc() + "\\n")
    sys.exit(2)

sys.stdout.write("\\n__BUQUE_PY_RESULT__\\n" + json.dumps(out, ensure_ascii=False, default=str) + "\\n")
""";

   private final ObjectMapper objectMapper;
   private static volatile String cachedPythonBin;

   public record PyResult(Object data, String logs) {}

   public PythonScriptExecutor(ObjectMapper objectMapper) {
      this.objectMapper = objectMapper;
   }

   public PyResult execute(String userCode, String action, Map<String, Object> config, long timeoutMs) {
      if (userCode == null || userCode.isBlank()) {
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "Python 脚本内容为空");
      }
      String pythonBin = resolvePythonBin();
      long timeout = timeoutMs <= 0 ? 60000L : Math.min(timeoutMs, 600000L);

      Path dir = null;
      try {
         dir = Files.createTempDirectory("buque-py-");
         Path userFile = dir.resolve("user_script.py");
         Path wrapperFile = dir.resolve("_runner.py");
         Path errFile = dir.resolve("_stderr.log");
         Files.writeString(userFile, userCode, StandardCharsets.UTF_8);
         Files.writeString(wrapperFile, WRAPPER_CODE, StandardCharsets.UTF_8);

         ProcessBuilder pb = new ProcessBuilder(pythonBin, "-u", wrapperFile.toAbsolutePath().toString(), userFile.toAbsolutePath().toString());
         pb.redirectError(errFile.toFile());
         Map<String, String> env = pb.environment();
         env.put("PYTHONIOENCODING", "utf-8");
         if (config.get("pythonPath") instanceof String pp && !pp.isBlank()) {
            env.put("PYTHONPATH", pp);
         }
         env.remove("BUQUE_PASSWORD");

         Process process = pb.start();
         AtomicReference<byte[]> outRef = new AtomicReference<>(new byte[0]);
         Thread reader = new Thread(() -> outRef.set(readLimited(process.getInputStream(), 16 * 1024 * 1024)), "py-stdout-reader");
         reader.setDaemon(true);
         reader.start();

         try (OutputStream stdin = process.getOutputStream()) {
            stdin.write(this.objectMapper.writeValueAsBytes(Map.of("action", action == null ? "pull" : action, "config", config == null ? Map.of() : config)));
         } catch (Exception e) {
            // stdin 写入异常由后续进程状态统一处理
         }

         boolean finished = process.waitFor(timeout, TimeUnit.MILLISECONDS);
         if (!finished) {
            process.destroyForcibly();
            throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "Python 脚本执行超时（超过 " + (timeout / 1000) + " 秒）");
         }
         reader.join(5000L);

         String outText = new String(outRef.get(), StandardCharsets.UTF_8);
         String errText = readFileSafe(errFile);
         int idx = outText.lastIndexOf(MARKER);
         String logs = (idx >= 0 ? outText.substring(0, idx) : outText) + (errText.isBlank() ? "" : "\n" + errText.trim());
         logs = logs.trim();

         if (process.exitValue() != 0) {
            String msg = errText.isBlank() ? outText : errText;
            msg = msg.trim();
            if (msg.length() > 1200) msg = msg.substring(msg.length() - 1200);
            throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "Python 脚本执行失败（退出码 " + process.exitValue() + "）：\n" + msg);
         }

         if (idx >= 0) {
            String jsonPart = outText.substring(idx + MARKER.length()).trim();
            Object data = jsonPart.isEmpty() ? null : this.objectMapper.readValue(jsonPart, Object.class);
            return new PyResult(data, logs);
         }
         String trimmed = outText.trim();
         if (!trimmed.isEmpty() && (trimmed.startsWith("[") || trimmed.startsWith("{"))) {
            try {
               return new PyResult(this.objectMapper.readValue(trimmed, Object.class), logs);
            } catch (Exception ignored) {
               // fall through
            }
         }
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "Python 脚本未产出有效结果 JSON：" + (logs.length() > 800 ? logs.substring(logs.length() - 800) : logs));
      } catch (ResponseStatusException e) {
         throw e;
      } catch (Exception e) {
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.INTERNAL_SERVER_ERROR, "Python 执行异常: " + e.getMessage());
      } finally {
         if (dir != null) cleanupDir(dir);
      }
   }

   private String resolvePythonBin() {
      String cached = cachedPythonBin;
      if (cached != null) return cached;
      String envBin = System.getenv("PYTHON_BIN");
      String[] candidates = (envBin != null && !envBin.isBlank()) ? new String[]{envBin} : new String[]{"python3", "python"};
      for (String bin : candidates) {
         try {
            Process p = new ProcessBuilder(bin, "--version").redirectErrorStream(true).start();
            byte[] ignored = readLimited(p.getInputStream(), 4096);
            boolean ok = p.waitFor(5, TimeUnit.SECONDS) && p.exitValue() == 0;
            if (ok) {
               cachedPythonBin = bin;
               return bin;
            }
         } catch (Exception ignored) {
            // try next candidate
         }
      }
      throw new ResponseStatusException((HttpStatusCode)HttpStatus.INTERNAL_SERVER_ERROR, "未找到 Python 解释器（python3/python），请在容器中安装 python3 或设置 PYTHON_BIN 环境变量");
   }

   private static byte[] readLimited(InputStream in, int maxBytes) {
      try (InputStream stream = in) {
         ByteArrayOutputStream bos = new ByteArrayOutputStream();
         byte[] buf = new byte[8192];
         int read;
         int total = 0;
         while ((read = stream.read(buf)) != -1) {
            if (total + read <= maxBytes) bos.write(buf, 0, read);
            total += read;
            if (total > maxBytes) break;
         }
         return bos.toByteArray();
      } catch (IOException e) {
         return new byte[0];
      }
   }

   private static String readFileSafe(Path p) {
      try {
         if (Files.isRegularFile(p)) return Files.readString(p, StandardCharsets.UTF_8);
      } catch (Exception ignored) {
         // ignore
      }
      return "";
   }

   private static void cleanupDir(Path dir) {
      try {
         Files.walk(dir).sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
      } catch (Exception ignored) {
         // ignore
      }
   }
}
