package my.utm.etiqaplus.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class BankAccountForm {

    @NotBlank(message = "Bank name is required.")
    @Size(max = 100, message = "Bank name is too long.")
    private String bankName;

    @NotBlank(message = "Account number is required.")
    @Pattern(regexp = "^[0-9]{8,20}$", message = "Account number must be 8 to 20 digits.")
    private String accountNumber;

    @NotBlank(message = "Account holder name is required.")
    @Size(max = 120, message = "Account holder name is too long.")
    private String accountHolderName;

    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }

    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }

    public String getAccountHolderName() { return accountHolderName; }
    public void setAccountHolderName(String accountHolderName) { this.accountHolderName = accountHolderName; }
}