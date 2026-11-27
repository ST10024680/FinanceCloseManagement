package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class WorkInput implements Serializable {
  private static final long serialVersionUID = 1L;
  private String decision;
  private String comment;
  private String reason;
  private String resolution;
  private BigDecimal bankBalance = BigDecimal.ZERO;
  private BigDecimal erpBalance = BigDecimal.ZERO;
  private BigDecimal openingBalance = BigDecimal.ZERO;
  private String account;
  private String postingReference;
  public String getDecision() { return decision; }
  public void setDecision(String value) { decision = value; }
  public String getComment() { return comment; }
  public void setComment(String value) { comment = value; }
  public String getReason() { return reason; }
  public void setReason(String value) { reason = value; }
  public String getResolution() { return resolution; }
  public void setResolution(String value) { resolution = value; }
  public BigDecimal getBankBalance() { return bankBalance; }
  public void setBankBalance(BigDecimal value) { bankBalance = value; }
  public BigDecimal getErpBalance() { return erpBalance; }
  public void setErpBalance(BigDecimal value) { erpBalance = value; }
  public BigDecimal getOpeningBalance() { return openingBalance; }
  public void setOpeningBalance(BigDecimal value) { openingBalance = value; }
  public String getAccount() { return account; }
  public void setAccount(String value) { account = value; }
  public String getPostingReference() { return postingReference; }
  public void setPostingReference(String value) { postingReference = value; }
}
