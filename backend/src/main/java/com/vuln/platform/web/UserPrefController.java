package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.UserPrefService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/me/prefs"})
public class UserPrefController {
   private final CurrentUserResolver currentUserResolver;
   private final UserPrefService userPrefService;

   @GetMapping({"/{key:.+}"})
   public Map<String, Object> get(@PathVariable String key, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.userPrefService.get(user.getId(), key);
   }

   @PutMapping({"/{key:.+}"})
   public Map<String, Object> put(@PathVariable String key, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.userPrefService.put(user.getId(), key, body);
   }

   @DeleteMapping({"/{key:.+}"})
   public Map<String, Object> delete(@PathVariable String key, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.userPrefService.delete(user.getId(), key);
      return Map.of("ok", true);
   }

   @Generated
   public UserPrefController(final CurrentUserResolver currentUserResolver, final UserPrefService userPrefService) {
      this.currentUserResolver = currentUserResolver;
      this.userPrefService = userPrefService;
   }
}
