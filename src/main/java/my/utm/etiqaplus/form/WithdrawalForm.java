package my.utm.etiqaplus.form;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

public class WithdrawalForm {

    @NotNull(message = "Withdrawal amount is required.")
    @DecimalMin(value = "10.00", message = "Minimum withdrawal amount is RM10.00.")
    @Digits(integer = 8, fraction = 2, message = "Enter a valid amount with up to 2 decimal places.")
    private BigDecimal amount;

    @NotNull(message = "Please select a personal bank account.")
    private Long bankAccountId;

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public Long getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(Long bankAccountId) { this.bankAccountId = bankAccountId; }
}