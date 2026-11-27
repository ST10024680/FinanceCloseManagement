package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class PeriodInput implements Serializable {
  private static final long serialVersionUID = 1L;
  private String entityId;
  private int year;
  private int month;
  private String targetDate;
  private String closingDate;
  private String manager;
  private String controller;
  private String cfo;
  private String previousPeriodId;
  public String getEntityId() { return entityId; }
  public void setEntityId(String value) { entityId = value; }
  public int getYear() { return year; }
  public void setYear(int value) { year = value; }
  public int getMonth() { return month; }
  public void setMonth(int value) { month = value; }
  public String getClosingDate() { return closingDate; }
  public void setClosingDate(String value) { closingDate = value; }
  public String getTargetDate() { return targetDate; }
  public void setTargetDate(String value) { targetDate = value; }
  public String getManager() { return manager; }
  public void setManager(String value) { manager = value; }
  public String getController() { return controller; }
  public void setController(String value) { controller = value; }
  public String getCfo() { return cfo; }
  public void setCfo(String value) { cfo = value; }
  public String getPreviousPeriodId() { return previousPeriodId; }
  public void setPreviousPeriodId(String value) { previousPeriodId = value; }
}
