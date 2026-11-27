package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Period implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String entityId;
  private String company;
  private String currency;
  private int year;
  private int month;
  private String startDate;
  private String endDate;
  private String targetDate;
  private String closingDate;
  private String manager;
  private String controller;
  private String cfo;
  private String status;
  private String createdBy;
  private String createdAt;
  private List<CloseTask> tasks = new ArrayList<>();
  private List<ExceptionRecord> exceptions = new ArrayList<>();
  private List<Journal> journals = new ArrayList<>();
  private List<Accrual> accruals = new ArrayList<>();
  private List<Attachment> attachments = new ArrayList<>();
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getEntityId() { return entityId; }
  public void setEntityId(String value) { entityId = value; }
  public String getCompany() { return company; }
  public void setCompany(String value) { company = value; }
  public String getCurrency() { return currency; }
  public void setCurrency(String value) { currency = value; }
  public int getYear() { return year; }
  public void setYear(int value) { year = value; }
  public int getMonth() { return month; }
  public void setMonth(int value) { month = value; }
  public String getStartDate() { return startDate; }
  public void setStartDate(String value) { startDate = value; }
  public String getEndDate() { return endDate; }
  public void setEndDate(String value) { endDate = value; }
  public String getClosingDate() { return closingDate == null || closingDate.isBlank() ? targetDate : closingDate; }
  public void setClosingDate(String value) { closingDate = value; }
  public String getTargetDate() { return targetDate; }
  public void setTargetDate(String value) { targetDate = value; }
  public String getManager() { return manager; }
  public void setManager(String value) { manager = value; }
  public String getController() { return controller; }
  public void setController(String value) { controller = value; }
  public String getCfo() { return cfo; }
  public void setCfo(String value) { cfo = value; }
  public String getStatus() { return status; }
  public void setStatus(String value) { status = value; }
  public String getCreatedBy() { return createdBy; }
  public void setCreatedBy(String value) { createdBy = value; }
  public String getCreatedAt() { return createdAt; }
  public void setCreatedAt(String value) { createdAt = value; }
  public List<CloseTask> getTasks() { return tasks; }
  public void setTasks(List<CloseTask> value) { tasks = value; }
  public List<ExceptionRecord> getExceptions() { return exceptions; }
  public void setExceptions(List<ExceptionRecord> value) { exceptions = value; }
  public List<Journal> getJournals() { return journals; }
  public void setJournals(List<Journal> value) { journals = value; }
  public List<Accrual> getAccruals() { return accruals; }
  public void setAccruals(List<Accrual> value) { accruals = value; }
  public List<Attachment> getAttachments() { return attachments; }
  public void setAttachments(List<Attachment> value) { attachments = value; }
  public String getLabel() { return java.time.Month.of(month).name() + " " + year + " — " + company; }
  public int getApprovedCount() { return (int) tasks.stream().filter(t -> "APPROVED".equals(t.getStatus())).count(); }
  public int getCompletion() { return tasks.isEmpty() ? 0 : getApprovedCount() * 100 / tasks.size(); }
  public long getOpenExceptionCount() { return exceptions.stream().filter(e -> !"RESOLVED".equals(e.getStatus())).count(); }
  public long getReviewCount() { return tasks.stream().filter(t -> "SUBMITTED".equals(t.getStatus())).count(); }
  public BigDecimal getPendingJournalAmount() { return journals.stream().filter(j -> "PENDING".equals(j.getStatus())).map(Journal::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add); }
}
