package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Entity implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String name;
  private String currency;
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getName() { return name; }
  public void setName(String value) { name = value; }
  public String getCurrency() { return currency; }
  public void setCurrency(String value) { currency = value; }
}
