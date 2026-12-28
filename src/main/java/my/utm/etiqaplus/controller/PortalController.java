package my.utm.etiqaplus.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.domain.PayoutRequest;
import my.utm.etiqaplus.domain.Wallet;
import my.utm.etiqaplus.service.PayoutService;

@Controller
@RequestMapping("/portal")
public class PortalController {

    private final PayoutService payoutService;

    public PortalController(PayoutService payoutService) {
        this.payoutService = payoutService;
        System.out.println("PortalController PayoutService: " + System.identityHashCode(payoutService));
    }

    @GetMapping
    public String showPortal(@RequestParam(value = "status", defaultValue = "ALL") String status,
                             @RequestParam(value = "sort", defaultValue = "newest") String sort,
                             HttpSession session,
                             Model model) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return "redirect:/demo-login";
        }

        model.addAttribute("customer", customer);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedSort", sort);

        try {
            Wallet wallet = payoutService.getWalletByCustomerId(customer.getId());
            List<PayoutRequest> requests = payoutService.getPayoutRequests(customer.getId(), status, sort);
            model.addAttribute("wallet", wallet);
            model.addAttribute("remainingLimit", payoutService.getRemainingLimit(wallet));
            model.addAttribute("requests", requests);
        } catch (Exception ex) {
            model.addAttribute("loadError", "Unable to retrieve payout status data right now. Please retry.");
            model.addAttribute("requests", List.of());
        }
        return "portal";
    }

    @GetMapping("/requests/{id}")
    public String viewRequestDetails(@PathVariable("id") Long id,
                                     HttpSession session,
                                     Model model,
                                     RedirectAttributes redirectAttributes) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return "redirect:/demo-login";
        }

        Optional<PayoutRequest> reqOpt = payoutService.findPayoutRequestForCustomer(id, customer.getId());
        if (reqOpt.isEmpty()) {
            redirectAttributes.addFlashAttribute("portalError", "Payout request not found.");
            return "redirect:/portal";
        }

        model.addAttribute("customer", customer);
        model.addAttribute("request", reqOpt.get());
        model.addAttribute("documents", payoutService.getDocumentsForRequest(id));
        return "payout-detail";
    }
}