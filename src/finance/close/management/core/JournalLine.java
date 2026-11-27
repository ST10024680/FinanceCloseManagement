package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class JournalLine implements Serializable {
  private static final long serialVersionUID = 1L;
  private String account;
  private BigDecimal debit = BigDecimal.ZERO;
  private BigDecimal credit = BigDecimal.ZERO;
  public String getAccount() { return account; }
  public void setAccount(String value) { account = value; }
  public BigDecimal getDebit() { return debit; }
  public void setDebit(BigDecimal value) { debit = value; }
  public BigDecimal getCredit() { return credit; }
  public void setCredit(BigDecimal value) { credit = value; }
}
