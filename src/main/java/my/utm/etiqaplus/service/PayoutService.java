package my.utm.etiqaplus.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import my.utm.etiqaplus.domain.BankAccount;
import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.domain.PayoutRequest;
import my.utm.etiqaplus.domain.Policy;
import my.utm.etiqaplus.domain.SupportingDocument;
import my.utm.etiqaplus.domain.Wallet;
import my.utm.etiqaplus.form.BankAccountForm;
import my.utm.etiqaplus.form.PayoutRequestForm;
import my.utm.etiqaplus.repository.BankAccountRepository;
import my.utm.etiqaplus.repository.CustomerRepository;
import my.utm.etiqaplus.repository.PayoutRequestRepository;
import my.utm.etiqaplus.repository.PolicyRepository;
import my.utm.etiqaplus.repository.SupportingDocumentRepository;
import my.utm.etiqaplus.repository.WalletRepository;

@Service
public class PayoutService {

    private static final Logger log = LoggerFactory.getLogger(PayoutService.class);

    public static final BigDecimal MIN_PAYOUT_AMOUNT = new BigDecimal("10.00");
    public static final BigDecimal MAX_CUMULATIVE_LIMIT = new BigDecimal("10000.00");

    public record PayoutSubmissionResult(PayoutRequest request, boolean notificationFailed) {}

    public static class PayoutValidationException extends RuntimeException {
        private final String field;

        public PayoutValidationException(String field, String message) {
            super(message);
            this.field = field;
        }

        public String getField() { return field; }
    }

    private final CustomerRepository customerRepo;
    private final WalletRepository walletRepo;
    private final PolicyRepository policyRepo;
    private final BankAccountRepository bankRepo;
    private final PayoutRequestRepository payoutRepo;
    private final SupportingDocumentRepository docRepo;
    private final DocumentStorageService storageService;
    private final NotificationService notificationService;

    public PayoutService(CustomerRepository customerRepo,
                         WalletRepository walletRepo,
                         PolicyRepository policyRepo,
                         BankAccountRepository bankRepo,
                         PayoutRequestRepository payoutRepo,
                         SupportingDocumentRepository docRepo,
                         DocumentStorageService storageService,
                         NotificationService notificationService) {
        this.customerRepo = customerRepo;
        this.walletRepo = walletRepo;
        this.policyRepo = policyRepo;
        this.bankRepo = bankRepo;
        this.payoutRepo = payoutRepo;
        this.docRepo = docRepo;
        this.storageService = storageService;
        this.notificationService = notificationService;
    }

    public Wallet getWalletByCustomerId(Long customerId) {
        return walletRepo.findByCustomerId(customerId)
                .orElseThrow(() -> new IllegalStateException("No eMoney wallet found for this customer."));
    }

    public BigDecimal getRemainingLimit(Wallet wallet) {
        BigDecimal remaining = MAX_CUMULATIVE_LIMIT.subtract(wallet.getCumulativePayoutRequested());
        return remaining.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : remaining;
    }

    public List<Policy> getActivePolicies(Long customerId) {
        return policyRepo.findByCustomerIdAndStatus(customerId, "ACTIVE");
    }

    public List<BankAccount> getBankAccounts(Long customerId) {
        return bankRepo.findByCustomerId(customerId);
    }

    public String checkEligibility(Long customerId) {
        Wallet wallet = getWalletByCustomerId(customerId);
        if (!"ACTIVE".equalsIgnoreCase(wallet.getStatus())) {
            return "Your eMoney wallet is currently " + wallet.getStatus()
                    + ". Payout requests are blocked until your wallet is active.";
        }
        if (wallet.getBalance().compareTo(MIN_PAYOUT_AMOUNT) < 0) {
            return "Insufficient wallet balance. A minimum available balance of RM10.00 is required to request a payout.";
        }
        if (getRemainingLimit(wallet).compareTo(MIN_PAYOUT_AMOUNT) < 0) {
            return "You have reached (or have less than RM10.00 left in) your RM10,000.00 cumulative payout limit.";
        }
        if (getActivePolicies(customerId).isEmpty()) {
            return "You do not have any active policies eligible for a payout claim.";
        }
        return null;
    }

    public List<PayoutRequest> getPayoutRequests(Long customerId, String statusFilter, String sortOrder) {
        List<PayoutRequest> raw;
        if (statusFilter == null || statusFilter.isBlank() || "ALL".equalsIgnoreCase(statusFilter)) {
            raw = payoutRepo.findByCustomerIdOrderBySubmittedAtDesc(customerId);
        } else {
            raw = payoutRepo.findByCustomerIdAndStatusOrderBySubmittedAtDesc(
                    customerId, statusFilter.toUpperCase(Locale.ROOT));
        }

        List<PayoutRequest> results = new ArrayList<>(raw);
        if ("oldest".equalsIgnoreCase(sortOrder)) {
            results.sort(Comparator.comparing(PayoutRequest::getSubmittedAt));
        } else if ("amount_desc".equalsIgnoreCase(sortOrder)) {
            results.sort(Comparator.comparing(PayoutRequest::getAmount).reversed());
        } else if ("amount_asc".equalsIgnoreCase(sortOrder)) {
            results.sort(Comparator.comparing(PayoutRequest::getAmount));
        } else {
            results.sort(Comparator.comparing(PayoutRequest::getSubmittedAt).reversed());
        }
        return results;
    }

    public Optional<PayoutRequest> findPayoutRequestForCustomer(Long requestId, Long customerId) {
        return payoutRepo.findById(requestId)
                .filter(req -> req.getCustomer().getId().equals(customerId));
    }

    public List<SupportingDocument> getDocumentsForRequest(Long requestId) {
        return docRepo.findByPayoutRequestId(requestId);
    }

    @Transactional
    public BankAccount addBankAccount(Long customerId, BankAccountForm form) {
        Customer customer = customerRepo.findById(customerId)
                .orElseThrow(() -> new IllegalStateException("Customer not found."));
        BankAccount account = new BankAccount(
                customer,
                form.getBankName().trim(),
                form.getAccountNumber().trim(),
                form.getAccountHolderName().trim()
        );
        return bankRepo.save(account);
    }

    @Transactional
    public PayoutSubmissionResult submitPayoutRequest(Long customerId,
                                                      PayoutRequestForm form,
                                                      List<MultipartFile> rawFiles) {
        Customer customer = customerRepo.findById(customerId)
                .orElseThrow(() -> new IllegalStateException("Customer not found."));
        Wallet wallet = getWalletByCustomerId(customerId);

        if (!"ACTIVE".equalsIgnoreCase(wallet.getStatus())) {
            throw new PayoutValidationException("global", "Your eMoney wallet is not active.");
        }

        Policy policy = policyRepo.findById(form.getPolicyId())
                .filter(p -> p.getCustomer().getId().equals(customerId)
                        && "ACTIVE".equalsIgnoreCase(p.getStatus()))
                .orElseThrow(() -> new PayoutValidationException("policyId",
                        "Selected policy is invalid, inactive, or does not belong to your account."));

        BankAccount bankAccount = bankRepo.findById(form.getBankAccountId())
                .filter(b -> b.getCustomer().getId().equals(customerId))
                .orElseThrow(() -> new PayoutValidationException("bankAccountId",
                        "Selected bank account is invalid or does not belong to your account."));

        BigDecimal amount = form.getAmount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(MIN_PAYOUT_AMOUNT) < 0) {
            throw new PayoutValidationException("amount", "Minimum payout amount is RM10.00.");
        }
        if (amount.compareTo(wallet.getBalance()) > 0) {
            throw new PayoutValidationException("amount",
                    "Requested amount exceeds your available wallet balance (RM" + wallet.getBalance() + ").");
        }
        BigDecimal remainingLimit = getRemainingLimit(wallet);
        if (amount.compareTo(remainingLimit) > 0) {
            throw new PayoutValidationException("amount",
                    "Requested amount exceeds your remaining RM10,000.00 cumulative limit (RM"
                            + remainingLimit + " left).");
        }

        List<MultipartFile> validFiles = storageService.filterNonEmpty(rawFiles);
        String fileError = storageService.validateFiles(validFiles);
        if (fileError != null) {
            throw new PayoutValidationException("files", fileError);
        }

        List<String> writtenPaths = new ArrayList<>();
        try {
            List<DocumentStorageService.StoredFile> storedFiles =
                    storageService.storeFiles(validFiles, writtenPaths);

            String refId = "PAY-" + LocalDateTime.now().getYear() + "-"
                    + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);

            PayoutRequest request = new PayoutRequest();
            request.setReferenceId(refId);
            request.setCustomer(customer);
            request.setPolicy(policy);
            request.setBankAccount(bankAccount);
            request.setAmount(amount);
            request.setStatus("PENDING");
            request.setRemarks(form.getRemarks() != null && !form.getRemarks().isBlank()
                    ? form.getRemarks().trim()
                    : "Submitted — awaiting claims review");
            request.setSubmittedAt(LocalDateTime.now());
            PayoutRequest saved = payoutRepo.save(request);

            for (DocumentStorageService.StoredFile sf : storedFiles) {
                docRepo.save(new SupportingDocument(
                        saved, sf.originalFileName(), sf.contentType(), sf.storedPath()));
            }

            wallet.setCumulativePayoutRequested(wallet.getCumulativePayoutRequested().add(amount));
            walletRepo.save(wallet);

            boolean notificationFailed = false;
            try {
                notificationService.sendPayoutSubmitted(customer.getCustomerCode(), refId, amount);
            } catch (RuntimeException notifyEx) {
                notificationFailed = true;
                log.error("[RETRY REQUIRED] Notification failed for payout {}: {}", refId, notifyEx.getMessage());
            }

            return new PayoutSubmissionResult(saved, notificationFailed);
        } catch (RuntimeException ex) {
            storageService.deleteQuietly(writtenPaths);
            throw ex;
        }
    }
}