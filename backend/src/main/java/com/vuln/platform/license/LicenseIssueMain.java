package com.vuln.platform.license;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.crypto.SecretKey;

public final class LicenseIssueMain {
   private LicenseIssueMain() {
   }

   public static void main(String[] args) throws Exception {
      if (args.length < 3) {
         System.err.println("Usage: LicenseIssueMain <aes-key|passphrase> <plain.json> <out.lic>");
         System.exit(1);
      }

      SecretKey key = LicenseCrypto.keyFromConfig(args[0]);
      String plain = Files.readString(Path.of(args[1]), StandardCharsets.UTF_8);
      if (plain.startsWith("\ufeff")) {
         plain = plain.substring(1);
      }

      String encrypted = LicenseCrypto.encrypt(plain, key);
      Files.writeString(Path.of(args[2]), encrypted + System.lineSeparator(), StandardCharsets.UTF_8);
      System.out.println("Wrote " + args[2]);
   }
}
