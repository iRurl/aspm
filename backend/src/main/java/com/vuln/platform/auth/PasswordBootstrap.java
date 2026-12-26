package com.vuln.platform.auth;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.repository.SysUserRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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

      // 二开：支持通过环境变量 ADMIN_INITIAL_PASSWORD 在首次部署时初始化 admin 密码（默认仅一次）
      // 标记文件落在持久化存储目录（VULN_STORAGE_DIR，容器挂载卷）中，后续重启或升级不会覆盖用户修改的密码；
      // 使用应用自身的 BCryptPasswordEncoder 生成哈希，不依赖数据库 pgcrypto 扩展，兼容 PostgreSQL / GaussDB。
      String initPassword = System.getenv("ADMIN_INITIAL_PASSWORD");
      if (initPassword != null && !initPassword.trim().isEmpty()) {
         Path marker = resolveMarkerPath();
         if (!Files.exists(marker)) {
            List<SysUser> admins = this.sysUserRepository.findAll().stream()
               .filter(u -> "admin".equals(u.getUsername()))
               .toList();
            for (SysUser admin : admins) {
               admin.setPasswordHash(this.passwordEncoder.encode(initPassword.trim()));
               admin.setMustChangePassword(false);
               admin.setPasswordChangedAt(OffsetDateTime.now());
               admin.setUpdatedAt(OffsetDateTime.now());
               this.sysUserRepository.save(admin);
            }
            if (!admins.isEmpty()) {
               this.sysUserRepository.flush();
               writeMarkerAfterCommit(marker);
            }
         }
      }
   }

   private Path resolveMarkerPath() {
      String dir = System.getenv("VULN_STORAGE_DIR");
      if (dir == null || dir.isBlank()) dir = ".";
      return Paths.get(dir).toAbsolutePath().normalize().resolve(".admin-init-done");
   }

   private void writeMarkerAfterCommit(Path marker) {
      String content = OffsetDateTime.now().toString();
      Runnable writer = () -> {
         try {
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, content);
         } catch (Exception e) {
            System.err.println("[PasswordBootstrap] 写入初始化标记失败: " + e.getMessage());
         }
      };
      if (TransactionSynchronizationManager.isSynchronizationActive()) {
         TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
               writer.run();
            }
         });
      } else {
         writer.run();
      }
   }

   public PasswordBootstrap(final SysUserRepository sysUserRepository) {
      this.sysUserRepository = sysUserRepository;
   }
}
