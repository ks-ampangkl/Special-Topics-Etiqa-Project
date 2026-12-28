package my.utm.etiqaplus.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import my.utm.etiqaplus.domain.BankAccount;
import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.domain.Wallet;
import my.utm.etiqaplus.domain.WalletTransaction;
import my.utm.etiqaplus.form.WithdrawalForm;
import my.utm.etiqaplus.repository.BankAccountRepository;
import my.utm.etiqaplus.repository.CustomerRepository;
import my.utm.etiqaplus.repository.WalletRepository;
import my.utm.etiqaplus.repository.WalletTransactionRepository;

@Service
public class WalletService {

    private static final Logger log = LoggerFactory.getLogger(WalletService.class);
    public static final BigDecimal MIN_WITHDRAWAL_AMOUNT = new BigDecimal("10.00");

    public record WalletValidationStatus(
            boolean active,
            boolean sufficientBalance,
            boolean eligible,
            String walletStatus,
            BigDecimal balance,
            String message
    ) {}

    public record WithdrawalResult(
            WalletTransaction transaction,
            BigDecimal updatedBalance,
            boolean notificationFailed
    ) {}

    public static class WithdrawalValidationException extends RuntimeException {
        private final String field;
        private final String errorCode;

        public WithdrawalValidationException(String field, String errorCode, String message) {
            super(message);
            this.field = field;
            this.errorCode = errorCode;
        }

        public String getField() { return field; }
        public String getErrorCode() { return errorCode; }
    }

    private final CustomerRepository customerRepo;
    private final WalletRepository walletRepo;
    private final BankAccountRepository bankRepo;
    private final WalletTransactionRepository txRepo;
    private final NotificationService notificationService;

    public WalletService(CustomerRepository customerRepo,
                         WalletRepository walletRepo,
                         BankAccountRepository bankRepo,
                         WalletTransactionRepository txRepo,
                         NotificationService notificationService) {
        this.customerRepo = customerRepo;
        this.walletRepo = walletRepo;
        this.bankRepo = bankRepo;
        this.txRepo = txRepo;
        this.notificationService = notificationService;
    }

    public Wallet getWalletByCustomerId(Long customerId) {
        return walletRepo.findByCustomerId(customerId)
                .orElseThrow(() -> new IllegalStateException("No eMoney wallet found for this customer."));
    }

    public List<BankAccount> getBankAccounts(Long customerId) {
        return bankRepo.findByCustomerId(customerId);
    }

    public List<WalletTransaction> getRecentWithdrawals(Long customerId) {
        return txRepo.findByCustomerIdAndTypeOrderByCreatedAtDesc(customerId, "WITHDRAWAL");
    }

    public WalletValidationStatus validateWalletForWithdrawal(Long customerId) {
        Wallet wallet = getWalletByCustomerId(customerId);
        boolean isActive = "ACTIVE".equalsIgnoreCase(wallet.getStatus());
        if (!isActive) {
            return new WalletValidationStatus(
                    false,
                    wallet.getBalance().compareTo(MIN_WITHDRAWAL_AMOUNT) >= 0,
                    false,
                    wallet.getStatus(),
                    wallet.getBalance(),
                    "Your eMoney wallet is currently " + wallet.getStatus()
                            + ". Withdrawals are blocked until your wallet is reactivated."
            );
        }

        boolean hasMinimum = wallet.getBalance().compareTo(MIN_WITHDRAWAL_AMOUNT) >= 0;
        if (!hasMinimum) {
            return new WalletValidationStatus(
                    true,
                    false,
                    false,
                    wallet.getStatus(),
                    wallet.getBalance(),
                    "Insufficient wallet balance (RM " + wallet.getBalance()
                            + "). A minimum balance of RM10.00 is required to withdraw funds."
            );
        }

        return new WalletValidationStatus(
                true,
                true,
                true,
                wallet.getStatus(),
                wallet.getBalance(),
                "Wallet is active and eligible for withdrawal."
        );
    }

    @Transactional
    public WithdrawalResult withdrawFunds(Long customerId, WithdrawalForm form) {
        Customer customer = customerRepo.findById(customerId)
                .orElseThrow(() -> new IllegalStateException("Customer not found."));
        Wallet wallet = getWalletByCustomerId(customerId);

        // E1: Inactive or suspended wallet
        if (!"ACTIVE".equalsIgnoreCase(wallet.getStatus())) {
            throw new WithdrawalValidationException(
                    "global", "WALLET_INACTIVE",
                    "Your eMoney wallet is currently " + wallet.getStatus()
                            + ". Withdrawals are blocked until your wallet is active."
            );
        }

        // E2: Insufficient wallet balance (< RM10)
        if (wallet.getBalance().compareTo(MIN_WITHDRAWAL_AMOUNT) < 0) {
            throw new WithdrawalValidationException(
                    "global", "INSUFFICIENT_MIN_BALANCE",
                    "Your eMoney wallet balance is below the RM10.00 minimum withdrawal requirement."
            );
        }

        BankAccount bankAccount = bankRepo.findById(form.getBankAccountId())
                .filter(b -> b.getCustomer().getId().equals(customerId))
                .orElseThrow(() -> new WithdrawalValidationException(
                        "bankAccountId", "INVALID_BANK",
                        "Selected bank account is invalid or does not belong to your account."
                ));

        BigDecimal amount = form.getAmount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(MIN_WITHDRAWAL_AMOUNT) < 0) {
            throw new WithdrawalValidationException(
                    "amount", "BELOW_MIN",
                    "Minimum withdrawal amount is RM10.00."
            );
        }
        if (amount.compareTo(wallet.getBalance()) > 0) {
            throw new WithdrawalValidationException(
                    "amount", "EXCEEDS_BALANCE",
                    "Withdrawal amount exceeds your available wallet balance (RM " + wallet.getBalance() + ")."
            );
        }

        // Deduct balance and save wallet
        BigDecimal newBalance = wallet.getBalance().subtract(amount).setScale(2, RoundingMode.HALF_UP);
        wallet.setBalance(newBalance);
        walletRepo.save(wallet);

        // Log withdrawal transaction in unified ledger
        String refId = "WD-" + LocalDateTime.now().getYear() + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String description = "Withdrawal to " + bankAccount.getBankName()
                + " (" + bankAccount.getAccountNumber() + ")";

        WalletTransaction tx = new WalletTransaction(refId, customer, "WITHDRAWAL", amount, description);
        tx.setCreatedAt(LocalDateTime.now());
        WalletTransaction savedTx = txRepo.save(tx);

        // E4: Non-blocking notification failure handling
        boolean notificationFailed = false;
        try {
            notificationService.sendWithdrawalCompleted(customer.getCustomerCode(), refId, amount, newBalance);
        } catch (RuntimeException notifyEx) {
            notificationFailed = true;
            log.error("[RETRY REQUIRED] Withdrawal notification failed for {}: {}", refId, notifyEx.getMessage());
        }

        return new WithdrawalResult(savedTx, newBalance, notificationFailed);
    }
}