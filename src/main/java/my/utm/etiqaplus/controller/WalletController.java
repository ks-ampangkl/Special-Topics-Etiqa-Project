package my.utm.etiqaplus.controller;

import jakarta.servlet.http.HttpSession;
import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.domain.PayoutRequest;
import my.utm.etiqaplus.domain.Wallet;
import my.utm.etiqaplus.domain.WalletTransaction;
import my.utm.etiqaplus.service.PayoutService;
import my.utm.etiqaplus.service.ReportBuilderService;
import my.utm.etiqaplus.service.WalletService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/wallet")
public class WalletController {

    private final WalletService walletService;
    private final PayoutService payoutService;
    private final ReportBuilderService reportService;

    public WalletController(WalletService walletService,
                            PayoutService payoutService,
                            ReportBuilderService reportService) {
        this.walletService = walletService;
        this.payoutService = payoutService;
        this.reportService = reportService;
        System.out.println("WalletController WalletService: " + System.identityHashCode(walletService));
    }

    @GetMapping
    public String showWalletDashboard(@RequestParam(value = "month", required = false) Integer month,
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

        Wallet wallet = walletService.getWalletByCustomerId(customer.getId());
        List<WalletTransaction> monthlyTx = reportService.getTransactionsForMonth(
                customer.getId(), selectedYear, selectedMonth);

        List<WalletTransaction> disbursements = monthlyTx.stream()
                .filter(tx -> "DISBURSEMENT".equalsIgnoreCase(tx.getType()))
                .toList();

        List<WalletTransaction> withdrawals = monthlyTx.stream()
                .filter(tx -> "WITHDRAWAL".equalsIgnoreCase(tx.getType()))
                .toList();

        List<PayoutRequest> pendingRequests = payoutService.getPayoutRequests(
                customer.getId(), "PENDING", "newest");

        List<ReportBuilderService.DailySpending> dailySpending = reportService.getDailySpending(
                monthlyTx, selectedYear, selectedMonth);

        List<Integer> chartDays = dailySpending.stream().map(ReportBuilderService.DailySpending::day).toList();
        List<BigDecimal> chartAmounts = dailySpending.stream().map(ReportBuilderService.DailySpending::totalSpent).toList();

        model.addAttribute("customer", customer);
        model.addAttribute("wallet", wallet);
        model.addAttribute("selectedMonth", selectedMonth);
        model.addAttribute("selectedYear", selectedYear);
        model.addAttribute("disbursements", disbursements);
        model.addAttribute("withdrawals", withdrawals);
        model.addAttribute("pendingRequests", pendingRequests);
        model.addAttribute("chartDays", chartDays);
        model.addAttribute("chartAmounts", chartAmounts);

        return "wallet";
    }
}