package finance.close.management.ui;

import java.io.Serializable;
import javax.faces.bean.ManagedBean;
import javax.faces.bean.ViewScoped;
import javax.faces.application.FacesMessage;
import javax.faces.context.FacesContext;
import finance.close.management.core.CompanyRegistrationService;

@ManagedBean(name="companyRegistration")
@ViewScoped
public class CompanyRegistrationBean implements Serializable {
  private static final long serialVersionUID=1L;
  private String companyName,registrationNumber,tradingName,contactEmail,currency="ZAR",administrator,
      financeManager,controller,cfo,createdCompanyId;
  private int financialYearStartMonth=1;
  public String getCompanyName(){return companyName;}
  public void setCompanyName(String v){companyName=v;}
  public String getRegistrationNumber(){return registrationNumber;}
  public void setRegistrationNumber(String v){registrationNumber=v;}
  public String getTradingName(){return tradingName;}
  public void setTradingName(String v){tradingName=v;}
  public String getContactEmail(){return contactEmail;}
  public void setContactEmail(String v){contactEmail=v;}
  public String getCurrency(){return currency;}
  public void setCurrency(String v){currency=v;}
  public String getAdministrator(){return administrator;}
  public void setAdministrator(String v){administrator=v;}
  public String getFinanceManager(){return financeManager;}
  public void setFinanceManager(String v){financeManager=v;}
  public String getController(){return controller;}
  public void setController(String v){controller=v;}
  public String getCfo(){return cfo;}
  public void setCfo(String v){cfo=v;}
  public int getFinancialYearStartMonth(){return financialYearStartMonth;}
  public void setFinancialYearStartMonth(int v){financialYearStartMonth=v;}
  public String getCreatedCompanyId(){return createdCompanyId;}
  public void register(){
    try {
      createdCompanyId=CompanyRegistrationService.register(companyName,registrationNumber,tradingName,contactEmail,
        currency,financialYearStartMonth,administrator,financeManager,controller,cfo);
      FacesContext.getCurrentInstance().addMessage(null,new FacesMessage(FacesMessage.SEVERITY_INFO,
        "Company registered successfully", "Company ID: "+createdCompanyId));
    } catch(SecurityException | IllegalArgumentException e) {
      FacesContext.getCurrentInstance().addMessage(null,new FacesMessage(FacesMessage.SEVERITY_ERROR,"Registration blocked",e.getMessage()));
    } catch (RuntimeException e) {
    	   java.util.logging.Logger
           .getLogger(CompanyRegistrationBean.class.getName())
           .log(java.util.logging.Level.SEVERE,
                "Company registration failed", e);
       FacesContext.getCurrentInstance().addMessage(
           null,
           new FacesMessage(
               FacesMessage.SEVERITY_ERROR,
               "Registration failed",
               "An internal error occurred. Check the server log."
           )
       );
    }
  }
}
