package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Audit implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String periodId;
  private String recordId;
  private String actor;
  private String action;
  private String detail;
  private String timestamp;
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getPeriodId() { return periodId; }
  public void setPeriodId(String value) { periodId = value; }
  public String getRecordId() { return recordId; }
  public void setRecordId(String value) { recordId = value; }
  public String getActor() { return actor; }
  public void setActor(String value) { actor = value; }
  public String getAction() { return action; }
  public void setAction(String value) { action = value; }
  public String getDetail() { return detail; }
  public void setDetail(String value) { detail = value; }
  public String getTimestamp() { return timestamp; }
  public void setTimestamp(String value) { timestamp = value; }
}
