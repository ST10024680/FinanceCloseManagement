package finance.close.management.core;

import java.sql.*;
import java.util.*;
import ch.ivyteam.ivy.environment.Ivy;

/** Stage 2: company registry and deny-by-default membership service.
 * IMPORTANT: Existing CloseService.snapshot() and financial-document endpoints are
 * NOT yet company-scoped. Do not enable multi-company production access.
 */
public final class CompanyAccessService {
  private CompanyAccessService() {}
  private static Connection connection() throws SQLException {
    return CloseService.openDocumentConnection();
  }
  private static String currentUsername() {
    var user = Ivy.session().getSessionUser();
    if (user == null || user.getName() == null || user.getName().isBlank())
      throw new SecurityException("Authentication required");
    return user.getName();
  }
  private static boolean membership(Connection c, String companyId, String username, String role) throws SQLException {
    String sql="SELECT 1 FROM company_user WHERE company_id=? AND ivy_username=? AND is_active=1"+
      (role==null?"":" AND access_role='COMPANY_ADMIN'");
    try(PreparedStatement p=c.prepareStatement(sql)) {
      p.setString(1,companyId);p.setString(2,username);
      try(ResultSet r=p.executeQuery()){return r.next();}
    }
  }
  public static void requireCompanyAccess(String companyId) {
    if(companyId==null || companyId.isBlank())throw new SecurityException("Company required");
    try(Connection c=connection()) {
      if(!membership(c,companyId,currentUsername(),null))throw new SecurityException("Not authorised for company");
    }catch(SQLException e){throw new IllegalStateException("Cannot verify company access; access denied",e);}
  }
  public static void requireCompanyAdmin(String companyId) {
    if(companyId==null || companyId.isBlank())throw new SecurityException("Company required");
    try(Connection c=connection()) {
      if(!membership(c,companyId,currentUsername(),"COMPANY_ADMIN"))throw new SecurityException("Company administrator access required");
    }catch(SQLException e){throw new IllegalStateException("Cannot verify company administrator; access denied",e);}
  }
  public static List<CompanyOption> authorisedCompanies() {
    String sql="SELECT e.id,e.name,e.currency FROM entity e JOIN company_profile p ON p.company_id=e.id "+
      "JOIN company_user u ON u.company_id=e.id WHERE u.ivy_username=? AND u.is_active=1 AND p.status='ACTIVE' ORDER BY e.name";
    List<CompanyOption> result=new ArrayList<>();
    try(Connection c=connection();PreparedStatement p=c.prepareStatement(sql)) {
      p.setString(1,currentUsername());
      try(ResultSet r=p.executeQuery()) {while(r.next())result.add(new CompanyOption(r.getString(1),r.getString(2),r.getString(3)));}
      return result;
    }catch(SQLException e){throw new IllegalStateException("Cannot load authorised companies",e);}
  }
  /** Onboard under an existing entity; no automatic access grants. */
  public static void registerProfile(String companyId,String registration,String tradingName,String email,int startMonth) {
    if(startMonth<1||startMonth>12)throw new IllegalArgumentException("Financial year start month must be 1–12");
    requireCompanyAdmin(companyId);
    String sql="INSERT INTO company_profile(company_id,registration_number,trading_name,contact_email,financial_year_start_month,created_by) "+
      "VALUES(?,?,?,?,?,?) ON DUPLICATE KEY UPDATE registration_number=VALUES(registration_number), "+
      "trading_name=VALUES(trading_name),contact_email=VALUES(contact_email),financial_year_start_month=VALUES(financial_year_start_month)";
    try(Connection c=connection();PreparedStatement p=c.prepareStatement(sql)) {
      p.setString(1,companyId);p.setString(2,registration);p.setString(3,tradingName);p.setString(4,email);
      p.setInt(5,startMonth);p.setString(6,currentUsername());p.executeUpdate();
    }catch(SQLException e){throw new IllegalStateException("Company profile update failed",e);}
  }
  /** Admin grants are explicit. Usernames must be verified in Axon Ivy before calling. */
  public static void grantMember(String companyId,String ivyUsername,String accessRole) {
    requireCompanyAdmin(companyId);
    if(ivyUsername==null||ivyUsername.isBlank())throw new IllegalArgumentException("Username required");
    if(!Set.of("COMPANY_ADMIN","FINANCE_USER","READ_ONLY").contains(accessRole))throw new IllegalArgumentException("Invalid access role");
    String sql="INSERT INTO company_user(company_id,ivy_username,access_role,granted_by) VALUES(?,?,?,?) "+
      "ON DUPLICATE KEY UPDATE access_role=VALUES(access_role),is_active=1,granted_by=VALUES(granted_by)";
    try(Connection c=connection();PreparedStatement p=c.prepareStatement(sql)) {
      p.setString(1,companyId);p.setString(2,ivyUsername);p.setString(3,accessRole);p.setString(4,currentUsername());p.executeUpdate();
    }catch(SQLException e){throw new IllegalStateException("Company membership update failed",e);}
  }
  public static final class CompanyOption {
    private final String id,name,currency;
    public CompanyOption(String id,String name,String currency){this.id=id;this.name=name;this.currency=currency;}
    public String getId(){return id;}
    public String getName(){return name;}
    public String getCurrency(){return currency;}
  }
}
