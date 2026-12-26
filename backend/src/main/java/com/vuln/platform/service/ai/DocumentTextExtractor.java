package com.vuln.platform.service.ai;

import java.io.ByteArrayInputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class DocumentTextExtractor {
   public static final int MAX_CHARS = 24000;
   public static final int MAX_BYTES = 20971520;

   private DocumentTextExtractor() {
   }

   public static String extract(String filename, byte[] bytes) {
      if (bytes != null && bytes.length != 0) {
         if (bytes.length > 20971520) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件超过 20MB，请裁剪后重试或粘贴正文");
         } else {
            String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);

            try {
               String text;
               if (name.endsWith(".pdf")) {
                  text = fromPdf(bytes);
               } else if (name.endsWith(".docx")) {
                  text = fromDocx(bytes);
               } else if (!name.endsWith(".xlsx") && !name.endsWith(".xls")) {
                  text = decodeText(bytes);
               } else {
                  text = fromSpreadsheet(bytes);
               }

               return clip(normalize(text));
            } catch (ResponseStatusException var4) {
               throw var4;
            } catch (Exception var5) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无法解析该文件，请改用 txt/docx/pdf 或粘贴正文");
            }
         }
      } else {
         return "";
      }
   }

   private static String fromPdf(byte[] bytes) throws Exception {
      PDDocument doc = PDDocument.load(bytes);

      String var3;
      try {
         PDFTextStripper stripper = new PDFTextStripper();
         stripper.setSortByPosition(true);
         var3 = stripper.getText(doc);
      } catch (Throwable var5) {
         if (doc != null) {
            try {
               doc.close();
            } catch (Throwable var4) {
               var5.addSuppressed(var4);
            }
         }

         throw var5;
      }

      if (doc != null) {
         doc.close();
      }

      return var3;
   }

   private static String fromDocx(byte[] bytes) throws Exception {
      XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(bytes));

      String var3;
      try {
         XWPFWordExtractor extractor = new XWPFWordExtractor(doc);

         try {
            var3 = extractor.getText();
         } catch (Throwable var7) {
            try {
               extractor.close();
            } catch (Throwable var6) {
               var7.addSuppressed(var6);
            }

            throw var7;
         }

         extractor.close();
      } catch (Throwable var8) {
         try {
            doc.close();
         } catch (Throwable var5) {
            var8.addSuppressed(var5);
         }

         throw var8;
      }

      doc.close();
      return var3;
   }

   private static String fromSpreadsheet(byte[] bytes) throws Exception {
      DataFormatter fmt = new DataFormatter();
      StringBuilder sb = new StringBuilder();
      Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes));

      try {
         int sheets = Math.min(wb.getNumberOfSheets(), 12);

         for (int i = 0; i < sheets; i++) {
            Sheet sheet = wb.getSheetAt(i);
            sb.append(sheet.getSheetName()).append('\n');
            int last = Math.min(sheet.getLastRowNum(), 400);

            for (int r = 0; r <= last; r++) {
               Row row = sheet.getRow(r);
               if (row != null) {
                  int lastCell = Math.min(row.getLastCellNum(), 40);

                  for (int c = 0; c < lastCell; c++) {
                     Cell cell = row.getCell(c);
                     if (cell != null) {
                        String v = fmt.formatCellValue(cell).trim();
                        if (!v.isEmpty()) {
                           if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') {
                              sb.append('\t');
                           }

                           sb.append(v);
                        }
                     }
                  }

                  sb.append('\n');
               }
            }
         }
      } catch (Throwable var15) {
         if (wb != null) {
            try {
               wb.close();
            } catch (Throwable var14) {
               var15.addSuppressed(var14);
            }
         }

         throw var15;
      }

      if (wb != null) {
         wb.close();
      }

      return sb.toString();
   }

   static String decodeText(byte[] bytes) {
      String utf8 = new String(bytes, StandardCharsets.UTF_8);
      int replacement = 0;

      for (int i = 0; i < utf8.length(); i++) {
         if (utf8.charAt(i) == '�') {
            replacement++;
         }
      }

      return replacement > 8 ? new String(bytes, Charset.forName("GBK")) : utf8;
   }

   static String normalize(String text) {
      return text == null ? "" : text.replace("\r\n", "\n").replace('\r', '\n').replace("\u0000", "").trim();
   }

   static String clip(String text) {
      if (text == null) {
         return "";
      } else {
         return text.length() <= 24000 ? text : text.substring(0, 24000) + "\n…(正文已截断)";
      }
   }
}
