package my.utm.etiqaplus.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.form.BankAccountForm;
import my.utm.etiqaplus.service.PayoutService;

@Controller
@RequestMapping("/bank-accounts")
public class BankAccountController {

    private final PayoutService payoutService;

    public BankAccountController(PayoutService payoutService) {
        this.payoutService = payoutService;
    }

    @GetMapping("/new")
    public String showForm(@RequestParam(value = "returnTo", defaultValue = "payout") String returnTo,
                           HttpSession session,
                           Model model) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return "redirect:/demo-login";
        }
        model.addAttribute("bankForm", new BankAccountForm());
        model.addAttribute("returnTo", sanitizeReturnTo(returnTo));
        model.addAttribute("customer", customer);
        return "bank-account-form";
    }

    @PostMapping("/new")
    public String addAccount(@Valid @ModelAttribute("bankForm") BankAccountForm form,
                             BindingResult bindingResult,
                             @RequestParam(value = "returnTo", defaultValue = "payout") String returnTo,
                             HttpSession session,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return "redirect:/demo-login";
        }
        String safeTarget = sanitizeReturnTo(returnTo);
        if (bindingResult.hasErrors()) {
            model.addAttribute("returnTo", safeTarget);
            model.addAttribute("customer", customer);
            return "bank-account-form";
        }

        payoutService.addBankAccount(customer.getId(), form);
        redirectAttributes.addFlashAttribute("successMessage",
                "Bank account added and verified: " + form.getBankName() + " (" + form.getAccountNumber() + ")");

        if ("withdraw".equals(safeTarget)) {
            return "redirect:/withdraw";
        }
        return "redirect:/payout/new";
    }

    private String sanitizeReturnTo(String returnTo) {
        return "withdraw".equalsIgnoreCase(returnTo) ? "withdraw" : "payout";
    }
}