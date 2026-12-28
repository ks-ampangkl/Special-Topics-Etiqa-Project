package my.utm.etiqaplus.config;

import my.utm.etiqaplus.domain.*;
import my.utm.etiqaplus.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Component
public class DataSeeder implements CommandLineRunner {

    private final CustomerRepository customerRepo;
    private final WalletRepository walletRepo;
    private final PolicyRepository policyRepo;
    private final BankAccountRepository bankRepo;
    private final PayoutRequestRepository payoutRepo;
    private final WalletTransactionRepository txRepo;

    public DataSeeder(CustomerRepository customerRepo,
                      WalletRepository walletRepo,
                      PolicyRepository policyRepo,
                      BankAccountRepository bankRepo,
                      PayoutRequestRepository payoutRepo,
                      WalletTransactionRepository txRepo) {
        this.customerRepo = customerRepo;
        this.walletRepo = walletRepo;
        this.policyRepo = policyRepo;
        this.bankRepo = bankRepo;
        this.payoutRepo = payoutRepo;
        this.txRepo = txRepo;
    }

    @Override
    public void run(String... args) {
        if (walletRepo.count() > 0) return;

        // Fetch existing Phase 1 customers or create them if DB was wiped
        Customer aiman = customerRepo.findByCustomerCode("CUST001")
                .orElseGet(() -> customerRepo.save(new Customer("CUST001", "Aiman Hakim (Active)", "aiman@example.com")));
        Customer siti = customerRepo.findByCustomerCode("CUST002")
                .orElseGet(() -> customerRepo.save(new Customer("CUST002", "Siti Nurhaliza (Low Balance)", "siti@example.com")));
        Customer jason = customerRepo.findByCustomerCode("CUST003")
                .orElseGet(() -> customerRepo.save(new Customer("CUST003", "Jason Tan (Suspended Wallet)", "jason@example.com")));

        // 1. Aiman (Active, RM 2,500.00 balance, RM 1,550.00 cumulative payout used)
        Wallet aimanWallet = new Wallet(aiman, new BigDecimal("2500.00"), "ACTIVE");
        aimanWallet.setCumulativePayoutRequested(new BigDecimal("1550.00"));
        walletRepo.save(aimanWallet);

        Policy polMedical = policyRepo.save(new Policy(aiman, "POL-2026-001", "Etiqa Medical Shield", "ACTIVE"));
        Policy polMotor = policyRepo.save(new Policy(aiman, "POL-2026-002", "Etiqa Motor Takaful", "ACTIVE"));
        BankAccount aimanBank = bankRepo.save(new BankAccount(aiman, "Maybank", "114012345678", "Aiman Hakim"));

        // Sample Payout Requests for UC005 Dashboard & UC01 Pending List
        PayoutRequest pr1 = new PayoutRequest();
        pr1.setReferenceId("PAY-2026-001");
        pr1.setCustomer(aiman);
        pr1.setPolicy(polMedical);
        pr1.setBankAccount(aimanBank);
        pr1.setAmount(new BigDecimal("1200.00"));
        pr1.setStatus("TRANSFER_COMPLETED");
        pr1.setRemarks("Approved and credited to eMoney wallet");
        pr1.setSubmittedAt(LocalDateTime.now().minusDays(5));
        payoutRepo.save(pr1);

        PayoutRequest pr2 = new PayoutRequest();
        pr2.setReferenceId("PAY-2026-002");
        pr2.setCustomer(aiman);
        pr2.setPolicy(polMotor);
        pr2.setBankAccount(aimanBank);
        pr2.setAmount(new BigDecimal("350.00"));
        pr2.setStatus("PENDING");
        pr2.setRemarks("Under claims team review");
        pr2.setSubmittedAt(LocalDateTime.now().minusDays(1));
        payoutRepo.save(pr2);

        PayoutRequest pr3 = new PayoutRequest();
        pr3.setReferenceId("PAY-2026-003");
        pr3.setCustomer(aiman);
        pr3.setPolicy(polMedical);
        pr3.setBankAccount(aimanBank);
        pr3.setAmount(new BigDecimal("500.00"));
        pr3.setStatus("REJECTED");
        pr3.setRemarks("Incomplete hospital discharge receipt");
        pr3.setSubmittedAt(LocalDateTime.now().minusDays(10));
        payoutRepo.save(pr3);

        // Sample Wallet Transactions for UC01 & UC02
        WalletTransaction tx1 = new WalletTransaction("TX-INIT-001", aiman, "DISBURSEMENT",
                new BigDecimal("1200.00"), "Approved Claim Disbursement (POL-2026-001)");
        tx1.setCreatedAt(LocalDateTime.now().minusDays(4));
        txRepo.save(tx1);

        WalletTransaction tx2 = new WalletTransaction("TX-INIT-002", aiman, "WITHDRAWAL",
                new BigDecimal("250.00"), "Withdrawal to Maybank (114012345678)");
        tx2.setCreatedAt(LocalDateTime.now().minusDays(2));
        txRepo.save(tx2);

        // 2. Siti (Active, RM 5.00 balance — tests UC004 E2 insufficient balance)
        walletRepo.save(new Wallet(siti, new BigDecimal("5.00"), "ACTIVE"));
        policyRepo.save(new Policy(siti, "POL-2026-003", "Etiqa Life Care", "ACTIVE"));
        bankRepo.save(new BankAccount(siti, "CIMB Bank", "700198765432", "Siti Nurhaliza"));

        // 3. Jason (Suspended wallet — tests UC004 E1 inactive/suspended wallet)
        walletRepo.save(new Wallet(jason, new BigDecimal("800.00"), "SUSPENDED"));
        bankRepo.save(new BankAccount(jason, "Public Bank", "450011223344", "Jason Tan"));
    }
}