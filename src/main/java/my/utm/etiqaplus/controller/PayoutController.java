package my.utm.etiqaplus.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.domain.PayoutRequest;
import my.utm.etiqaplus.domain.Wallet;
import my.utm.etiqaplus.form.PayoutRequestForm;
import my.utm.etiqaplus.service.PayoutService;

@Controller
@RequestMapping("/payout")
public class PayoutController {

    private final PayoutService payoutService;

    public PayoutController(PayoutService payoutService) {
        this.payoutService = payoutService;
        System.out.println("PayoutController PayoutService: " + System.identityHashCode(payoutService));
    }

    @GetMapping("/new")
    public String showPayoutForm(HttpSession session, Model model) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return "redirect:/demo-login";
        }
        model.addAttribute("payoutForm", new PayoutRequestForm());
        populatePayoutModel(model, customer);
        return "payout-form";
    }

    @PostMapping("/new")
    public String submitPayout(@Valid @ModelAttribute("payoutForm") PayoutRequestForm form,
                               BindingResult bindingResult,
                               @RequestParam(value = "files", required = false) List<MultipartFile> files,
                               HttpSession session,
                               Model model,
                               RedirectAttributes redirectAttributes) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return "redirect:/demo-login";
        }

        String eligibilityError = payoutService.checkEligibility(customer.getId());
        if (eligibilityError != null) {
            model.addAttribute("globalError", eligibilityError);
            populatePayoutModel(model, customer);
            return "payout-form";
        }

        if (bindingResult.hasErrors()) {
            // Also check files so user sees all missing fields at once
            if (files == null || files.stream().allMatch(f -> f == null || f.isEmpty())) {
                model.addAttribute("fileError", "Please upload at least one supporting document (PDF, JPG, or PNG).");
            }
            populatePayoutModel(model, customer);
            return "payout-form";
        }

        try {
            PayoutService.PayoutSubmissionResult submission =
                    payoutService.submitPayoutRequest(customer.getId(), form, files);
            if (submission.notificationFailed()) {
                redirectAttributes.addFlashAttribute("notificationWarning",
                        "Your claim was saved as Pending, but we could not send the confirmation alert right now. Our system will retry automatically.");
            }
            return "redirect:/payout/confirmation/" + submission.request().getId();
        } catch (PayoutService.PayoutValidationException ex) {
            if ("files".equals(ex.getField())) {
                model.addAttribute("fileError", ex.getMessage());
            } else if ("global".equals(ex.getField())) {
                model.addAttribute("globalError", ex.getMessage());
            } else {
                bindingResult.rejectValue(ex.getField(), "validation.error", ex.getMessage());
            }
            populatePayoutModel(model, customer);
            return "payout-form";
        } catch (Exception ex) {
            model.addAttribute("globalError",
                    "Submission failed due to a processing error. No request or files were saved. Please try again.");
            populatePayoutModel(model, customer);
            return "payout-form";
        }
    }

    @GetMapping("/confirmation/{id}")
    public String showConfirmation(@PathVariable("id") Long id,
                                   HttpSession session,
                                   Model model,
                                   RedirectAttributes redirectAttributes) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return "redirect:/demo-login";
        }

        Optional<PayoutRequest> reqOpt = payoutService.findPayoutRequestForCustomer(id, customer.getId());
        if (reqOpt.isEmpty()) {
            redirectAttributes.addFlashAttribute("portalError", "Confirmation record not found.");
            return "redirect:/portal";
        }

        model.addAttribute("customer", customer);
        model.addAttribute("request", reqOpt.get());
        model.addAttribute("documents", payoutService.getDocumentsForRequest(id));
        return "payout-confirmation";
    }

    private void populatePayoutModel(Model model, Customer customer) {
        Wallet wallet = payoutService.getWalletByCustomerId(customer.getId());
        String eligibilityError = payoutService.checkEligibility(customer.getId());

        model.addAttribute("customer", customer);
        model.addAttribute("wallet", wallet);
        model.addAttribute("remainingLimit", payoutService.getRemainingLimit(wallet));
        model.addAttribute("policies", payoutService.getActivePolicies(customer.getId()));
        model.addAttribute("bankAccounts", payoutService.getBankAccounts(customer.getId()));
        model.addAttribute("eligibilityError", eligibilityError);
        model.addAttribute("canSubmit", eligibilityError == null);
    }
}