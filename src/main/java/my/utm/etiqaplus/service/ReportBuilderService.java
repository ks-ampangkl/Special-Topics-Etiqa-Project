package my.utm.etiqaplus.service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Service;

import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.domain.WalletTransaction;
import my.utm.etiqaplus.repository.WalletTransactionRepository;

@Service
public class ReportBuilderService {

    public record ReportEntry(
            String referenceId,
            String date,
            String category,
            String description,
            BigDecimal amount
    ) {}

    public record DailySpending(int day, BigDecimal totalSpent) {}

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final WalletTransactionRepository txRepo;

    public ReportBuilderService(WalletTransactionRepository txRepo) {
        this.txRepo = txRepo;
    }

    public List<WalletTransaction> getTransactionsForMonth(Long customerId, int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.atEndOfMonth().atTime(23, 59, 59);
        return txRepo.findByCustomerIdAndCreatedAtBetweenOrderByCreatedAtDesc(customerId, start, end);
    }

    public List<DailySpending> getDailySpending(List<WalletTransaction> monthlyTx, int year, int month) {
        int daysInMonth = YearMonth.of(year, month).lengthOfMonth();
        Map<Integer, BigDecimal> totalsByDay = new LinkedHashMap<>();
        for (int d = 1; d <= daysInMonth; d++) {
            totalsByDay.put(d, BigDecimal.ZERO);
        }
        for (WalletTransaction tx : monthlyTx) {
            if ("WITHDRAWAL".equalsIgnoreCase(tx.getType())) {
                int day = tx.getCreatedAt().getDayOfMonth();
                totalsByDay.put(day, totalsByDay.get(day).add(tx.getAmount()));
            }
        }
        return totalsByDay.entrySet().stream()
                .map(e -> new DailySpending(e.getKey(), e.getValue()))
                .toList();
    }

    public List<ReportEntry> getFilteredReportEntries(Long customerId, int year, int month, String category) {
        List<WalletTransaction> monthlyTx = getTransactionsForMonth(customerId, year, month);
        String filter = (category == null || category.isBlank()) ? "ALL" : category.toUpperCase(Locale.ROOT);

        List<ReportEntry> entries = new ArrayList<>();
        for (WalletTransaction tx : monthlyTx) {
            String classified = classify(tx);
            if (!"ALL".equals(filter) && !matchesCategory(classified, filter)) {
                continue;
            }
            entries.add(new ReportEntry(
                    tx.getReferenceId(),
                    tx.getCreatedAt().format(DATE_FMT),
                    classified,
                    tx.getDescription() != null ? tx.getDescription() : "-",
                    tx.getAmount()
            ));
        }
        return entries;
    }

    private String classify(WalletTransaction tx) {
        if ("DISBURSEMENT".equalsIgnoreCase(tx.getType())) {
            String desc = tx.getDescription() == null ? "" : tx.getDescription().toLowerCase(Locale.ROOT);
            return desc.contains("payout") ? "Payouts" : "Claims/Credits";
        }
        return "Withdrawals";
    }

    private boolean matchesCategory(String classified, String filter) {
        return switch (filter) {
            case "CLAIMS_CREDITS" -> "Claims/Credits".equals(classified);
            case "PAYOUTS" -> "Payouts".equals(classified);
            case "WITHDRAWALS" -> "Withdrawals".equals(classified);
            default -> true;
        };
    }

    public byte[] buildPdf(Customer customer, int year, int month, String category, List<ReportEntry> entries) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            com.lowagie.text.Document doc = new com.lowagie.text.Document(PageSize.A4);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10);
            Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);

            doc.add(new Paragraph("Etiqa+ Financial Statement Report", titleFont));
            doc.add(new Paragraph("Customer: " + customer.getFullName() + " (" + customer.getCustomerCode() + ")", subFont));
            doc.add(new Paragraph("Period: " + YearMonth.of(year, month) + " | Category: " + category, subFont));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100);
            for (String h : List.of("Reference ID", "Date", "Category", "Description", "Amount (RM)")) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headFont));
                table.addCell(cell);
            }

            BigDecimal total = BigDecimal.ZERO;
            for (ReportEntry e : entries) {
                table.addCell(new Phrase(e.referenceId(), subFont));
                table.addCell(new Phrase(e.date(), subFont));
                table.addCell(new Phrase(e.category(), subFont));
                table.addCell(new Phrase(e.description(), subFont));
                table.addCell(new Phrase(e.amount().toPlainString(), subFont));
                total = total.add(e.amount());
            }

            doc.add(table);
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Total Amount: RM " + total.toPlainString(), headFont));
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new RuntimeException("Failed to generate PDF report.", ex);
        }
    }

    public byte[] buildExcel(Customer customer, int year, int month, String category, List<ReportEntry> entries) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Financial Report");
            Row meta = sheet.createRow(0);
            meta.createCell(0).setCellValue("Etiqa+ Financial Report - " + customer.getFullName()
                    + " (" + YearMonth.of(year, month) + ", " + category + ")");

            Row header = sheet.createRow(2);
            String[] cols = {"Reference ID", "Date", "Category", "Description", "Amount (RM)"};
            for (int i = 0; i < cols.length; i++) {
                header.createCell(i).setCellValue(cols[i]);
            }

            int rowIdx = 3;
            for (ReportEntry e : entries) {
                Row r = sheet.createRow(rowIdx++);
                r.createCell(0).setCellValue(e.referenceId());
                r.createCell(1).setCellValue(e.date());
                r.createCell(2).setCellValue(e.category());
                r.createCell(3).setCellValue(e.description());
                r.createCell(4).setCellValue(e.amount().doubleValue());
            }
            for (int i = 0; i < cols.length; i++) {
                sheet.autoSizeColumn(i);
            }

            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new RuntimeException("Failed to generate Excel report.", ex);
        }
    }

    public byte[] buildDocx(Customer customer, int year, int month, String category, List<ReportEntry> entries) {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph title = doc.createParagraph();
            XWPFRun run = title.createRun();
            run.setBold(true);
            run.setFontSize(15);
            run.setText("Etiqa+ Financial Statement Report");

            XWPFParagraph meta = doc.createParagraph();
            meta.createRun().setText("Customer: " + customer.getFullName() + " (" + customer.getCustomerCode()
                    + ") | Period: " + YearMonth.of(year, month) + " | Category: " + category);

            XWPFTable table = doc.createTable();
            XWPFTableRow headerRow = table.getRow(0);
            headerRow.getCell(0).setText("Reference ID");
            headerRow.addNewTableCell().setText("Date");
            headerRow.addNewTableCell().setText("Category");
            headerRow.addNewTableCell().setText("Description");
            headerRow.addNewTableCell().setText("Amount (RM)");

            for (ReportEntry e : entries) {
                XWPFTableRow row = table.createRow();
                row.getCell(0).setText(e.referenceId());
                row.getCell(1).setText(e.date());
                row.getCell(2).setText(e.category());
                row.getCell(3).setText(e.description());
                row.getCell(4).setText(e.amount().toPlainString());
            }

            doc.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new RuntimeException("Failed to generate DOCX report.", ex);
        }
    }

    public byte[] buildXml(Customer customer, int year, int month, String category, List<ReportEntry> entries) {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<financialReport>\n");
        xml.append("  <customerCode>").append(escapeXml(customer.getCustomerCode())).append("</customerCode>\n");
        xml.append("  <customerName>").append(escapeXml(customer.getFullName())).append("</customerName>\n");
        xml.append("  <period>").append(YearMonth.of(year, month)).append("</period>\n");
        xml.append("  <category>").append(escapeXml(category)).append("</category>\n");
        xml.append("  <transactions>\n");
        for (ReportEntry e : entries) {
            xml.append("    <transaction>\n");
            xml.append("      <referenceId>").append(escapeXml(e.referenceId())).append("</referenceId>\n");
            xml.append("      <date>").append(escapeXml(e.date())).append("</date>\n");
            xml.append("      <category>").append(escapeXml(e.category())).append("</category>\n");
            xml.append("      <description>").append(escapeXml(e.description())).append("</description>\n");
            xml.append("      <amount>").append(e.amount().toPlainString()).append("</amount>\n");
            xml.append("    </transaction>\n");
        }
        xml.append("  </transactions>\n");
        xml.append("</financialReport>\n");
        return xml.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}