package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Notice implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String periodId;
  private String recipient;
  private String message;
  private String createdAt;
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getPeriodId() { return periodId; }
  public void setPeriodId(String value) { periodId = value; }
  public String getRecipient() { return recipient; }
  public void setRecipient(String value) { recipient = value; }
  public String getMessage() { return message; }
  public void setMessage(String value) { message = value; }
  public String getCreatedAt() { return createdAt; }
  public void setCreatedAt(String value) { createdAt = value; }
}
