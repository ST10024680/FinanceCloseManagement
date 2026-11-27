package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class WorkItem implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String periodId;
  private String recordId;
  private String kind;
  private String title;
  private String role;
  private String ownerUsername;
  private String dueDate;
  private String status;
  private long nativeTaskId;
  private String dispatchedAt;
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getPeriodId() { return periodId; }
  public void setPeriodId(String value) { periodId = value; }
  public String getRecordId() { return recordId; }
  public void setRecordId(String value) { recordId = value; }
  public String getKind() { return kind; }
  public void setKind(String value) { kind = value; }
  public String getTitle() { return title; }
  public void setTitle(String value) { title = value; }
  public String getRole() { return role; }
  public void setRole(String value) { role = value; }
  public String getOwnerUsername() { return ownerUsername; }
  public void setOwnerUsername(String value) { ownerUsername = value; }
  public String getDueDate() { return dueDate; }
  public void setDueDate(String value) { dueDate = value; }
  public String getStatus() { return status; }
  public void setStatus(String value) { status = value; }
  public long getNativeTaskId() { return nativeTaskId; }
  public void setNativeTaskId(long value) { nativeTaskId = value; }
  public String getDispatchedAt() { return dispatchedAt; }
  public void setDispatchedAt(String value) { dispatchedAt = value; }
}
