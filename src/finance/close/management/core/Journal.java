package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Journal implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String description;
  private String reason;
  private String currency;
  private BigDecimal amount = BigDecimal.ZERO;
  private String status;
  private String createdBy;
  private List<String> approvals = new ArrayList<>();
  private List<String> route = new ArrayList<>();
  private int stage;
  private List<JournalLine> lines = new ArrayList<>();
  private String postingReference;
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getDescription() { return description; }
  public void setDescription(String value) { description = value; }
  public String getReason() { return reason; }
  public void setReason(String value) { reason = value; }
  public String getCurrency() { return currency; }
  public void setCurrency(String value) { currency = value; }
  public BigDecimal getAmount() { return amount; }
  public void setAmount(BigDecimal value) { amount = value; }
  public String getStatus() { return status; }
  public void setStatus(String value) { status = value; }
  public String getCreatedBy() { return createdBy; }
  public void setCreatedBy(String value) { createdBy = value; }
  public List<String> getApprovals() { return approvals; }
  public void setApprovals(List<String> value) { approvals = value; }
  public List<String> getRoute() { return route; }
  public void setRoute(List<String> value) { route = value; }
  public int getStage() { return stage; }
  public void setStage(int value) { stage = value; }
  public List<JournalLine> getLines() { return lines; }
  public void setLines(List<JournalLine> value) { lines = value; }
  public String getPostingReference() { return postingReference; }
  public void setPostingReference(String value) { postingReference = value; }
}
