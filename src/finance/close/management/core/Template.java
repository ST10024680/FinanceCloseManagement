package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Template implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String name;
  private String department;
  private String description;
  private String completionCriteria;
  private String ownerRole;
  private String ownerUsername;
  private String reviewerRole;
  private int dueOffset;
  private boolean mandatory;
  private boolean reconciliation;
  private boolean active;
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getName() { return name; }
  public void setName(String value) { name = value; }
  public String getDescription() { return description; }
  public void setDescription(String value) { description = value; }
  public String getCompletionCriteria() { return completionCriteria; }
  public void setCompletionCriteria(String value) { completionCriteria = value; }
  public String getDepartment() { return department; }
  public void setDepartment(String value) { department = value; }
  public String getOwnerRole() { return ownerRole; }
  public void setOwnerRole(String value) { ownerRole = value; }
  public String getOwnerUsername() { return ownerUsername; }
  public void setOwnerUsername(String value) { ownerUsername = value; }
  public String getReviewerRole() { return reviewerRole; }
  public void setReviewerRole(String value) { reviewerRole = value; }
  public int getDueOffset() { return dueOffset; }
  public void setDueOffset(int value) { dueOffset = value; }
  public boolean isMandatory() { return mandatory; }
  public void setMandatory(boolean value) { mandatory = value; }
  public boolean isReconciliation() { return reconciliation; }
  public void setReconciliation(boolean value) { reconciliation = value; }
  public boolean isActive() { return active; }
  public void setActive(boolean value) { active = value; }
}
