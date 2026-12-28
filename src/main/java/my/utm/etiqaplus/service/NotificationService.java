package my.utm.etiqaplus.service;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    @Value("${etiqa.notification.simulate-failure:false}")
    private boolean simulateFailure;

    public void sendPayoutSubmitted(String customerCode, String referenceId, BigDecimal amount) {
        if (simulateFailure) {
            throw new RuntimeException("Simulated notification gateway outage.");
        }
        log.info("[NOTIFICATION] Sent payout submission alert to {} | Ref: {} | Amount: RM{}",
                customerCode, referenceId, amount);
    }

    public void sendWithdrawalCompleted(String customerCode, String referenceId,
                                        BigDecimal amount, BigDecimal newBalance) {
        if (simulateFailure) {
            throw new RuntimeException("Simulated notification gateway outage.");
        }
        log.info("[NOTIFICATION] Sent withdrawal confirmation to {} | Ref: {} | Amount: RM{} | New Balance: RM{}",
                customerCode, referenceId, amount, newBalance);
    }
}