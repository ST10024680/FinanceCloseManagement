package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Rules implements Serializable {
  private static final long serialVersionUID = 1L;
  private BigDecimal managerJournalThreshold = BigDecimal.ZERO;
  private BigDecimal controllerJournalThreshold = BigDecimal.ZERO;
  private BigDecimal reconciliationThreshold = BigDecimal.ZERO;
  private int escalationDays;
  private int reminderDays;
  public BigDecimal getManagerJournalThreshold() { return managerJournalThreshold; }
  public void setManagerJournalThreshold(BigDecimal value) { managerJournalThreshold = value; }
  public BigDecimal getControllerJournalThreshold() { return controllerJournalThreshold; }
  public void setControllerJournalThreshold(BigDecimal value) { controllerJournalThreshold = value; }
  public BigDecimal getReconciliationThreshold() { return reconciliationThreshold; }
  public void setReconciliationThreshold(BigDecimal value) { reconciliationThreshold = value; }
  public int getEscalationDays() { return escalationDays; }
  public void setEscalationDays(int value) { escalationDays = value; }
  public int getReminderDays() { return reminderDays; }
  public void setReminderDays(int value) { reminderDays = value; }
}
