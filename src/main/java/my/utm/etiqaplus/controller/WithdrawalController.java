package my.utm.etiqaplus.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.form.WithdrawalForm;
import my.utm.etiqaplus.service.WalletService;

@Controller
@RequestMapping("/withdraw")
public class WithdrawalController {

    private final WalletService walletService;

    public WithdrawalController(WalletService walletService) {
        this.walletService = walletService;
        System.out.println("WithdrawalController WalletService: " + System.identityHashCode(walletService));
    }

    // Active Wallet Validation Endpoint (UC004 Step 2)
    @GetMapping("/validate-wallet")
    @ResponseBody
    public ResponseEntity<?> validateWallet(HttpSession session) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Session expired. Please log in again."));
        }
        return ResponseEntity.ok(walletService.validateWalletForWithdrawal(customer.getId()));
    }

    @GetMapping
    public String showWithdrawPage(HttpSession session, Model model) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return "redirect:/demo-login";
        }
        if (!model.containsAttribute("withdrawalForm")) {
            model.addAttribute("withdrawalForm", new WithdrawalForm());
        }
        populateWithdrawModel(model, customer);
        return "withdraw";
    }

    @PostMapping
    public String submitWithdrawal(@Valid @ModelAttribute("withdrawalForm") WithdrawalForm form,
                                   BindingResult bindingResult,
                                   HttpSession session,
                                   Model model,
                                   RedirectAttributes redirectAttributes) {
        Customer customer = (Customer) session.getAttribute("loggedInCustomer");
        if (customer == null) {
            return "redirect:/demo-login";
        }

        WalletService.WalletValidationStatus status =
                walletService.validateWalletForWithdrawal(customer.getId());
        if (!status.active()) {
            model.addAttribute("popupType", "error");
            model.addAttribute("popupTitle", "Wallet Inactive / Suspended");
            model.addAttribute("popupMessage", status.message());
            populateWithdrawModel(model, customer);
            return "withdraw";
        }
        if (!status.sufficientBalance()) {
            model.addAttribute("globalError", status.message());
            populateWithdrawModel(model, customer);
            return "withdraw";
        }

        if (bindingResult.hasErrors()) {
            populateWithdrawModel(model, customer);
            return "withdraw";
        }

        try {
            WalletService.WithdrawalResult result = walletService.withdrawFunds(customer.getId(), form);

            redirectAttributes.addFlashAttribute("popupType", "success");
            redirectAttributes.addFlashAttribute("popupTitle", "Withdrawal Confirmed");
            redirectAttributes.addFlashAttribute("popupMessage",
                    "RM " + result.transaction().getAmount() + " transferred (" + result.transaction().getDescription()
                            + "). Ref: " + result.transaction().getReferenceId()
                            + " | Updated Balance: RM " + result.updatedBalance());

            if (result.notificationFailed()) {
                redirectAttributes.addFlashAttribute("notificationWarning",
                        "Your withdrawal succeeded and your balance has been updated, but we could not send the external confirmation alert right now.");
            }
            return "redirect:/withdraw";
        } catch (WalletService.WithdrawalValidationException ex) {
            if ("WALLET_INACTIVE".equals(ex.getErrorCode())) {
                model.addAttribute("popupType", "error");
                model.addAttribute("popupTitle", "Wallet Inactive / Suspended");
                model.addAttribute("popupMessage", ex.getMessage());
            } else if ("global".equals(ex.getField())) {
                model.addAttribute("globalError", ex.getMessage());
            } else {
                bindingResult.rejectValue(ex.getField(), "validation.error", ex.getMessage());
            }
            populateWithdrawModel(model, customer);
            return "withdraw";
        } catch (Exception ex) {
            // E3: Processing / network error — @Transactional rolled back, no funds deducted
            model.addAttribute("globalError",
                    "Withdrawal could not be completed due to a processing error. No funds were deducted. Please retry.");
            populateWithdrawModel(model, customer);
            return "withdraw";
        }
    }

    private void populateWithdrawModel(Model model, Customer customer) {
        WalletService.WalletValidationStatus status =
                walletService.validateWalletForWithdrawal(customer.getId());

        model.addAttribute("customer", customer);
        model.addAttribute("walletStatus", status);
        model.addAttribute("bankAccounts", walletService.getBankAccounts(customer.getId()));
        model.addAttribute("recentWithdrawals", walletService.getRecentWithdrawals(customer.getId()));

        // E1: Automatically show Realtime Notification Popup when wallet is suspended/inactive
        if (!status.active() && !model.containsAttribute("popupMessage")) {
            model.addAttribute("popupType", "error");
            model.addAttribute("popupTitle", "Wallet Access Restricted");
            model.addAttribute("popupMessage", status.message());
        }
    }
}