package com.vuln.platform.auth;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.repository.SysUserRepository;
import java.time.OffsetDateTime;
import lombok.Generated;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PasswordBootstrap implements ApplicationRunner {
   private final SysUserRepository sysUserRepository;
   private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

   @Transactional
   public void run(ApplicationArguments args) {
      for (SysUser user : this.sysUserRepository.findAll()) {
         if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
            user.setPasswordHash(this.passwordEncoder.encode("Vuln@2026"));
            user.setMustChangePassword(true);
            if (user.getPasswordChangedAt() == null) {
               user.setPasswordChangedAt(OffsetDateTime.now());
            }

            this.sysUserRepository.save(user);
         }
      }
   }

   @Generated
   public PasswordBootstrap(final SysUserRepository sysUserRepository) {
      this.sysUserRepository = sysUserRepository;
   }
}
