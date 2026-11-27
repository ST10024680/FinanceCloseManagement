package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class CloseTask implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String templateId;
  private String name;
  private String department;
  private String ownerRole;
  private String ownerUsername;
  private String reviewerRole;
  private boolean mandatory;
  private boolean reconciliation;
  private int dueOffset;
  private String dueDate;
  private String status;
  private String comment;
  private String submittedBy;
  private String reviewedBy;
  private BigDecimal openingBalance = BigDecimal.ZERO;
  private BigDecimal bankBalance = BigDecimal.ZERO;
  private BigDecimal erpBalance = BigDecimal.ZERO;
  private BigDecimal difference = BigDecimal.ZERO;
  private String account;
  private String lastNoticeDate;
  private boolean escalated;
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getTemplateId() { return templateId; }
  public void setTemplateId(String value) { templateId = value; }
  public String getName() { return name; }
  public void setName(String value) { name = value; }
  public String getDepartment() { return department; }
  public void setDepartment(String value) { department = value; }
  public String getOwnerRole() { return ownerRole; }
  public void setOwnerRole(String value) { ownerRole = value; }
  public String getOwnerUsername() { return ownerUsername; }
  public void setOwnerUsername(String value) { ownerUsername = value; }
  public String getReviewerRole() { return reviewerRole; }
  public void setReviewerRole(String value) { reviewerRole = value; }
  public boolean isMandatory() { return mandatory; }
  public void setMandatory(boolean value) { mandatory = value; }
  public boolean isReconciliation() { return reconciliation; }
  public void setReconciliation(boolean value) { reconciliation = value; }
  public int getDueOffset() { return dueOffset; }
  public void setDueOffset(int value) { dueOffset = value; }
  public String getDueDate() { return dueDate; }
  public void setDueDate(String value) { dueDate = value; }
  public String getStatus() { return status; }
  public void setStatus(String value) { status = value; }
  public String getComment() { return comment; }
  public void setComment(String value) { comment = value; }
  public String getSubmittedBy() { return submittedBy; }
  public void setSubmittedBy(String value) { submittedBy = value; }
  public String getReviewedBy() { return reviewedBy; }
  public void setReviewedBy(String value) { reviewedBy = value; }
  public BigDecimal getOpeningBalance() { return openingBalance; }
  public void setOpeningBalance(BigDecimal value) { openingBalance = value; }
  public BigDecimal getBankBalance() { return bankBalance; }
  public void setBankBalance(BigDecimal value) { bankBalance = value; }
  public BigDecimal getErpBalance() { return erpBalance; }
  public void setErpBalance(BigDecimal value) { erpBalance = value; }
  public BigDecimal getDifference() { return difference; }
  public void setDifference(BigDecimal value) { difference = value; }
  public String getAccount() { return account; }
  public void setAccount(String value) { account = value; }
  public String getLastNoticeDate() { return lastNoticeDate; }
  public void setLastNoticeDate(String value) { lastNoticeDate = value; }
  public boolean isEscalated() { return escalated; }
  public void setEscalated(boolean value) { escalated = value; }
  public boolean isOverdue() { return !"APPROVED".equals(status) && dueDate != null && java.time.LocalDate.parse(dueDate).isBefore(java.time.LocalDate.now(java.time.ZoneId.of("Africa/Johannesburg"))); }
}
