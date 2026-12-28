package my.utm.etiqaplus.controller;

import jakarta.servlet.http.HttpSession;
import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.service.ReportBuilderService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Controller
@RequestMapping("/reports")
public class ReportController {

    private final ReportBuilderService reportService;

    public ReportController(ReportBuilderService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    public String showReportPage(@RequestParam(value = "month", required = false) Integer month,
                                 @RequestParam(value = "year", required = false) Integer year,
                                 HttpSession session,
                                 Model model) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return "redirect:/demo-login";
        }

        LocalDate today = LocalDate.now();
        int selectedMonth = (month != null && month >= 1 && month <= 12) ? month : today.getMonthValue();
        int selectedYear = (year != null && year >= 2020 && year <= 2035) ? year : today.getYear();

        model.addAttribute("customer", customer);
        model.addAttribute("selectedMonth", selectedMonth);
        model.addAttribute("selectedYear", selectedYear);
        return "report";
    }

    // Live Preview Endpoint (UC02 Steps 3-4 & A1)
    @GetMapping("/preview")
    @ResponseBody
    public ResponseEntity<?> previewReport(@RequestParam("month") int month,
                                           @RequestParam("year") int year,
                                           @RequestParam(value = "category", defaultValue = "ALL") String category,
                                           HttpSession session) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Session expired."));
        }
        List<ReportBuilderService.ReportEntry> entries =
                reportService.getFilteredReportEntries(customer.getId(), year, month, category);
        return ResponseEntity.ok(Map.of(
                "count", entries.size(),
                "entries", entries
        ));
    }

    // Downloadable Document Export Endpoint (UC02 Steps 6-8)
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportReport(@RequestParam("month") int month,
                                               @RequestParam("year") int year,
                                               @RequestParam(value = "category", defaultValue = "ALL") String category,
                                               @RequestParam(value = "format", defaultValue = "PDF") String format,
                                               HttpSession session) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<ReportBuilderService.ReportEntry> entries =
                reportService.getFilteredReportEntries(customer.getId(), year, month, category);
        if (entries.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        String fmt = format.toUpperCase(Locale.ROOT);
        String baseName = "etiqa-report-" + year + "-" + String.format("%02d", month);

        return switch (fmt) {
            case "EXCEL" -> ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + baseName + ".xlsx\"")
                    .contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(reportService.buildExcel(customer, year, month, category, entries));
            case "DOCX" -> ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + baseName + ".docx\"")
                    .contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                    .body(reportService.buildDocx(customer, year, month, category, entries));
            case "XML" -> ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + baseName + ".xml\"")
                    .contentType(MediaType.APPLICATION_XML)
                    .body(reportService.buildXml(customer, year, month, category, entries));
            default -> ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + baseName + ".pdf\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(reportService.buildPdf(customer, year, month, category, entries));
        };
    }
}