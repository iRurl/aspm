package com.vuln.platform.service;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.fontbox.ttf.TrueTypeCollection;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageXYZDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFStyles;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.apache.poi.xwpf.usermodel.XWPFTableCell.XWPFVertAlign;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTDecimalNumber;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFonts;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPrGeneral;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTString;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblBorders;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblGrid;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblGridCol;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblLayoutType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STPageOrientation;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblLayoutType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth;

public final class ReportDocumentWriter {
   private static final String NAVY = "1B3A5F";
   private static final String NAVY_MID = "244A73";
   private static final String LABEL_BG = "EEF3F8";
   private static final String ROW_ALT = "F3F6FA";
   private static final String TOTAL_BG = "C9DCEE";
   private static final String METRIC_BG = "E8F0F8";
   private static final String INK = "1F2A37";
   private static final String MUTED = "5B6B7C";
   private static final String WHITE = "FFFFFF";
   private static final String LINE = "C5D0DC";
   private static final int PAGE_CONTENT_DXA = 15120;

   private ReportDocumentWriter() {
   }

   public static byte[] docx(ReportDocumentWriter.ReportDoc doc) throws IOException {
      XWPFDocument document = new XWPFDocument();

      byte[] var13;
      try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
         landscape(document);
         ensureHeadingStyles(document);
         ReportDocumentWriter.HeadingNumbers numbers = new ReportDocumentWriter.HeadingNumbers();
         heading(document, nullToEmpty(doc.title()), 1, numbers);
         if (doc.subtitle() != null && !doc.subtitle().isBlank()) {
            XWPFParagraph sub = document.createParagraph();
            run(sub, doc.subtitle(), 11, false, "5B6B7C", ParagraphAlignment.LEFT);
         }

         kvTable(document, safe(doc.meta()));
         metricTable(document, safe(doc.metrics()));

         for (ReportDocumentWriter.Table table : safeTables(doc)) {
            heading(document, nullToEmpty(table.name()), 1, numbers);
            if (table.summary() != null && !table.summary().isBlank()) {
               XWPFParagraph summary = document.createParagraph();
               run(summary, table.summary(), 10, false, "5B6B7C", ParagraphAlignment.LEFT);
            }

            dataTable(document, table, numbers);
         }

         if (doc.footer() != null && !doc.footer().isBlank()) {
            XWPFParagraph footer = document.createParagraph();
            footer.setSpacingBefore(160);
            run(footer, doc.footer(), 9, false, "5B6B7C", ParagraphAlignment.LEFT);
         }

         document.write(bos);
         var13 = bos.toByteArray();
      } catch (Throwable var10) {
         try {
            document.close();
         } catch (Throwable var7) {
            var10.addSuppressed(var7);
         }

         throw var10;
      }

      document.close();
      return var13;
   }

   public static byte[] pdf(ReportDocumentWriter.ReportDoc doc) throws IOException {
      PDDocument document = new PDDocument();

      byte[] var14;
      try {
         ReportDocumentWriter.FontHold font = openFont(document);

         try {
            ReportDocumentWriter.Drawer drawer = new ReportDocumentWriter.Drawer(document, font.font());
            drawer.cover(doc);

            for (ReportDocumentWriter.Table table : safeTables(doc)) {
               drawer.section(table);
            }

            drawer.finish();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            document.save(bos);
            var14 = bos.toByteArray();
         } finally {
            font.close();
         }
      } catch (Throwable var12) {
         try {
            document.close();
         } catch (Throwable var10) {
            var12.addSuppressed(var10);
         }

         throw var12;
      }

      document.close();
      return var14;
   }

   public static byte[] markdown(ReportDocumentWriter.ReportDoc doc) {
      StringBuilder sb = new StringBuilder();
      ReportDocumentWriter.HeadingNumbers numbers = new ReportDocumentWriter.HeadingNumbers();
      sb.append("# ").append(mdInline(numbers.next(1, doc.title()))).append("\n\n");
      if (doc.subtitle() != null && !doc.subtitle().isBlank()) {
         sb.append(mdInline(doc.subtitle())).append("\n\n");
      }

      for (ReportDocumentWriter.Pair pair : safe(doc.meta())) {
         sb.append("- **").append(mdInline(pair.label())).append("**：").append(mdInline(pair.value())).append('\n');
      }

      if (doc.meta() != null && !doc.meta().isEmpty()) {
         sb.append('\n');
      }

      for (ReportDocumentWriter.Pair pair : safe(doc.metrics())) {
         sb.append("- **").append(mdInline(pair.label())).append("**：").append(mdInline(pair.value())).append('\n');
      }

      if (doc.metrics() != null && !doc.metrics().isEmpty()) {
         sb.append('\n');
      }

      for (ReportDocumentWriter.Table table : safeTables(doc)) {
         sb.append("# ").append(mdInline(numbers.next(1, table.name()))).append("\n\n");
         if (table.summary() != null && !table.summary().isBlank()) {
            sb.append(mdInline(table.summary())).append("\n\n");
         }

         List<String> headers = table.headers() == null ? List.of() : table.headers();
         if (!headers.isEmpty()) {
            if (headers.size() > 8) {
               int titleIdx = titleColumn(headers);

               for (String[] row : (table.rows() == null ? List.<String[]>of() : table.rows())) {
                  sb.append("## ").append(mdInline(numbers.next(2, headingOf(row, titleIdx)))).append("\n\n");

                  for (ReportDocumentWriter.Pair field : fieldsExcept(headers, row, -1)) {
                     sb.append("- **").append(mdInline(field.label())).append("**：").append(mdInline(field.value())).append('\n');
                  }

                  sb.append('\n');
               }

               if (table.total() != null && table.total().length > 1) {
                  sb.append("合计 ").append(mdInline(table.total()[1])).append(" 条\n\n");
               }
            } else {
               sb.append("| ");

               for (String header : headers) {
                  sb.append(mdInline(header)).append(" | ");
               }

               sb.append("\n| ");
               sb.append("--- | ".repeat(headers.size()));
               sb.append('\n');

               for (String[] row : (table.rows() == null ? List.<String[]>of() : table.rows())) {
                  appendMdRow(sb, row, headers.size());
               }

               if (table.total() != null) {
                  appendMdRow(sb, table.total(), headers.size());
               }

               sb.append('\n');
            }
         }
      }

      if (doc.footer() != null && !doc.footer().isBlank()) {
         sb.append(mdInline(doc.footer())).append('\n');
      }

      return sb.toString().getBytes(StandardCharsets.UTF_8);
   }

   public static byte[] zip(List<ReportDocumentWriter.NamedFile> files) throws IOException {
      ByteArrayOutputStream bos = new ByteArrayOutputStream();

      try (ZipOutputStream zos = new ZipOutputStream(bos, StandardCharsets.UTF_8)) {
         for (ReportDocumentWriter.NamedFile file : files) {
            ZipEntry entry = new ZipEntry(file.name());
            zos.putNextEntry(entry);
            zos.write(file.bytes());
            zos.closeEntry();
         }
      }

      return bos.toByteArray();
   }

   private static void landscape(XWPFDocument document) {
      CTSectPr sectPr = document.getDocument().getBody().addNewSectPr();
      CTPageSz pageSz = sectPr.addNewPgSz();
      pageSz.setOrient(STPageOrientation.LANDSCAPE);
      pageSz.setW(BigInteger.valueOf(16838L));
      pageSz.setH(BigInteger.valueOf(11906L));
      CTPageMar mar = sectPr.addNewPgMar();
      mar.setTop(BigInteger.valueOf(680L));
      mar.setBottom(BigInteger.valueOf(680L));
      mar.setLeft(BigInteger.valueOf(720L));
      mar.setRight(BigInteger.valueOf(720L));
      mar.setHeader(BigInteger.valueOf(360L));
      mar.setFooter(BigInteger.valueOf(360L));
   }

   private static void ensureHeadingStyles(XWPFDocument document) {
      XWPFStyles styles = document.createStyles();
      if (styles.getStyle("Heading1") == null) {
         styles.addStyle(headingStyle("Heading1", "heading 1", 0, "1B3A5F", 44));
      }

      if (styles.getStyle("Heading2") == null) {
         styles.addStyle(headingStyle("Heading2", "heading 2", 1, "244A73", 32));
      }
   }

   private static XWPFStyle headingStyle(String styleId, String name, int outlineLevel, String color, int halfPoints) {
      CTStyle ct = (CTStyle)CTStyle.Factory.newInstance();
      ct.setStyleId(styleId);
      CTString styleName = (CTString)CTString.Factory.newInstance();
      styleName.setVal(name);
      ct.setName(styleName);
      CTDecimalNumber priority = (CTDecimalNumber)CTDecimalNumber.Factory.newInstance();
      priority.setVal(BigInteger.valueOf(9L + outlineLevel));
      ct.setUiPriority(priority);
      ct.addNewUnhideWhenUsed();
      ct.addNewQFormat();
      CTPPrGeneral pPr = ct.addNewPPr();
      pPr.addNewOutlineLvl().setVal(BigInteger.valueOf(outlineLevel));
      CTRPr rPr = ct.addNewRPr();
      rPr.addNewB();
      rPr.addNewColor().setVal(color);
      rPr.addNewSz().setVal(BigInteger.valueOf(halfPoints));
      rPr.addNewSzCs().setVal(BigInteger.valueOf(halfPoints));
      CTFonts fonts = rPr.addNewRFonts();
      fonts.setAscii("微软雅黑");
      fonts.setHAnsi("微软雅黑");
      fonts.setEastAsia("微软雅黑");
      XWPFStyle style = new XWPFStyle(ct);
      style.setType(STStyleType.PARAGRAPH);
      return style;
   }

   private static void heading(XWPFDocument document, String text, int level, ReportDocumentWriter.HeadingNumbers numbers) {
      boolean top = level <= 1;
      XWPFParagraph paragraph = document.createParagraph();
      paragraph.setStyle(top ? "Heading1" : "Heading2");
      CTPPr pPr = paragraph.getCTP().isSetPPr() ? paragraph.getCTP().getPPr() : paragraph.getCTP().addNewPPr();
      if (pPr.isSetOutlineLvl()) {
         pPr.getOutlineLvl().setVal(BigInteger.valueOf(top ? 0L : 1L));
      } else {
         pPr.addNewOutlineLvl().setVal(BigInteger.valueOf(top ? 0L : 1L));
      }

      paragraph.setSpacingBefore(top ? 240 : 180);
      paragraph.setSpacingAfter(80);
      run(paragraph, numbers.next(level, text), top ? 22 : 16, true, top ? "1B3A5F" : "244A73", ParagraphAlignment.LEFT);
   }

   private static void bannerTable(XWPFDocument document, String title, String subtitle) {
      XWPFTable table = document.createTable(subtitle.isBlank() ? 1 : 2, 1);
      prepareTable(table, new int[]{15120});
      paintCell(table.getRow(0).getCell(0), title, 18, true, "FFFFFF", "1B3A5F", ParagraphAlignment.CENTER, 120);
      if (!subtitle.isBlank()) {
         paintCell(table.getRow(1).getCell(0), subtitle, 11, false, "FFFFFF", "244A73", ParagraphAlignment.CENTER, 60);
      }

      spacer(document, 80);
   }

   private static void kvTable(XWPFDocument document, List<ReportDocumentWriter.Pair> pairs) {
      if (!pairs.isEmpty()) {
         int rows = (pairs.size() + 1) / 2;
         XWPFTable table = document.createTable(rows, 4);
         int label = 1700;
         int value = (15120 - label * 2) / 2;
         prepareTable(table, new int[]{label, value, label, value});

         for (int i = 0; i < rows; i++) {
            XWPFTableRow row = table.getRow(i);
            putKv(row, 0, pairAt(pairs, i * 2));
            putKv(row, 2, pairAt(pairs, i * 2 + 1));
         }

         spacer(document, 80);
      }
   }

   private static void putKv(XWPFTableRow row, int start, ReportDocumentWriter.Pair pair) {
      String label = pair == null ? "" : nullToEmpty(pair.label());
      String value = pair == null ? "" : nullToEmpty(pair.value());
      paintCell(row.getCell(start), label, 10, true, "1B3A5F", "EEF3F8", ParagraphAlignment.LEFT, 40);
      paintCell(row.getCell(start + 1), value, 10, false, "1F2A37", "FFFFFF", ParagraphAlignment.LEFT, 40);
   }

   private static void metricTable(XWPFDocument document, List<ReportDocumentWriter.Pair> metrics) {
      if (!metrics.isEmpty()) {
         int cols = metrics.size();
         XWPFTable table = document.createTable(2, cols);
         int[] widths = new int[cols];
         int each = 15120 / cols;

         for (int i = 0; i < cols; i++) {
            widths[i] = i == cols - 1 ? 15120 - each * (cols - 1) : each;
         }

         prepareTable(table, widths);

         for (int i = 0; i < cols; i++) {
            ReportDocumentWriter.Pair pair = metrics.get(i);
            paintCell(table.getRow(0).getCell(i), nullToEmpty(pair.label()), 10, true, "FFFFFF", "1B3A5F", ParagraphAlignment.CENTER, 50);
            paintCell(table.getRow(1).getCell(i), nullToEmpty(pair.value()), 16, true, "1B3A5F", "E8F0F8", ParagraphAlignment.CENTER, 80);
         }

         spacer(document, 120);
      }
   }

   private static void sectionBar(XWPFDocument document, String name, String summary) {
      XWPFTable table = document.createTable(summary != null && !summary.isBlank() ? 2 : 1, 1);
      prepareTable(table, new int[]{15120});
      paintCell(table.getRow(0).getCell(0), nullToEmpty(name), 12, true, "FFFFFF", "1B3A5F", ParagraphAlignment.LEFT, 60);
      if (summary != null && !summary.isBlank()) {
         paintCell(table.getRow(1).getCell(0), summary, 9, false, "5B6B7C", "F4F7FA", ParagraphAlignment.LEFT, 30);
      }
   }

   private static void dataTable(XWPFDocument document, ReportDocumentWriter.Table table, ReportDocumentWriter.HeadingNumbers numbers) {
      List<String> headers = table.headers() == null ? List.of() : table.headers();
      if (!headers.isEmpty()) {
         int cols = headers.size();
         if (cols > 8) {
            recordCards(document, table, headers, numbers);
         } else {
            XWPFTable grid = document.createTable(1, cols);
            int[] widths = columnDxa(table.widths(), cols);
            prepareTable(grid, widths);
            XWPFTableRow head = grid.getRow(0);
            head.setRepeatHeader(true);
            paintRow(head, headers.toArray(String[]::new), widths, 9, true, "FFFFFF", "1B3A5F", ParagraphAlignment.CENTER);
            List<String[]> rows = (table.rows() == null ? List.<String[]>of() : table.rows());

            for (int i = 0; i < rows.size(); i++) {
               XWPFTableRow row = grid.createRow();
               paintRow(row, rows.get(i), widths, 9, false, "1F2A37", i % 2 == 0 ? "FFFFFF" : "F3F6FA", ParagraphAlignment.LEFT);
            }

            if (table.total() != null) {
               paintRow(grid.createRow(), table.total(), widths, 9, true, "1B3A5F", "C9DCEE", ParagraphAlignment.LEFT);
            }

            spacer(document, 140);
         }
      }
   }

   private static void recordCards(XWPFDocument document, ReportDocumentWriter.Table table, List<String> headers, ReportDocumentWriter.HeadingNumbers numbers) {
      int titleIdx = titleColumn(headers);
      List<String[]> rows = (table.rows() == null ? List.<String[]>of() : table.rows());
      int[] widths = new int[]{2600, 12520};

      for (String[] row : rows) {
         heading(document, headingOf(row, titleIdx), 2, numbers);
         List<ReportDocumentWriter.Pair> fields = fieldsExcept(headers, row, -1);
         if (!fields.isEmpty()) {
            XWPFTable body = document.createTable(fields.size(), 2);
            prepareTable(body, widths);

            for (int i = 0; i < fields.size(); i++) {
               ReportDocumentWriter.Pair pair = fields.get(i);
               boolean alt = i % 2 == 1;
               paintCell(body.getRow(i).getCell(0), pair.label(), 10, true, "1B3A5F", alt ? "E4ECF4" : "EEF3F8", ParagraphAlignment.LEFT, 36);
               paintCell(body.getRow(i).getCell(1), pair.value(), 10, false, "1F2A37", alt ? "F3F6FA" : "FFFFFF", ParagraphAlignment.LEFT, 36);
            }

            spacer(document, 40);
         }
      }

      if (table.total() != null && table.total().length > 1) {
         XWPFParagraph total = document.createParagraph();
         run(total, "合计 " + nullToEmpty(table.total()[1]) + " 条", 10, true, "1B3A5F", ParagraphAlignment.LEFT);
      }

      spacer(document, 80);
   }

   private static void paintRow(XWPFTableRow row, String[] values, int[] widths, int size, boolean bold, String color, String fill, ParagraphAlignment align) {
      for (int i = 0; i < widths.length; i++) {
         XWPFTableCell cell = row.getCell(i);
         if (cell == null) {
            cell = row.addNewTableCell();
         }

         CTTcPr tcPr = cellPr(cell);
         CTTblWidth cellW = tcPr.isSetTcW() ? tcPr.getTcW() : tcPr.addNewTcW();
         cellW.setType(STTblWidth.DXA);
         cellW.setW(BigInteger.valueOf(widths[i]));
         String text = values != null && i < values.length ? values[i] : "";
         paintCell(cell, text == null ? "" : text, size, bold, color, fill, align, 28);
      }
   }

   private static void paintCell(XWPFTableCell cell, String text, int size, boolean bold, String color, String fill, ParagraphAlignment align, int pad) {
      cell.setColor(fill);
      cell.setVerticalAlignment(XWPFVertAlign.CENTER);

      while (cell.getParagraphs().size() > 0) {
         cell.removeParagraph(0);
      }

      XWPFParagraph paragraph = cell.addParagraph();
      paragraph.setAlignment(align);
      paragraph.setSpacingBefore(pad);
      paragraph.setSpacingAfter(pad);
      run(paragraph, text == null ? "" : text, size, bold, color, align);
   }

   private static void prepareTable(XWPFTable table, int[] widths) {
      CTTblPr pr = table.getCTTbl().getTblPr();
      if (pr == null) {
         pr = table.getCTTbl().addNewTblPr();
      }

      if (pr.isSetTblStyle()) {
         pr.unsetTblStyle();
      }

      CTTblWidth width = pr.isSetTblW() ? pr.getTblW() : pr.addNewTblW();
      width.setType(STTblWidth.DXA);
      width.setW(BigInteger.valueOf(15120L));
      CTTblLayoutType layout = pr.isSetTblLayout() ? pr.getTblLayout() : pr.addNewTblLayout();
      layout.setType(STTblLayoutType.FIXED);
      CTTblBorders borders = pr.isSetTblBorders() ? pr.getTblBorders() : pr.addNewTblBorders();
      border(borders.isSetTop() ? borders.getTop() : borders.addNewTop());
      border(borders.isSetBottom() ? borders.getBottom() : borders.addNewBottom());
      border(borders.isSetLeft() ? borders.getLeft() : borders.addNewLeft());
      border(borders.isSetRight() ? borders.getRight() : borders.addNewRight());
      border(borders.isSetInsideH() ? borders.getInsideH() : borders.addNewInsideH());
      border(borders.isSetInsideV() ? borders.getInsideV() : borders.addNewInsideV());
      CTTblGrid grid = table.getCTTbl().getTblGrid() == null ? table.getCTTbl().addNewTblGrid() : table.getCTTbl().getTblGrid();

      while (grid.sizeOfGridColArray() > 0) {
         grid.removeGridCol(0);
      }

      for (int col : widths) {
         CTTblGridCol item = grid.addNewGridCol();
         item.setW(BigInteger.valueOf(col));
      }

      for (XWPFTableRow row : table.getRows()) {
         for (int i = 0; i < row.getTableCells().size() && i < widths.length; i++) {
            CTTcPr tcPr = cellPr(row.getCell(i));
            CTTblWidth cellW = tcPr.isSetTcW() ? tcPr.getTcW() : tcPr.addNewTcW();
            cellW.setType(STTblWidth.DXA);
            cellW.setW(BigInteger.valueOf(widths[i]));
         }
      }
   }

   private static CTTcPr cellPr(XWPFTableCell cell) {
      if (cell.getCTTc().getTcPr() == null) {
         cell.getCTTc().addNewTcPr();
      }

      return cell.getCTTc().getTcPr();
   }

   private static void border(CTBorder border) {
      border.setVal(STBorder.SINGLE);
      border.setSz(BigInteger.valueOf(4L));
      border.setColor("C5D0DC");
   }

   private static int[] columnDxa(int[] weights, int cols) {
      int[] out = new int[cols];
      int sum = 0;
      if (weights != null) {
         for (int i = 0; i < cols && i < weights.length; i++) {
            sum += Math.max(weights[i], 1);
         }
      }

      if (sum <= 0) {
         int each = 15120 / cols;

         for (int i = 0; i < cols; i++) {
            out[i] = i == cols - 1 ? 15120 - each * (cols - 1) : each;
         }

         return out;
      } else {
         int used = 0;

         for (int i = 0; i < cols; i++) {
            int weight = weights != null && i < weights.length ? Math.max(weights[i], 1) : 1;
            out[i] = i == cols - 1 ? 15120 - used : 15120 * weight / sum;
            used += out[i];
         }

         return out;
      }
   }

   private static void spacer(XWPFDocument document, int before) {
      XWPFParagraph paragraph = document.createParagraph();
      paragraph.setSpacingBefore(before);
      paragraph.setSpacingAfter(0);
      run(paragraph, "", 2, false, "FFFFFF", ParagraphAlignment.LEFT);
   }

   private static ReportDocumentWriter.Pair pairAt(List<ReportDocumentWriter.Pair> pairs, int index) {
      return index >= 0 && index < pairs.size() ? pairs.get(index) : null;
   }

   private static int titleColumn(List<String> headers) {
      for (String name : List.of("漏洞名称", "标题")) {
         for (int i = 0; i < headers.size(); i++) {
            if (name.equals(headers.get(i))) {
               return i;
            }
         }
      }

      return 0;
   }

   private static String headingOf(String[] row, int titleIdx) {
      String title = cellAt(row, titleIdx);
      return !title.isBlank() && !"—".equals(title) ? title : "（无漏洞名称）";
   }

   private static List<ReportDocumentWriter.Pair> fieldsExcept(List<String> headers, String[] row, int skip) {
      List<ReportDocumentWriter.Pair> fields = new ArrayList<>();

      for (int i = 0; i < headers.size(); i++) {
         if (i != skip) {
            String value = cellAt(row, i);
            fields.add(new ReportDocumentWriter.Pair(headers.get(i), value.isBlank() ? "—" : value));
         }
      }

      return fields;
   }

   private static String cellAt(String[] row, int index) {
      return row != null && index >= 0 && index < row.length && row[index] != null ? row[index].replace("\r", " ").replace("\n", " ").trim() : "";
   }

   private static void run(XWPFParagraph paragraph, String text, int size, boolean bold, String color, ParagraphAlignment align) {
      paragraph.setAlignment(align);
      XWPFRun run = paragraph.createRun();
      run.setFontFamily("微软雅黑");
      run.setFontSize(size);
      run.setBold(bold);
      run.setColor(color);
      run.setText(text == null ? "" : text);
      CTRPr rPr = run.getCTR().isSetRPr() ? run.getCTR().getRPr() : run.getCTR().addNewRPr();
      CTFonts fonts = rPr.sizeOfRFontsArray() > 0 ? rPr.getRFontsArray(0) : rPr.addNewRFonts();
      fonts.setAscii("微软雅黑");
      fonts.setHAnsi("微软雅黑");
      fonts.setEastAsia("微软雅黑");
      fonts.setCs("微软雅黑");
   }

   private static void appendMdRow(StringBuilder sb, String[] row, int cols) {
      sb.append("| ");

      for (int i = 0; i < cols; i++) {
         String text = row != null && i < row.length ? row[i] : "";
         sb.append(mdInline(text)).append(" | ");
      }

      sb.append('\n');
   }

   private static String mdInline(String text) {
      return text == null ? "" : text.replace("\r", " ").replace("\n", " ").replace("|", "\\|");
   }

   private static String nullToEmpty(String text) {
      return text == null ? "" : text;
   }

   private static <T> List<T> safe(List<T> list) {
      return list == null ? List.of() : list;
   }

   private static List<ReportDocumentWriter.Table> safeTables(ReportDocumentWriter.ReportDoc doc) {
      return doc.tables() == null ? List.of() : doc.tables();
   }

   private static ReportDocumentWriter.FontHold openFont(PDDocument document) throws IOException {
      File hei = new File("C:/Windows/Fonts/simhei.ttf");
      if (hei.isFile()) {
         return new ReportDocumentWriter.FontHold(PDType0Font.load(document, hei), null);
      } else {
         File yahei = new File("C:/Windows/Fonts/msyh.ttc");
         if (yahei.isFile()) {
            TrueTypeCollection collection = new TrueTypeCollection(yahei);
            TrueTypeFont ttf = collection.getFontByName("MicrosoftYaHei");
            if (ttf == null) {
               collection.close();
               throw new IOException("未找到微软雅黑，无法导出 PDF");
            } else {
               return new ReportDocumentWriter.FontHold(PDType0Font.load(document, ttf, true), collection);
            }
         } else {
            throw new IOException("服务器未找到中文字体，无法导出 PDF");
         }
      }
   }

   private static final class Drawer {
      private static final float MARGIN = 32.0F;
      private static final float BOTTOM = 36.0F;
      private final PDDocument document;
      private final PDFont font;
      private final PDRectangle pageSize = new PDRectangle(841.89F, 595.28F);
      private final float width = this.pageSize.getWidth() - 64.0F;
      private PDPageContentStream stream;
      private PDPage page;
      private PDDocumentOutline outline;
      private final ReportDocumentWriter.HeadingNumbers numbers = new ReportDocumentWriter.HeadingNumbers();
      private PDOutlineItem sectionItem;
      private float y;
      private int pageNo;

      private Drawer(PDDocument document, PDFont font) throws IOException {
         this.document = document;
         this.font = font;
         this.outline = new PDDocumentOutline();
         document.getDocumentCatalog().setDocumentOutline(this.outline);
         this.nextPage(false);
      }

      private void bookmark(String title, boolean child) {
         PDOutlineItem item = new PDOutlineItem();
         item.setTitle(title != null && !title.isBlank() ? title : "未命名");
         PDPageXYZDestination dest = new PDPageXYZDestination();
         dest.setPage(this.page);
         dest.setLeft(32);
         dest.setTop((int)Math.max(0.0F, this.y));
         item.setDestination(dest);
         if (child && this.sectionItem != null) {
            this.sectionItem.addLast(item);
            this.sectionItem.openNode();
         } else {
            this.outline.addLast(item);
            this.sectionItem = item;
         }

         this.outline.openNode();
      }

      private void cover(ReportDocumentWriter.ReportDoc doc) throws IOException {
         float titleH = 36.0F;
         float subH = doc.subtitle() != null && !doc.subtitle().isBlank() ? 20.0F : 0.0F;
         this.fill(32.0F, this.y - titleH - subH, this.width, titleH + subH, 27, 58, 95);
         if (subH > 0.0F) {
            this.fill(32.0F, this.y - titleH - subH, this.width, subH, 36, 74, 115);
            this.text(32.0F, this.y - titleH - subH + 6.0F, this.width, ReportDocumentWriter.nullToEmpty(doc.subtitle()), 10.0F, 255, 255, 255, true);
         }

         String title = this.numbers.next(1, ReportDocumentWriter.nullToEmpty(doc.title()));
         this.text(32.0F, this.y - titleH + 10.0F, this.width, title, 16.0F, 255, 255, 255, true);
         this.bookmark(title, false);
         this.y -= titleH + subH + 12.0F;
         this.kvGrid(ReportDocumentWriter.safe(doc.meta()));
         this.metricCards(ReportDocumentWriter.safe(doc.metrics()));
         if (doc.footer() != null && !doc.footer().isBlank()) {
            this.y -= 4.0F;
            this.text(32.0F, this.y - 12.0F, this.width, doc.footer(), 8.0F, 91, 107, 124, false);
            this.y -= 16.0F;
         }
      }

      private void kvGrid(List<ReportDocumentWriter.Pair> pairs) throws IOException {
         if (!pairs.isEmpty()) {
            float rowH = 20.0F;
            float labelW = 92.0F;
            float valueW = (this.width - 8.0F) / 2.0F - labelW;
            int rows = (pairs.size() + 1) / 2;

            for (int i = 0; i < rows; i++) {
               this.ensure(rowH + 2.0F);
               float x = 32.0F;
               this.drawKv(x, this.y - rowH, labelW, valueW, rowH, ReportDocumentWriter.pairAt(pairs, i * 2));
               this.drawKv(x + labelW + valueW + 8.0F, this.y - rowH, labelW, valueW, rowH, ReportDocumentWriter.pairAt(pairs, i * 2 + 1));
               this.y -= rowH;
            }

            this.y -= 10.0F;
         }
      }

      private void drawKv(float x, float bottom, float labelW, float valueW, float h, ReportDocumentWriter.Pair pair) throws IOException {
         this.fill(x, bottom, labelW, h, 238, 243, 248);
         this.fill(x + labelW, bottom, valueW, h, 255, 255, 255);
         this.strokeRect(x, bottom, labelW + valueW, h);
         String label = pair == null ? "" : ReportDocumentWriter.nullToEmpty(pair.label());
         String value = pair == null ? "" : ReportDocumentWriter.nullToEmpty(pair.value());
         this.text(x + 6.0F, bottom + 5.0F, labelW - 10.0F, label, 9.0F, 27, 58, 95, false);
         this.text(x + labelW + 6.0F, bottom + 5.0F, valueW - 10.0F, value, 9.0F, 31, 42, 55, false);
      }

      private void metricCards(List<ReportDocumentWriter.Pair> metrics) throws IOException {
         if (!metrics.isEmpty()) {
            float gap = 8.0F;
            float cardW = (this.width - gap * (metrics.size() - 1)) / metrics.size();
            float h = 42.0F;
            this.ensure(h + 8.0F);
            float x = 32.0F;

            for (ReportDocumentWriter.Pair pair : metrics) {
               this.fill(x, this.y - h, cardW, h - 16.0F, 232, 240, 248);
               this.fill(x, this.y - 16.0F, cardW, 16.0F, 27, 58, 95);
               this.strokeRect(x, this.y - h, cardW, h);
               this.text(x, this.y - 12.0F, cardW, ReportDocumentWriter.nullToEmpty(pair.label()), 8.0F, 255, 255, 255, true);
               this.text(x, this.y - h + 8.0F, cardW, ReportDocumentWriter.nullToEmpty(pair.value()), 12.0F, 27, 58, 95, true);
               x += cardW + gap;
            }

            this.y -= h + 14.0F;
         }
      }

      private void section(ReportDocumentWriter.Table table) throws IOException {
         List<String> headers = table.headers() == null ? List.of() : table.headers();
         if (!headers.isEmpty()) {
            float bar = 22.0F;
            this.ensure(bar + 18.0F);
            String title = this.numbers.next(1, ReportDocumentWriter.nullToEmpty(table.name()));
            this.bookmark(title, false);
            this.fill(32.0F, this.y - bar, this.width, bar, 27, 58, 95);
            this.text(40.0F, this.y - 15.0F, this.width - 16.0F, title, 11.0F, 255, 255, 255, false);
            this.y -= bar;
            if (table.summary() != null && !table.summary().isBlank()) {
               float sub = 16.0F;
               this.fill(32.0F, this.y - sub, this.width, sub, 244, 247, 250);
               this.text(40.0F, this.y - 12.0F, this.width - 16.0F, table.summary(), 8.0F, 91, 107, 124, false);
               this.y -= sub;
            }

            if (headers.size() > 8) {
               this.recordCards(table, headers);
            } else {
               float[] widths = this.columnWidths(table.widths(), headers.size());
               this.drawDataRow(headers.toArray(String[]::new), widths, true, false);
               List<String[]> rows = (table.rows() == null ? List.<String[]>of() : table.rows());

               for (int i = 0; i < rows.size(); i++) {
                  if (this.y - 18.0F < 36.0F) {
                     this.nextPage(true);
                     this.drawDataRow(headers.toArray(String[]::new), widths, true, false);
                  }

                  this.drawDataRow(rows.get(i), widths, false, i % 2 == 1);
               }

               if (table.total() != null) {
                  if (this.y - 18.0F < 36.0F) {
                     this.nextPage(true);
                     this.drawDataRow(headers.toArray(String[]::new), widths, true, false);
                  }

                  this.drawDataRow(table.total(), widths, false, false, true);
               }

               this.y -= 14.0F;
            }
         }
      }

      private void recordCards(ReportDocumentWriter.Table table, List<String> headers) throws IOException {
         int titleIdx = ReportDocumentWriter.titleColumn(headers);

         for (String[] row : (table.rows() == null ? List.<String[]>of() : table.rows())) {
            this.ensure(24.0F);
            String heading = this.numbers.next(2, ReportDocumentWriter.headingOf(row, titleIdx));
            this.bookmark(heading, true);
            this.fill(32.0F, this.y - 22.0F, this.width, 22.0F, 36, 74, 115);
            this.text(40.0F, this.y - 16.0F, this.width - 16.0F, heading, 11.0F, 255, 255, 255, false);
            this.y -= 22.0F;

            for (ReportDocumentWriter.Pair field : ReportDocumentWriter.fieldsExcept(headers, row, -1)) {
               this.drawField(field);
            }

            this.y -= 10.0F;
         }

         if (table.total() != null && table.total().length > 1) {
            this.ensure(16.0F);
            this.text(32.0F, this.y - 12.0F, this.width, "合计 " + ReportDocumentWriter.nullToEmpty(table.total()[1]) + " 条", 9.0F, 27, 58, 95, false);
            this.y -= 18.0F;
         }
      }

      private void drawField(ReportDocumentWriter.Pair field) throws IOException {
         float labelW = 88.0F;
         float valueW = this.width - labelW;
         List<String> lines = this.wrap(ReportDocumentWriter.nullToEmpty(field.value()), 9.0F, valueW - 12.0F);
         float h = Math.max(18.0F, lines.size() * 12.0F + 6.0F);
         this.ensure(h);
         float bottom = this.y - h;
         this.fill(32.0F, bottom, labelW, h, 238, 243, 248);
         this.fill(32.0F + labelW, bottom, valueW, h, 255, 255, 255);
         this.strokeRect(32.0F, bottom, this.width, h);
         this.text(38.0F, bottom + h - 14.0F, labelW - 10.0F, ReportDocumentWriter.nullToEmpty(field.label()), 8.0F, 27, 58, 95, false);
         float baseline = bottom + h - 14.0F;

         for (String line : lines) {
            this.text(32.0F + labelW + 6.0F, baseline, valueW - 12.0F, line, 9.0F, 31, 42, 55, false);
            baseline -= 12.0F;
         }

         this.y = bottom;
      }

      private List<String> wrap(String text, float size, float maxWidth) throws IOException {
         String value = text == null ? "" : text.replace("\r", " ").replace("\n", " ").trim();
         if (value.isEmpty()) {
            return List.of("—");
         } else {
            List<String> lines = new ArrayList<>();
            int start = 0;

            while (start < value.length() && lines.size() < 30) {
               int fitEnd = start;
               int end = start + 1;

               while (end <= value.length() && this.textWidth(value.substring(start, end), size) <= maxWidth) {
                  fitEnd = end++;
               }

               if (fitEnd == start) {
                  fitEnd = Math.min(value.length(), start + 1);
               }

               if (lines.size() == 29 && fitEnd < value.length()) {
                  lines.add(this.fit(value.substring(start), size, maxWidth));
                  break;
               }

               lines.add(value.substring(start, fitEnd));
               start = fitEnd;
            }

            return lines;
         }
      }

      private void drawDataRow(String[] values, float[] widths, boolean header, boolean alt) throws IOException {
         this.drawDataRow(values, widths, header, alt, false);
      }

      private void drawDataRow(String[] values, float[] widths, boolean header, boolean alt, boolean total) throws IOException {
         float h = 18.0F;
         float x = 32.0F;

         for (int i = 0; i < widths.length; i++) {
            if (header) {
               this.fill(x, this.y - h, widths[i], h, 27, 58, 95);
            } else if (total) {
               this.fill(x, this.y - h, widths[i], h, 201, 220, 238);
            } else if (alt) {
               this.fill(x, this.y - h, widths[i], h, 243, 246, 250);
            } else {
               this.fill(x, this.y - h, widths[i], h, 255, 255, 255);
            }

            this.strokeRect(x, this.y - h, widths[i], h);
            String text = values != null && i < values.length && values[i] != null ? values[i] : "";
            int r = header ? 255 : 31;
            int g = header ? 255 : 42;
            int b = header ? 255 : 55;
            this.text(x + 3.0F, this.y - h + 5.0F, widths[i] - 6.0F, text.replace("\r", " ").replace("\n", " "), header ? 8.0F : 8.0F, r, g, b, header);
            x += widths[i];
         }

         this.y -= h;
      }

      private void ensure(float needed) throws IOException {
         if (this.y - needed < 36.0F) {
            this.nextPage(true);
         }
      }

      private void fill(float x, float bottom, float w, float h, int r, int g, int b) throws IOException {
         this.stream.setNonStrokingColor(r, g, b);
         this.stream.addRect(x, bottom, w, h);
         this.stream.fill();
      }

      private void strokeRect(float x, float bottom, float w, float h) throws IOException {
         this.stream.setStrokingColor(197, 208, 220);
         this.stream.setLineWidth(0.4F);
         this.stream.addRect(x, bottom, w, h);
         this.stream.stroke();
      }

      private void text(float x, float baseline, float maxWidth, String value, float size, int r, int g, int b, boolean center) throws IOException {
         String shown = this.fit(value == null ? "" : value, size, maxWidth);
         float drawX = x;
         if (center) {
            drawX = x + Math.max(0.0F, (maxWidth - this.textWidth(shown, size)) / 2.0F);
         }

         this.stream.setNonStrokingColor(r, g, b);
         this.stream.beginText();
         this.stream.setFont(this.font, size);
         this.stream.newLineAtOffset(drawX, baseline);
         this.stream.showText(shown);
         this.stream.endText();
      }

      private float[] columnWidths(int[] weights, int cols) {
         float[] out = new float[cols];
         int sum = 0;
         if (weights != null) {
            for (int i = 0; i < cols && i < weights.length; i++) {
               sum += Math.max(weights[i], 1);
            }
         }

         if (sum <= 0) {
            float each = this.width / cols;

            for (int i = 0; i < cols; i++) {
               out[i] = each;
            }

            return out;
         } else {
            float used = 0.0F;

            for (int i = 0; i < cols; i++) {
               int weight = weights != null && i < weights.length ? Math.max(weights[i], 1) : 1;
               out[i] = i == cols - 1 ? this.width - used : this.width * weight / sum;
               used += out[i];
            }

            return out;
         }
      }

      private String fit(String text, float size, float maxWidth) throws IOException {
         if (text != null && !text.isEmpty()) {
            if (this.textWidth(text, size) <= maxWidth) {
               return text;
            } else {
               String ellipsis = "...";
               int end = text.length();

               while (end > 0 && this.textWidth(text.substring(0, end) + ellipsis, size) > maxWidth) {
                  end--;
               }

               return (end <= 0 ? "" : text.substring(0, end)) + ellipsis;
            }
         } else {
            return "";
         }
      }

      private float textWidth(String text, float size) throws IOException {
         try {
            return this.font.getStringWidth(text) / 1000.0F * size;
         } catch (IllegalArgumentException var4) {
            return this.maxWidthFallback(text, size);
         }
      }

      private float maxWidthFallback(String text, float size) {
         return text.length() * size;
      }

      private void nextPage(boolean continued) throws IOException {
         if (this.stream != null) {
            this.stream.close();
         }

         this.pageNo++;
         this.page = new PDPage(this.pageSize);
         this.document.addPage(this.page);
         this.stream = new PDPageContentStream(this.document, this.page);
         this.y = this.pageSize.getHeight() - 32.0F;
         if (continued) {
            this.text(32.0F, 16.0F, this.width, "补阙  ·  第 " + this.pageNo + " 页", 8.0F, 91, 107, 124, false);
         }
      }

      private void finish() throws IOException {
         if (this.stream != null) {
            this.text(32.0F, 16.0F, this.width, "补阙  ·  第 " + this.pageNo + " 页", 8.0F, 91, 107, 124, false);
            this.stream.close();
            this.stream = null;
         }
      }
   }

   private record FontHold(PDFont font, TrueTypeCollection collection) implements Closeable {
      @Override
      public void close() throws IOException {
         if (this.collection != null) {
            this.collection.close();
         }
      }
   }

   static final class HeadingNumbers {
      private int h1;
      private int h2;

      String next(int level, String text) {
         String body = text != null && !text.isBlank() ? text.trim() : "未命名";
         if (level <= 1) {
            this.h1++;
            this.h2 = 0;
            return chinese(this.h1) + ". " + body;
         } else {
            this.h2++;
            return Math.max(this.h1, 1) + "." + this.h2 + " " + body;
         }
      }

      private static String chinese(int n) {
         String[] digit = new String[]{"", "一", "二", "三", "四", "五", "六", "七", "八", "九"};
         if (n <= 0) {
            return String.valueOf(n);
         } else if (n < 10) {
            return digit[n];
         } else if (n < 20) {
            return "十" + digit[n - 10];
         } else if (n < 100) {
            int tens = n / 10;
            int ones = n % 10;
            return digit[tens] + "十" + (ones == 0 ? "" : digit[ones]);
         } else {
            return String.valueOf(n);
         }
      }
   }

   public record NamedFile(String name, byte[] bytes) {
   }

   public record Pair(String label, String value) {
   }

   public record ReportDoc(
      String title,
      String subtitle,
      List<ReportDocumentWriter.Pair> meta,
      List<ReportDocumentWriter.Pair> metrics,
      String footer,
      List<ReportDocumentWriter.Table> tables
   ) {
   }

   public record Table(String name, String summary, List<String> headers, List<String[]> rows, String[] total, int[] widths) {
   }
}
