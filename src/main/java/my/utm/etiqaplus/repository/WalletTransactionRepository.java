package my.utm.etiqaplus.repository;

import my.utm.etiqaplus.domain.WalletTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {
    List<WalletTransaction> findByCustomerIdAndTypeOrderByCreatedAtDesc(Long customerId, String type);
    List<WalletTransaction> findByCustomerIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            Long customerId, LocalDateTime start, LocalDateTime end);
}