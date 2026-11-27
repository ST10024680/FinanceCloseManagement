package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class JournalInput implements Serializable {
  private static final long serialVersionUID = 1L;
  private String description;
  private String reason;
  private String debitAccount;
  private String creditAccount;
  private BigDecimal amount = BigDecimal.ZERO;
  private boolean accrual;
  private String reversalDate;
  public String getDescription() { return description; }
  public void setDescription(String value) { description = value; }
  public String getReason() { return reason; }
  public void setReason(String value) { reason = value; }
  public String getDebitAccount() { return debitAccount; }
  public void setDebitAccount(String value) { debitAccount = value; }
  public String getCreditAccount() { return creditAccount; }
  public void setCreditAccount(String value) { creditAccount = value; }
  public BigDecimal getAmount() { return amount; }
  public void setAmount(BigDecimal value) { amount = value; }
  public boolean isAccrual() { return accrual; }
  public void setAccrual(boolean value) { accrual = value; }
  public String getReversalDate() { return reversalDate; }
  public void setReversalDate(String value) { reversalDate = value; }
}
