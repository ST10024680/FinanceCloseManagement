package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class State implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private List<Period> periods = new ArrayList<>();
  private List<Template> templates = new ArrayList<>();
  private List<WorkItem> work = new ArrayList<>();
  private List<Notice> notifications = new ArrayList<>();
  private List<Audit> audit = new ArrayList<>();
  private List<Entity> entities = new ArrayList<>();
  private Rules rules = new Rules();
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public List<Period> getPeriods() { return periods; }
  public void setPeriods(List<Period> value) { periods = value; }
  public List<Template> getTemplates() { return templates; }
  public void setTemplates(List<Template> value) { templates = value; }
  public List<WorkItem> getWork() { return work; }
  public void setWork(List<WorkItem> value) { work = value; }
  public List<Notice> getNotifications() { return notifications; }
  public void setNotifications(List<Notice> value) { notifications = value; }
  public List<Audit> getAudit() { return audit; }
  public void setAudit(List<Audit> value) { audit = value; }
  public List<Entity> getEntities() { return entities; }
  public void setEntities(List<Entity> value) { entities = value; }
  public Rules getRules() { return rules; }
  public void setRules(Rules value) { rules = value; }
  public State() { id = "finance-close-state-v1"; }
}
