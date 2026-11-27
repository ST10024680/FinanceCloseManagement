package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class ExceptionRecord implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String taskId;
  private String reason;
  private String description;
  private BigDecimal amount = BigDecimal.ZERO;
  private String status;
  private String resolution;
  private String createdBy;
  private String resolvedBy;
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getTaskId() { return taskId; }
  public void setTaskId(String value) { taskId = value; }
  public String getReason() { return reason; }
  public void setReason(String value) { reason = value; }
  public String getDescription() { return description; }
  public void setDescription(String value) { description = value; }
  public BigDecimal getAmount() { return amount; }
  public void setAmount(BigDecimal value) { amount = value; }
  public String getStatus() { return status; }
  public void setStatus(String value) { status = value; }
  public String getResolution() { return resolution; }
  public void setResolution(String value) { resolution = value; }
  public String getCreatedBy() { return createdBy; }
  public void setCreatedBy(String value) { createdBy = value; }
  public String getResolvedBy() { return resolvedBy; }
  public void setResolvedBy(String value) { resolvedBy = value; }
}
