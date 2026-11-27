package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Accrual implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String journalId;
  private String description;
  private BigDecimal amount = BigDecimal.ZERO;
  private String reversalDate;
  private String status;
  private String reversalJournalId;
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getJournalId() { return journalId; }
  public void setJournalId(String value) { journalId = value; }
  public String getDescription() { return description; }
  public void setDescription(String value) { description = value; }
  public BigDecimal getAmount() { return amount; }
  public void setAmount(BigDecimal value) { amount = value; }
  public String getReversalDate() { return reversalDate; }
  public void setReversalDate(String value) { reversalDate = value; }
  public String getStatus() { return status; }
  public void setStatus(String value) { status = value; }
  public String getReversalJournalId() { return reversalJournalId; }
  public void setReversalJournalId(String value) { reversalJournalId = value; }
}
