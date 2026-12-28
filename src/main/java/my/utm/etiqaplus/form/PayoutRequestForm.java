package my.utm.etiqaplus.form;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class PayoutRequestForm {

    @NotNull(message = "Please select an active policy.")
    private Long policyId;

    @NotNull(message = "Payout amount is required.")
    @DecimalMin(value = "10.00", message = "Minimum payout request amount is RM10.00.")
    @Digits(integer = 8, fraction = 2, message = "Enter a valid amount with up to 2 decimal places.")
    private BigDecimal amount;

    @NotNull(message = "Please select a destination bank account.")
    private Long bankAccountId;

    @Size(max = 250, message = "Remarks must not exceed 250 characters.")
    private String remarks;

    public Long getPolicyId() { return policyId; }
    public void setPolicyId(Long policyId) { this.policyId = policyId; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public Long getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(Long bankAccountId) { this.bankAccountId = bankAccountId; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}