package my.utm.etiqaplus.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "wallets")
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "customer_id", nullable = false, unique = true)
    private Customer customer;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(nullable = false)
    private String status = "ACTIVE";

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal cumulativePayoutRequested = BigDecimal.ZERO;

    public Wallet() {}

    public Wallet(Customer customer, BigDecimal balance, String status) {
        this.customer = customer;
        this.balance = balance;
        this.status = status;
    }

    public Long getId() { return id; }
    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }
    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getCumulativePayoutRequested() { return cumulativePayoutRequested; }
    public void setCumulativePayoutRequested(BigDecimal cumulativePayoutRequested) {
        this.cumulativePayoutRequested = cumulativePayoutRequested;
    }
}
