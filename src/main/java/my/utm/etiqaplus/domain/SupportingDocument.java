package my.utm.etiqaplus.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "supporting_documents")
public class SupportingDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "payout_request_id", nullable = false)
    private PayoutRequest payoutRequest;

    @Column(nullable = false)
    private String fileName;

    @Column(nullable = false)
    private String contentType;

    @Column(nullable = false)
    private String filePath;

    public SupportingDocument() {}

    public SupportingDocument(PayoutRequest payoutRequest, String fileName, String contentType, String filePath) {
        this.payoutRequest = payoutRequest;
        this.fileName = fileName;
        this.contentType = contentType;
        this.filePath = filePath;
    }

    public Long getId() { return id; }
    public PayoutRequest getPayoutRequest() { return payoutRequest; }
    public void setPayoutRequest(PayoutRequest payoutRequest) { this.payoutRequest = payoutRequest; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
}
