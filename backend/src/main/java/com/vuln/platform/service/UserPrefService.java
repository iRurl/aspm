package com.vuln.platform.service;

import com.vuln.platform.domain.UserPref;
import com.vuln.platform.repository.UserPrefRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserPrefService {
   public static final String VULN_LIST_COLUMNS = "vuln.list.columns";
   public static final String REGULATORY_EXPORT_COLUMNS = "regulatory.export.columns";
   private static final Set<String> ALLOWED_KEYS = Set.of("vuln.list.columns", "regulatory.export.columns");
   private static final Pattern KEY_ITEM = Pattern.compile("^[A-Za-z][A-Za-z0-9_.]{0,79}$");
   private static final int MAX_KEYS = 80;
   private final UserPrefRepository repository;

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> get(Long userId, String key) {
      String prefKey = requireAllowedKey(key);
      Map<String, Object> value = this.repository.findByUserIdAndPrefKey(userId, prefKey).map(UserPref::getPrefValue).orElseGet(Map::of);
      if (value == null) {
         value = Map.of();
      }

      Map<String, Object> out = new LinkedHashMap<>();
      out.put("key", prefKey);
      out.put("value", value);
      return out;
   }

   @Transactional
   public Map<String, Object> put(Long userId, String key, Map<String, Object> body) {
      String prefKey = requireAllowedKey(key);
      if (body == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请求体不能为空");
      } else {
         Map<String, Object> value = normalizeValue(prefKey, body);
         UserPref pref = this.repository.findByUserIdAndPrefKey(userId, prefKey).orElseGet(UserPref::new);
         pref.setUserId(userId);
         pref.setPrefKey(prefKey);
         pref.setPrefValue(value);
         pref.setUpdatedAt(OffsetDateTime.now());
         this.repository.save(pref);
         Map<String, Object> out = new LinkedHashMap<>();
         out.put("key", prefKey);
         out.put("value", value);
         return out;
      }
   }

   @Transactional
   public void delete(Long userId, String key) {
      String prefKey = requireAllowedKey(key);
      this.repository.deleteByUserIdAndPrefKey(userId, prefKey);
   }

   private static String requireAllowedKey(String key) {
      if (key != null && !key.isBlank()) {
         String trimmed = key.trim();
         if (!ALLOWED_KEYS.contains(trimmed)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持的偏好标识");
         } else {
            return trimmed;
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "偏好标识不能为空");
      }
   }

   private static Map<String, Object> normalizeValue(String prefKey, Map<String, Object> body) {
      if ("vuln.list.columns".equals(prefKey)) {
         Map<String, Object> value = new LinkedHashMap<>();
         value.put("keys", stringKeys(body.get("keys")));
         int version = body.get("layoutVersion") instanceof Number number ? number.intValue() : 0;
         if (version > 0) {
            value.put("layoutVersion", Math.min(version, 1));
         }

         return value;
      } else if ("regulatory.export.columns".equals(prefKey)) {
         Map<String, Object> value = new LinkedHashMap<>();
         value.put("catalogKeys", stringKeys(body.get("catalogKeys")));
         value.put("hitKeys", stringKeys(body.get("hitKeys")));
         return value;
      } else {
         return new LinkedHashMap<>(body);
      }
   }

   private static List<String> stringKeys(Object raw) {
      if (raw instanceof List<?> list) {
         LinkedHashSet keys = new LinkedHashSet();

         for (Object item : list) {
            if (item != null) {
               String s = String.valueOf(item).trim();
               if (!s.isEmpty()) {
                  if (!KEY_ITEM.matcher(s).matches()) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "列标识无效：" + s);
                  }

                  keys.add(s);
                  if (keys.size() > 80) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "列数量超出限制");
                  }
               }
            }
         }

         return new ArrayList<>(keys);
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "keys 须为字符串数组");
      }
   }

   @Generated
   public UserPrefService(final UserPrefRepository repository) {
      this.repository = repository;
   }
}
