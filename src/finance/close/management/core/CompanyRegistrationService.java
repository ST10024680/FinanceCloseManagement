package finance.close.management.core;

import java.sql.*;
import java.util.*;
import ch.ivyteam.ivy.environment.Ivy;
import ch.ivyteam.ivy.security.IRole;
import ch.ivyteam.ivy.security.IUser;

/** Standalone company creation. This does not enable tenant-safe financial data endpoints. */
public final class CompanyRegistrationService {
  private CompanyRegistrationService() {}
  public static void requireOnboardingAdmin() {
    if (Ivy.session().getSessionUser() == null) throw new SecurityException("Login required");
    IRole role = Ivy.security().roles().find("CompanyOnboardingAdmin");
    if (role == null || !Ivy.session().hasRole(role, true))
      throw new SecurityException("CompanyOnboardingAdmin role required");
  }
  private static String required(String value, String field, int limit) {
    if (value == null || value.trim().isEmpty()) throw new IllegalArgumentException(field + " is required");
    String trimmed = value.trim();
    if (trimmed.length() > limit) throw new IllegalArgumentException(field + " is too long");
    return trimmed;
  }
  private static String optional(String value, String field, int limit) {
    if (value == null || value.trim().isEmpty()) return null;
    if (value.trim().length() > limit) throw new IllegalArgumentException(field + " is too long");
    return value.trim();
  }
  private static String verifyUser(String username, String roleName) {
    if (username == null || username.isBlank()) return null;
    String name=required(username,"Ivy username",100);
    IUser user=Ivy.security().users().find(name);
    if (user == null || !user.isEnabled()) throw new IllegalArgumentException("Unknown or disabled Ivy user: " + name);
    if (roleName != null) {
      IRole role=Ivy.security().roles().find(roleName);
      if (role == null || !role.isMember(user.getUserToken(),false))
        throw new IllegalArgumentException(name + " must belong to " + roleName);
    }
    return name;
  }
  /** Creates entity, profile, management and initial membership atomically. */
  public static String register(String companyName,String registration,String tradingName,String email,
      String currency,int startMonth,String administrator,String financeManager,String controller,String cfo) {
    requireOnboardingAdmin();
    String name=required(companyName,"Company name",200);
    String reg=optional(registration,"Registration number",80);
    String trading=optional(tradingName,"Trading name",200);
    String contact=optional(email,"Contact email",254);
    String ccy=required(currency,"Currency",3).toUpperCase(Locale.ROOT);
    if (!ccy.matches("[A-Z]{3}")) throw new IllegalArgumentException("Currency must be a three-letter code");
    if (startMonth < 1 || startMonth > 12) throw new IllegalArgumentException("Invalid financial-year start month");
    String admin=verifyUser(required(administrator,"Initial company administrator",100),null);
    String fm=verifyUser(financeManager,"FinanceManager");
    String ctrl=verifyUser(controller,"FinancialController");
    String chief=verifyUser(cfo,"CFO");
    String creator=Ivy.session().getSessionUser().getName();
    String id=UUID.randomUUID().toString();
    requireOnboardingAdmin(); // Check immediately before opening transaction.
    try(Connection c=CloseService.openDocumentConnection()) {
      c.setAutoCommit(false);
      try {
        try(PreparedStatement p=c.prepareStatement("INSERT INTO entity(id,name,currency) VALUES(?,?,?)")) {
          p.setString(1,id);p.setString(2,name);p.setString(3,ccy);p.executeUpdate();
        }
        try(PreparedStatement p=c.prepareStatement("INSERT INTO company_profile(company_id,registration_number,trading_name,contact_email,financial_year_start_month,created_by) VALUES(?,?,?,?,?,?)")) {
          p.setString(1,id);p.setString(2,reg);p.setString(3,trading);p.setString(4,contact);p.setInt(5,startMonth);p.setString(6,creator);p.executeUpdate();
        }
        try(PreparedStatement p=c.prepareStatement("INSERT INTO company_management(company_id,finance_manager_username,controller_username,cfo_username,updated_by) VALUES(?,?,?,?,?)")) {
          p.setString(1,id);p.setString(2,fm);p.setString(3,ctrl);p.setString(4,chief);p.setString(5,creator);p.executeUpdate();
        }
        try(PreparedStatement p=c.prepareStatement("INSERT INTO company_user(company_id,ivy_username,access_role,granted_by) VALUES(?,?,'COMPANY_ADMIN',?)")) {
          p.setString(1,id);p.setString(2,admin);p.setString(3,creator);p.executeUpdate();
        }
        c.commit();return id;
      } catch(Exception e) {
        try { c.rollback(); } catch(SQLException rollback) { e.addSuppressed(rollback); }
        throw e;
      } finally { c.setAutoCommit(true); }
    } catch(SQLException e) { throw new IllegalStateException("Company registration failed; no partial registration should be saved",e); }
  }
}
