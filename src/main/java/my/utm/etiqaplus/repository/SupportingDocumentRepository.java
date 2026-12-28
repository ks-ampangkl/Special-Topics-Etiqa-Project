package my.utm.etiqaplus.repository;

import my.utm.etiqaplus.domain.SupportingDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SupportingDocumentRepository extends JpaRepository<SupportingDocument, Long> {
    List<SupportingDocument> findByPayoutRequestId(Long payoutRequestId);
}
