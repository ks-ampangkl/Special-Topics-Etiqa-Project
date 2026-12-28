package my.utm.etiqaplus.repository;

import my.utm.etiqaplus.domain.PayoutRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PayoutRequestRepository extends JpaRepository<PayoutRequest, Long> {
    List<PayoutRequest> findByCustomerIdOrderBySubmittedAtDesc(Long customerId);
    List<PayoutRequest> findByCustomerIdAndStatusOrderBySubmittedAtDesc(Long customerId, String status);
}
