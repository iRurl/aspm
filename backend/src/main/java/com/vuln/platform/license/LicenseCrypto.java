package com.vuln.platform.license;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class LicenseCrypto {
   public static final String PREFIX = "VULNLIC1.";
   private static final int IV_LEN = 12;
   private static final int TAG_BITS = 128;

   private LicenseCrypto() {
   }

   public static SecretKey keyFromConfig(String aesKeyBase64OrPassphrase) {
      if (aesKeyBase64OrPassphrase != null && !aesKeyBase64OrPassphrase.isBlank()) {
         String raw = aesKeyBase64OrPassphrase.trim();

         try {
            byte[] decoded = Base64.getDecoder().decode(raw);
            if (decoded.length == 16 || decoded.length == 24 || decoded.length == 32) {
               return new SecretKeySpec(decoded, "AES");
            }
         } catch (IllegalArgumentException var4) {
         }

         try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(hash, "AES");
         } catch (Exception var3) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "授权密钥无效");
         }
      } else {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "未配置授权解密密钥 vuln.license.aes-key");
      }
   }

   public static String encrypt(String plaintextUtf8, SecretKey key) {
      try {
         byte[] iv = new byte[12];
         new SecureRandom().nextBytes(iv);
         Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
         cipher.init(1, key, new GCMParameterSpec(128, iv));
         byte[] cipherBytes = cipher.doFinal(plaintextUtf8.getBytes(StandardCharsets.UTF_8));
         ByteBuffer buf = ByteBuffer.allocate(iv.length + cipherBytes.length);
         buf.put(iv);
         buf.put(cipherBytes);
         return "VULNLIC1." + Base64.getUrlEncoder().withoutPadding().encodeToString(buf.array());
      } catch (Exception var6) {
         throw new IllegalStateException("license encrypt failed", var6);
      }
   }

   public static String decrypt(String fileContent, SecretKey key) {
      if (fileContent != null && !fileContent.isBlank()) {
         String content = fileContent.trim().replace("\r", "").replace("\n", "");
         if (!content.startsWith("VULNLIC1.")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "授权文件须为加密格式（VULNLIC1.）");
         } else {
            try {
               byte[] all = Base64.getUrlDecoder().decode(content.substring("VULNLIC1.".length()));
               if (all.length <= 28) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "授权文件损坏");
               } else {
                  byte[] iv = new byte[12];
                  System.arraycopy(all, 0, iv, 0, 12);
                  byte[] cipherBytes = new byte[all.length - 12];
                  System.arraycopy(all, 12, cipherBytes, 0, cipherBytes.length);
                  Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                  cipher.init(2, key, new GCMParameterSpec(128, iv));
                  byte[] plain = cipher.doFinal(cipherBytes);
                  return new String(plain, StandardCharsets.UTF_8);
               }
            } catch (ResponseStatusException var8) {
               throw var8;
            } catch (Exception var9) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "授权文件解密失败（密钥不匹配或文件损坏）");
            }
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "授权文件为空");
      }
   }
}
