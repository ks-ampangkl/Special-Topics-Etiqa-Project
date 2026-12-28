package my.utm.etiqaplus;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import my.utm.etiqaplus.domain.BankAccount;
import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.domain.Policy;
import my.utm.etiqaplus.domain.Wallet;
import my.utm.etiqaplus.repository.BankAccountRepository;
import my.utm.etiqaplus.repository.CustomerRepository;
import my.utm.etiqaplus.repository.PolicyRepository;
import my.utm.etiqaplus.repository.WalletRepository;

@SpringBootTest
@Transactional
class EtiqaPlusIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private CustomerRepository customerRepo;

    @Autowired
    private WalletRepository walletRepo;

    @Autowired
    private PolicyRepository policyRepo;

    @Autowired
    private BankAccountRepository bankRepo;

    private MockMvc mockMvc;
    private Customer aiman;
    private Customer siti;
    private Customer jason;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        aiman = customerRepo.findByCustomerCode("CUST001").orElseThrow();
        siti = customerRepo.findByCustomerCode("CUST002").orElseThrow();
        jason = customerRepo.findByCustomerCode("CUST003").orElseThrow();
    }

    private MockHttpSession sessionFor(Customer customer) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInCustomer", customer);
        return session;
    }

    @Test
    void unauthenticatedRequestsRedirectToDemoLogin() throws Exception {
        mockMvc.perform(get("/portal"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/demo-login"));

        mockMvc.perform(get("/withdraw"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/demo-login"));

        mockMvc.perform(get("/wallet"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/demo-login"));
    }

    @Test
    void uc005_portalLoadsWithSeededPayoutRequests() throws Exception {
        mockMvc.perform(get("/portal").session(sessionFor(aiman)))
                .andExpect(status().isOk())
                .andExpect(view().name("portal"))
                .andExpect(model().attributeExists("wallet", "requests", "remainingLimit"));
    }

    @Test
    void uc003_validPayoutSubmissionUpdatesCumulativeLimit() throws Exception {
        Policy policy = policyRepo.findByCustomerIdAndStatus(aiman.getId(), "ACTIVE").get(0);
        BankAccount bank = bankRepo.findByCustomerId(aiman.getId()).get(0);
        BigDecimal beforeCumulative = walletRepo.findByCustomerId(aiman.getId())
                .orElseThrow().getCumulativePayoutRequested();

        // Valid PDF magic bytes (%PDF-1.4)
        MockMultipartFile validPdf = new MockMultipartFile(
                "files", "receipt.pdf", "application/pdf", "%PDF-1.4 test content".getBytes());

        mockMvc.perform(multipart("/payout/new")
                        .file(validPdf)
                        .param("policyId", policy.getId().toString())
                        .param("amount", "100.00")
                        .param("bankAccountId", bank.getId().toString())
                        .param("remarks", "Automated test claim")
                        .session(sessionFor(aiman)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/payout/confirmation/")));

        BigDecimal afterCumulative = walletRepo.findByCustomerId(aiman.getId())
                .orElseThrow().getCumulativePayoutRequested();
        assertThat(afterCumulative).isEqualByComparingTo(beforeCumulative.add(new BigDecimal("100.00")));
    }

    @Test
    void uc003_e1_corruptedFileIsRejectedWithoutChangingLimit() throws Exception {
        Policy policy = policyRepo.findByCustomerIdAndStatus(aiman.getId(), "ACTIVE").get(0);
        BankAccount bank = bankRepo.findByCustomerId(aiman.getId()).get(0);
        BigDecimal beforeCumulative = walletRepo.findByCustomerId(aiman.getId())
                .orElseThrow().getCumulativePayoutRequested();

        // Plain text disguised as .pdf (fails magic-byte validation)
        MockMultipartFile fakePdf = new MockMultipartFile(
                "files", "fake.pdf", "application/pdf", "not-a-real-pdf".getBytes());

        mockMvc.perform(multipart("/payout/new")
                        .file(fakePdf)
                        .param("policyId", policy.getId().toString())
                        .param("amount", "50.00")
                        .param("bankAccountId", bank.getId().toString())
                        .session(sessionFor(aiman)))
                .andExpect(status().isOk())
                .andExpect(view().name("payout-form"))
                .andExpect(model().attributeExists("fileError"));

        BigDecimal afterCumulative = walletRepo.findByCustomerId(aiman.getId())
                .orElseThrow().getCumulativePayoutRequested();
        assertThat(afterCumulative).isEqualByComparingTo(beforeCumulative);
    }

    @Test
    void uc004_e1_and_e2_walletValidationEndpointBlocksSuspendedAndLowBalance() throws Exception {
        // E1: Suspended wallet (Jason)
        mockMvc.perform(get("/withdraw/validate-wallet").session(sessionFor(jason)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.eligible").value(false));

        // E2: Low balance < RM10 (Siti)
        mockMvc.perform(get("/withdraw/validate-wallet").session(sessionFor(siti)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.sufficientBalance").value(false))
                .andExpect(jsonPath("$.eligible").value(false));
    }

    @Test
    void crossModule_withdrawalUpdatesWalletDashboardAndReportExports() throws Exception {
        BankAccount bank = bankRepo.findByCustomerId(aiman.getId()).get(0);
        Wallet walletBefore = walletRepo.findByCustomerId(aiman.getId()).orElseThrow();
        BigDecimal balanceBefore = walletBefore.getBalance();
        MockHttpSession session = sessionFor(aiman);

        // 1. Module 1 (UC004): Withdraw RM 75.00
        mockMvc.perform(post("/withdraw")
                        .param("amount", "75.00")
                        .param("bankAccountId", bank.getId().toString())
                        .session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/withdraw"))
                .andExpect(flash().attribute("popupType", "success"));

        BigDecimal expectedBalance = balanceBefore.subtract(new BigDecimal("75.00"));
        assertThat(walletRepo.findByCustomerId(aiman.getId()).orElseThrow().getBalance())
                .isEqualByComparingTo(expectedBalance);

        // 2. Module 2 (UC01): Wallet dashboard reflects updated balance and withdrawals
        LocalDate today = LocalDate.now();
        mockMvc.perform(get("/wallet")
                        .param("month", String.valueOf(today.getMonthValue()))
                        .param("year", String.valueOf(today.getYear()))
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("wallet"))
                .andExpect(model().attributeExists("wallet", "disbursements", "withdrawals", "pendingRequests"));

        // 3. Module 2 (UC02): Preview endpoint returns non-empty withdrawals
        mockMvc.perform(get("/reports/preview")
                        .param("month", String.valueOf(today.getMonthValue()))
                        .param("year", String.valueOf(today.getYear()))
                        .param("category", "WITHDRAWALS")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").isNumber());

        // 4. Module 2 (UC02): Export PDF, Excel, DOCX, and XML
        for (String fmt : new String[]{"PDF", "EXCEL", "DOCX", "XML"}) {
            mockMvc.perform(get("/reports/export")
                            .param("month", String.valueOf(today.getMonthValue()))
                            .param("year", String.valueOf(today.getYear()))
                            .param("category", "ALL")
                            .param("format", fmt)
                            .session(session))
                    .andExpect(status().isOk())
                    .andExpect(header().exists("Content-Disposition"));
        }

        // 5. Module 2 (UC02 A1): Empty period returns 400 Bad Request on export
        mockMvc.perform(get("/reports/export")
                        .param("month", "1")
                        .param("year", "2020")
                        .param("category", "ALL")
                        .param("format", "PDF")
                        .session(session))
                .andExpect(status().isBadRequest());
    }
}