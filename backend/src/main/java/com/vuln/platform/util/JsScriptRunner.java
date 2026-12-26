package com.vuln.platform.util;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;
import org.mozilla.javascript.Wrapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * 内嵌 JS 脚本执行器（Rhino）。
 *
 * 安全与稳定性约束：
 * - 禁止脚本访问 Java 类（ClassShutter 全部拒绝），只能处理传入的纯 JS 对象/数组；
 * - 在独立守护线程池中执行并设置超时（默认 10 秒），超时中断并抛出 400 错误，避免阻塞接口；
 * - 限制解释器栈深度，避免无限递归导致栈溢出。
 */
@Component
public class JsScriptRunner {
   private static final ExecutorService POOL = Executors.newCachedThreadPool(r -> {
      Thread t = new Thread(r, "js-script-runner");
      t.setDaemon(true);
      return t;
   });

   /** 执行字段级清洗脚本：可用变量 value（字段原值）、row / payload（整条原始记录）；支持 return 返回或最后表达式返回。 */
   public Object runFieldScript(String script, Object value, Map<String, Object> row, long timeoutMs) {
      if (script == null || script.isBlank()) {
         return value;
      }
      return runInPool(() -> {
         Context cx = Context.enter();
         try {
            configure(cx);
            Scriptable scope = cx.initStandardObjects();
            Object jsValue = toJs(cx, scope, value);
            Object jsRow = toJs(cx, scope, row == null ? Map.of() : row);
            scope.put("value", scope, jsValue);
            scope.put("row", scope, jsRow);
            scope.put("payload", scope, jsRow);
            Object result;
            if (script.contains("return")) {
               Object fnObj = cx.evaluateString(scope, "(function(value, row, payload) {\n" + script + "\n});", "field-script", 1, null);
               if (fnObj instanceof Function fn) {
                  result = fn.call(cx, scope, scope, new Object[]{jsValue, jsRow, jsRow});
               } else {
                  result = cx.evaluateString(scope, script, "field-script", 1, null);
               }
            } else {
               result = cx.evaluateString(scope, script, "field-script", 1, null);
            }
            return fromJs(result, 0);
         } catch (ResponseStatusException e) {
            throw e;
         } catch (Exception e) {
            throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "脚本执行失败: " + errMsg(e));
         } finally {
            Context.exit();
         }
      }, timeoutMs);
   }

   /**
    * 执行列表级加工脚本：可用变量 items（JS 数组）与 config（配置对象）。
    * 若脚本定义了 function transform(items)，调用并返回其返回值；否则执行脚本后取 items 变量（脚本内可重新赋值）。
    */
   public List<Map<String, Object>> runListScript(String script, List<Map<String, Object>> items, Map<String, Object> config, long timeoutMs) {
      if (script == null || script.isBlank()) {
         return items;
      }
      Object rawResult = runInPool(() -> {
         Context cx = Context.enter();
         try {
            configure(cx);
            Scriptable scope = cx.initStandardObjects();
            Object jsItems = toJs(cx, scope, items == null ? List.of() : items);
            scope.put("items", scope, jsItems);
            scope.put("config", scope, toJs(cx, scope, config == null ? Map.of() : config));
            if (script.matches("(?s).*\\bfunction\\s+transform\\s*\\(.*")) {
               cx.evaluateString(scope, script, "items-script", 1, null);
               Object fnObj = scope.get("transform", scope);
               if (fnObj instanceof Function fn) {
                  Object r = fn.call(cx, scope, scope, new Object[]{jsItems});
                  return (r == null || r == Undefined.instance) ? scope.get("items", scope) : r;
               }
            }
            if (script.matches("(?s).*\\breturn\\b.*")) {
               Object fnObj = cx.evaluateString(scope, "(function(items, config) {\n" + script + "\n});", "items-script", 1, null);
               if (fnObj instanceof Function fn) {
                  Object r = fn.call(cx, scope, scope, new Object[]{jsItems, scope.get("config", scope)});
                  return (r == null || r == Undefined.instance) ? scope.get("items", scope) : r;
               }
            }
            cx.evaluateString(scope, script, "items-script", 1, null);
            return scope.get("items", scope);
         } catch (ResponseStatusException e) {
            throw e;
         } catch (Exception e) {
            throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "列表脚本执行失败: " + errMsg(e));
         } finally {
            Context.exit();
         }
      }, timeoutMs);

      List<Map<String, Object>> out = new ArrayList<>();
      if (rawResult instanceof List<?> list) {
         for (Object el : list) {
            if (el instanceof Map<?, ?> m) {
               Map<String, Object> row = new LinkedHashMap<>();
               for (Map.Entry<?, ?> en : m.entrySet()) {
                  row.put(String.valueOf(en.getKey()), en.getValue());
               }
               out.add(row);
            } else if (el != null) {
               Map<String, Object> wrap = new LinkedHashMap<>();
               wrap.put("value", el);
               wrap.put("key", String.valueOf(el));
               out.add(wrap);
            }
         }
      } else if (rawResult instanceof Map<?, ?> m) {
         Map<String, Object> row = new LinkedHashMap<>();
         for (Map.Entry<?, ?> en : m.entrySet()) {
            row.put(String.valueOf(en.getKey()), en.getValue());
         }
         out.add(row);
      }
      return out;
   }

   private void configure(Context cx) {
      cx.setOptimizationLevel(-1);
      cx.setClassShutter(cls -> false);
      cx.setMaximumInterpreterStackDepth(500);
   }

   private <T> T runInPool(Callable<T> task, long timeoutMs) {
      long timeout = timeoutMs <= 0 ? 10000L : timeoutMs;
      Future<T> future = POOL.submit(task);
      try {
         return future.get(timeout, TimeUnit.MILLISECONDS);
      } catch (TimeoutException e) {
         future.cancel(true);
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "脚本执行超时（超过 " + (timeout / 1000) + " 秒）");
      } catch (ExecutionException e) {
         Throwable cause = e.getCause();
         if (cause instanceof ResponseStatusException rse) {
            throw rse;
         }
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "脚本执行失败: " + (cause == null ? "未知错误" : errMsg(cause)));
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.INTERNAL_SERVER_ERROR, "脚本执行被中断");
      }
   }

   private static String errMsg(Throwable e) {
      String m = e.getMessage();
      if (m == null || m.isBlank()) {
         return e.getClass().getSimpleName();
      }
      return m.length() > 300 ? m.substring(0, 300) : m;
   }

   private static Object toJs(Context cx, Scriptable scope, Object val) {
      if (val == null) {
         return null;
      } else if (val instanceof Map<?, ?> map) {
         Scriptable obj = cx.newObject(scope);
         for (Map.Entry<?, ?> en : map.entrySet()) {
            obj.put(String.valueOf(en.getKey()), obj, toJs(cx, scope, en.getValue()));
         }
         return obj;
      } else if (val instanceof List<?> list) {
         NativeArray arr = (NativeArray)cx.newArray(scope, list.size());
         for (int i = 0; i < list.size(); i++) {
            arr.put(i, arr, toJs(cx, scope, list.get(i)));
         }
         return arr;
      } else if (val instanceof Number num) {
         return Double.valueOf(num.doubleValue());
      } else if (val instanceof Boolean || val instanceof String) {
         return val;
      } else {
         return String.valueOf(val);
      }
   }

   private static Object fromJs(Object val, int depth) {
      if (depth > 40) {
         return String.valueOf(val);
      }
      if (val == null || val == Undefined.instance) {
         return null;
      }
      if (val instanceof Wrapper wrapper) {
         Object un = wrapper.unwrap();
         return fromJs(un, depth + 1);
      }
      if (val instanceof NativeArray arr) {
         int len = (int)arr.getLength();
         List<Object> list = new ArrayList<>(len);
         for (int i = 0; i < len; i++) {
            list.add(fromJs(arr.get(i, arr), depth + 1));
         }
         return list;
      }
      if (val instanceof Function) {
         return null;
      }
      if (val instanceof Scriptable s) {
         Map<String, Object> map = new LinkedHashMap<>();
         for (Object idObj : ScriptableObject.getPropertyIds(s)) {
            if (idObj instanceof String key) {
               map.put(key, fromJs(s.get(key, s), depth + 1));
            }
         }
         return map;
      }
      if (val instanceof Number num) {
         double d = num.doubleValue();
         if (d == Math.floor(d) && !Double.isInfinite(d) && Math.abs(d) < 9e15) {
            return Long.valueOf((long)d);
         }
         return BigDecimal.valueOf(d);
      }
      return val;
   }
}
