package finance.close.management.core;

import java.sql.*;
import java.time.Year;
import ch.ivyteam.ivy.environment.Ivy;

/** Fiscal-year configuration; existing period calendar years remain unchanged. */
public final class FinancialYearSettings {
  private FinancialYearSettings() {}
  private static void ensure(Connection c) throws SQLException {
    try (Statement s=c.createStatement()) {
      s.executeUpdate("CREATE TABLE IF NOT EXISTS finance_close_settings (setting_key VARCHAR(80) PRIMARY KEY, setting_value VARCHAR(100) NOT NULL)");
    }
  }
  public static int startMonth() {
    try(Connection c=CloseService.openDocumentConnection()) {
      ensure(c);
      try(PreparedStatement p=c.prepareStatement("SELECT setting_value FROM finance_close_settings WHERE setting_key='fiscal_start_month'"); ResultSet r=p.executeQuery()) {
        if(!r.next())return 1;
        int month=Integer.parseInt(r.getString(1));
        if(month<1||month>12)throw new IllegalStateException("Invalid financial year starting month in database");
        return month;
      }
    } catch(SQLException e) {throw new IllegalStateException("Unable to read financial-year configuration",e);}
  }
  public static void saveStartMonth(int month) {
    CloseService.actor().require("SystemAdministrator");
    if(month<1||month>12)throw new IllegalArgumentException("Select a valid starting month.");
    try(Connection c=CloseService.openDocumentConnection()) {
      ensure(c);
      try(PreparedStatement p=c.prepareStatement("INSERT INTO finance_close_settings (setting_key,setting_value) VALUES ('fiscal_start_month',?) ON DUPLICATE KEY UPDATE setting_value=VALUES(setting_value)")) {
        p.setString(1,Integer.toString(month));p.executeUpdate();
      }
    } catch(SQLException e) {throw new IllegalStateException("Unable to save financial-year configuration",e);}
  }
  /** Convert selected FY starting year and calendar month to calendar year. */
  public static int calendarYear(int fiscalStartYear,int calendarMonth) {
    int start=startMonth();
    if(calendarMonth<1||calendarMonth>12)throw new IllegalArgumentException("Invalid financial month");
    return fiscalStartYear+(start==1?0:(calendarMonth<start?1:0));
  }
  public static int fiscalStartYear(int calendarYear,int calendarMonth) {
    int start=startMonth();
    return calendarYear-(start!=1&&calendarMonth<start?1:0);
  }
  public static String label(int startYear) {
    return startMonth()==1?"FY "+startYear:"FY "+startYear+"–"+(startYear+1);
  }
}
