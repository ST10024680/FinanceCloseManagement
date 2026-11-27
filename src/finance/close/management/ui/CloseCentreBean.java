package finance.close.management.ui;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import java.util.*;
import javax.faces.bean.ManagedBean;
import javax.faces.bean.ViewScoped;
import javax.faces.application.FacesMessage;
import javax.faces.context.FacesContext;
import org.primefaces.event.FileUploadEvent;
import org.primefaces.model.DefaultStreamedContent;
import org.primefaces.model.StreamedContent;
import finance.close.management.core.*;

@ManagedBean(name="closeCentre")
@ViewScoped
public class CloseCentreBean implements Serializable {
  private static final long serialVersionUID=1L;
  private State state;
  // Fiscal year labels are presentation-only: periodInput.year remains a calendar year.
  private int fiscalStartYear=CloseEngine.today().getYear();
  private int fiscalStartMonth=1;
  public int getFiscalStartYear(){return fiscalStartYear;}
  public void setFiscalStartYear(int value){fiscalStartYear=value;}
  public int getFiscalStartMonth(){return FinancialYearSettings.startMonth();}
  public void setFiscalStartMonth(int value){fiscalStartMonth=value;}
  public java.util.List<javax.faces.model.SelectItem> getFiscalYearChoices(){
    int now=CloseEngine.today().getYear();
    java.util.List<javax.faces.model.SelectItem> items=new java.util.ArrayList<>();
    for(int year=now-6;year<=now+8;year++)items.add(new javax.faces.model.SelectItem(year,FinancialYearSettings.label(year)));
    return items;
  }
  public String getFiscalYearExplanation(){
    int month=FinancialYearSettings.startMonth();
    return month==1?"January–December: each financial year is within one calendar year.":
      "The financial year begins in "+java.time.Month.of(month).getDisplayName(java.time.format.TextStyle.FULL,java.util.Locale.ENGLISH)+
      ". Months before that start month belong to the following calendar year.";
  }
  public java.util.List<javax.faces.model.SelectItem> getFinanceManagerUsers(){return financeUsers("FinanceManager");}
  public java.util.List<javax.faces.model.SelectItem> getControllerUsers(){return financeUsers("FinancialController");}
  public java.util.List<javax.faces.model.SelectItem> getCfoUsers(){return financeUsers("CFO");}
  private java.util.List<javax.faces.model.SelectItem> financeUsers(String roleName){
    java.util.List<javax.faces.model.SelectItem> options=new java.util.ArrayList<>();
    ch.ivyteam.ivy.security.IRole role=ch.ivyteam.ivy.environment.Ivy.security().roles().find(roleName);
    if(role==null)return options;
    // Ivy 12 user repositories may expose different enumeration methods by installation.
    // Reflect only to enumerate; validateUser still enforces role membership at save time.
    Object repo=ch.ivyteam.ivy.environment.Ivy.security().users();
    Object found=null;
    for(String method:new String[]{"all","getAll","findAll","getUsers"}){
      try {found=repo.getClass().getMethod(method).invoke(repo);break;}
      catch(ReflectiveOperationException ignored) { /* Try supported alternative. */ }
    }
    if(found instanceof java.util.stream.Stream<?>)found=((java.util.stream.Stream<?>)found).collect(java.util.stream.Collectors.toList());
    if(found instanceof Object[])found=java.util.Arrays.asList((Object[])found);
    if(!(found instanceof Iterable<?>)){
      ch.ivyteam.ivy.environment.Ivy.log().warn("Finance user dropdown: Ivy user enumeration unavailable; check repository API.");
      return options;
    }
    for(Object candidate:(Iterable<?>)found){
      if(!(candidate instanceof ch.ivyteam.ivy.security.IUser))continue;
      ch.ivyteam.ivy.security.IUser user=(ch.ivyteam.ivy.security.IUser)candidate;
      if(user.isEnabled()&&role.isMember(user.getUserToken(),false))options.add(new javax.faces.model.SelectItem(user.getName(),user.getName()));
    }
    options.sort(java.util.Comparator.comparing(o->o.getLabel().toLowerCase(java.util.Locale.ROOT)));
    return options;
  }
  public void saveFiscalStartMonth(){run(()->{
    FinancialYearSettings.saveStartMonth(fiscalStartMonth);
    message("Financial-year start month saved. Existing periods retain their calendar dates.");
  });}

  // Stage 3: Company Onboarding UI for an existing, explicitly authorised entity.
  // This screen does not grant initial access or bypass company administration checks.
  private String onboardingCompanyId="", onboardingRegistration="", onboardingTradingName="", onboardingEmail="";
  private int onboardingFiscalMonth=1;
  private String onboardingMemberUsername="", onboardingMemberRole="FINANCE_USER";
  public String getOnboardingCompanyId(){return onboardingCompanyId;}
  public void setOnboardingCompanyId(String v){onboardingCompanyId=v;}
  public String getOnboardingRegistration(){return onboardingRegistration;}
  public void setOnboardingRegistration(String v){onboardingRegistration=v;}
  public String getOnboardingTradingName(){return onboardingTradingName;}
  public void setOnboardingTradingName(String v){onboardingTradingName=v;}
  public String getOnboardingEmail(){return onboardingEmail;}
  public void setOnboardingEmail(String v){onboardingEmail=v;}
  public int getOnboardingFiscalMonth(){return onboardingFiscalMonth;}
  public void setOnboardingFiscalMonth(int v){onboardingFiscalMonth=v;}
  public String getOnboardingMemberUsername(){return onboardingMemberUsername;}
  public void setOnboardingMemberUsername(String v){onboardingMemberUsername=v;}
  public String getOnboardingMemberRole(){return onboardingMemberRole;}
  public void setOnboardingMemberRole(String v){onboardingMemberRole=v;}
  public java.util.List<javax.faces.model.SelectItem> getOnboardingCompanyChoices(){
    java.util.List<javax.faces.model.SelectItem> result=new java.util.ArrayList<>();
    for(CompanyAccessService.CompanyOption c:CompanyAccessService.authorisedCompanies())
      result.add(new javax.faces.model.SelectItem(c.getId(),c.getName()+" ("+c.getId()+")"));
    return result;
  }
  public void saveOnboardingProfile(){run(()->{
    CompanyAccessService.registerProfile(onboardingCompanyId,onboardingRegistration,onboardingTradingName,onboardingEmail,onboardingFiscalMonth);
    message("Company profile updated.");
  });}
  public void grantOnboardingMember(){run(()->{
    // Resolve against the Ivy directory; do not accept arbitrary usernames.
    ch.ivyteam.ivy.security.IUser u=ch.ivyteam.ivy.environment.Ivy.security().users().find(onboardingMemberUsername);
    if(u==null||!u.isEnabled())throw new IllegalArgumentException("Select an enabled Axon Ivy user.");
    CompanyAccessService.grantMember(onboardingCompanyId,u.getName(),onboardingMemberRole);
    message("Company membership saved.");
  });}
  private int activeTabIndex=0;
  public int getActiveTabIndex(){return activeTabIndex;}
  public void setActiveTabIndex(int value){activeTabIndex=value;}
  private int createPeriodTabIndex(){Period p=getPeriod();return p!=null && "OPEN".equals(p.getStatus()) ? 9 : 8;}
  private String selectedPeriodId, workId;
  private PeriodInput periodInput=new PeriodInput();
  private JournalInput journalInput=new JournalInput();
  private WorkInput workInput=new WorkInput();
  private Template templateInput=new Template();
  private String entityName, entityCurrency="ZAR", selectedRecordId, postingReference, assignedUsername, assignedDueDate;
  public CloseCentreBean(){periodInput.setYear(CloseEngine.today().minusMonths(1).getYear());periodInput.setMonth(CloseEngine.today().minusMonths(1).getMonthValue());periodInput.setTargetDate(CloseEngine.today().toString());periodInput.setClosingDate(CloseEngine.today().toString());templateInput.setOwnerRole("Accountant");templateInput.setReviewerRole("SeniorAccountant");templateInput.setActive(true);templateInput.setMandatory(true);}
  // Financial Documents: captured against one close task or journal, the same list the Evidence
  // tab offers. The department of that item decides which capture fields are shown.
  private String financialDocumentRecordId;
  private String financialDocumentProfile;
  private Map<String,String> financialDocumentFields=new HashMap<>();
  public String getFinancialDocumentRecordId(){return financialDocumentRecordId;}
  public void setFinancialDocumentRecordId(String value){financialDocumentRecordId=value;}
  public String getFinancialDocumentProfile(){return financialDocumentProfile;}
  public String getFinancialDocumentProfileLabel(){return DocumentProfiles.label(financialDocumentProfile);}
  public String getFinancialDocumentRecordLabel(){return recordLabel(financialDocumentRecordId);}
  public Map<String,String> getFinancialDocumentFields(){return financialDocumentFields;}
  public void clearFinancialDocumentFields(){financialDocumentFields.clear();}
  // Files selected before the first Save Draft are held in this view only until
  // the new document has an ID. Existing drafts still upload immediately.
  private static final int MAX_PENDING_DOCUMENT_FILES=5;
  private final List<PendingFinancialFile> pendingFinancialFiles=new ArrayList<>();
  private static final class PendingFinancialFile implements Serializable {
    private static final long serialVersionUID=1L;
    final String name, mediaType;
    final byte[] bytes;
    PendingFinancialFile(String name,String mediaType,byte[] bytes){
      this.name=name;this.mediaType=mediaType;this.bytes=bytes;
    }
    public String getName(){return name;}
  }
  public List<PendingFinancialFile> getPendingFinancialFiles(){return pendingFinancialFiles;}
  private String editingFinancialDocumentId;
  public String getEditingFinancialDocumentId(){return editingFinancialDocumentId;}
  public java.util.List<FinancialDocumentStore.Document> getFinancialDocumentDrafts(){
    Period period=getPeriod();return period==null?java.util.Collections.emptyList():FinancialDocumentStore.list(period.getId());
  }
  /** Called when the task or journal picker changes; switches the form to that item's fields. */
  public void selectFinancialDocumentRecord(){
    financialDocumentProfile=profileForRecord(financialDocumentRecordId);
    financialDocumentFields=new HashMap<>();
  }
  private String profileForRecord(String recordId){
    Period period=getPeriod();
    if(period==null||recordId==null||recordId.isBlank())return null;
    for(CloseTask task:period.getTasks())if(task.getId().equals(recordId))return DocumentProfiles.profileFor(task.getDepartment(),task.getName());
    for(Journal journal:period.getJournals())if(journal.getId().equals(recordId))return DocumentProfiles.JOURNAL;
    return null;
  }
  private String recordLabel(String recordId){
    Period period=getPeriod();
    if(period==null||recordId==null||recordId.isBlank())return "Not linked";
    for(CloseTask task:period.getTasks())if(task.getId().equals(recordId))return task.getDepartment()+" — "+task.getName();
    for(Journal journal:period.getJournals())if(journal.getId().equals(recordId))return "Journal: "+journal.getDescription();
    return "Not linked";
  }
  public String financialDocumentLink(FinancialDocumentStore.Document doc){
    String label=FinancialDocumentStore.linkedRecordLabel(FinancialDocumentStore.decode(doc.getFields()),doc);
    return label==null||label.isBlank()?"Not linked":label;
  }
  public String financialDocumentFieldsLabel(FinancialDocumentStore.Document doc){
    return DocumentProfiles.label(FinancialDocumentStore.profile(FinancialDocumentStore.decode(doc.getFields()),doc));
  }
  // Document dates are entered as DD-MM-YYYY but remain ISO in storage for compatibility.
  private static final java.util.Set<String> FINANCIAL_DOCUMENT_DATE_KEYS = new java.util.HashSet<>(java.util.Arrays.asList(
      "invoiceDate", "dueDate", "statementStart", "statementEnd", "paymentDate", "journalDate",
      "documentDate", "acquisitionDate", "disposalDate"));
  private static String convertFinancialDocumentDate(String value, boolean toStorage){
    if(value==null || value.trim().isEmpty())return value;
    String raw=value.trim();
    try{
      java.time.LocalDate parsed;
      if(raw.matches("\\d{4}-\\d{2}-\\d{2}"))parsed=java.time.LocalDate.parse(raw);
      else parsed=java.time.LocalDate.parse(raw, java.time.format.DateTimeFormatter.ofPattern("dd-MM-uuuu")
          .withResolverStyle(java.time.format.ResolverStyle.STRICT));
      return parsed.format(toStorage?java.time.format.DateTimeFormatter.ISO_LOCAL_DATE:
          java.time.format.DateTimeFormatter.ofPattern("dd-MM-uuuu"));
    }catch(java.time.format.DateTimeParseException ex){
      throw new IllegalArgumentException("Invalid date '"+raw+"'. Please enter a real date in DD-MM-YYYY format (e.g. 31-12-2026).");
    }
  }
  private static void formatFinancialDocumentDates(Map<String,String> fields, boolean toStorage){
    for(String key:FINANCIAL_DOCUMENT_DATE_KEYS){
      if(fields.containsKey(key))fields.put(key,convertFinancialDocumentDate(fields.get(key),toStorage));
    }
  }
  public void saveFinancialDocumentDraft(){run(()->{
    getActor().require("Accountant","SeniorAccountant","FinanceManager");
    Period period=getPeriod();if(period==null||!"OPEN".equals(period.getStatus()))throw new IllegalArgumentException("Select an open financial period.");
    String profile=profileForRecord(financialDocumentRecordId);
    if(profile==null)throw new IllegalArgumentException("Select the task or journal the document supports.");
    financialDocumentProfile=profile;
    String link=recordLabel(financialDocumentRecordId);
    formatFinancialDocumentDates(financialDocumentFields,true);
    editingFinancialDocumentId=FinancialDocumentStore.save(period.getId(),profile,financialDocumentRecordId,link,financialDocumentFields,editingFinancialDocumentId,getActor().getUsername());
    // The document ID is now available; persist files queued before initial save.
    int uploaded=0;
    for(Iterator<PendingFinancialFile> it=pendingFinancialFiles.iterator();it.hasNext();){
      PendingFinancialFile file=it.next();
      FinancialDocumentStore.upload(period.getId(),editingFinancialDocumentId,file.name,file.mediaType,file.bytes,getActor().getUsername());
      it.remove();uploaded++;
    }
    message("Financial document draft saved for "+link+". Capture fields: "+DocumentProfiles.label(profile)+". "+(uploaded>0?uploaded+" initial attachment(s) saved.":"You can attach a PDF or image below."));
  });}
  public void editFinancialDocumentDraft(FinancialDocumentStore.Document doc){
    getActor().require("Accountant","SeniorAccountant","FinanceManager");
    Period period=getPeriod();if(period==null||!"OPEN".equals(period.getStatus())||!period.getId().equals(doc.getPeriodId()))throw new IllegalArgumentException("Select the matching open period.");
    Map<String,String> stored=FinancialDocumentStore.decode(doc.getFields());
    pendingFinancialFiles.clear();
    editingFinancialDocumentId=doc.getId();
    financialDocumentRecordId=FinancialDocumentStore.linkedRecordId(stored,doc);
    financialDocumentProfile=FinancialDocumentStore.profile(stored,doc);
    stored.remove(FinancialDocumentStore.PROFILE_KEY);
    stored.remove(FinancialDocumentStore.LINK_ID_KEY);
    stored.remove(FinancialDocumentStore.LINK_LABEL_KEY);
    formatFinancialDocumentDates(stored,false);
    financialDocumentFields=stored;
  }
  public void clearFinancialDocumentDraft(){pendingFinancialFiles.clear();editingFinancialDocumentId=null;financialDocumentRecordId=null;financialDocumentProfile=null;financialDocumentFields=new HashMap<>();}
  public java.util.List<FinancialDocumentStore.DocumentFile> getFinancialDocumentFiles(){
    Period period=getPeriod();return period==null||editingFinancialDocumentId==null?java.util.Collections.emptyList():FinancialDocumentStore.files(period.getId(),editingFinancialDocumentId);
  }
  public void uploadFinancialDocument(FileUploadEvent event){run(()->{
    getActor().require("Accountant","SeniorAccountant","FinanceManager");
    Period period=getPeriod();if(period==null||!"OPEN".equals(period.getStatus()))throw new IllegalArgumentException("Select an open financial period.");
    byte[] data=event.getFile().getContent();
    if(data==null||data.length==0||data.length>2097152)throw new IllegalArgumentException("Choose a non-empty file of at most 2 MB.");
    String name=event.getFile().getFileName();
    String type=event.getFile().getContentType();
    if(editingFinancialDocumentId==null){
      if(pendingFinancialFiles.size()>=MAX_PENDING_DOCUMENT_FILES)throw new IllegalArgumentException("Save the draft before adding more than five attachments.");
      // Validate the same extension and magic bytes as the database upload path
      // without writing a file before the draft exists.
      FinancialDocumentStore.validateUpload(name,type,data);
      pendingFinancialFiles.add(new PendingFinancialFile(name,type,data));
      message("File queued. Click Save draft to save the document and its attachment together.");
    }else{
      String storedName=FinancialDocumentStore.upload(period.getId(),editingFinancialDocumentId,name,type,data,getActor().getUsername());
      message("Financial document file uploaded as '"+storedName+"'. The original file is retained.");
    }
  });}
  public StreamedContent downloadFinancialDocument(FinancialDocumentStore.DocumentFile file){
    Period period=getPeriod();
    if(period==null)throw new IllegalArgumentException("Select the financial period that owns this attachment.");
    // A retained attachment stays downloadable after the period leaves OPEN: the close approval
    // stages and the audit trail both need the original evidence.
    byte[] data=FinancialDocumentStore.download(period.getId(),file.getDocumentId(),file.getId());
    String name=file.getFilename()==null||file.getFilename().isBlank()?"document":file.getFilename();
    String contentType=file.getMediaType()==null||file.getMediaType().isBlank()?"application/octet-stream":file.getMediaType();
    return DefaultStreamedContent.builder().name(name).contentType(contentType).stream(()->new ByteArrayInputStream(data)).build();
  }
  private String linkRecoveryMessage;
  public String getLinkRecoveryMessage(){return linkRecoveryMessage;}
  public void refresh(){
    state=CloseService.snapshot();
    try{
      int repaired=CloseService.repairTaskLinks(state);
      if(repaired>0){state=CloseService.snapshot();linkRecoveryMessage="Restored "+repaired+" task link(s).";}
    }catch(RuntimeException e){linkRecoveryMessage="Task link recovery could not finish. "+e.getMessage();}
  }
  public void repairTaskLinks(){
    linkRecoveryMessage=null;refresh();
    if(linkRecoveryMessage==null)linkRecoveryMessage="No additional unique matches found. Check that the matching tasks still exist on Home and that you can access their process data.";
  }
  public State getState(){if(state==null)refresh();return state;}
  public Actor getActor(){return CloseService.actor();}
  public boolean isManager(){return getActor().has("FinanceManager");}
  public boolean isAdmin(){return getActor().has("SystemAdministrator");}
  public boolean isJournalCreator(){return getActor().has("Accountant")||getActor().has("SeniorAccountant")||isManager();}
  public boolean isPoster(){return isManager()||getActor().has("FinancialController");}
  public Period getPeriod(){if(selectedPeriodId==null||selectedPeriodId.isBlank()){if(getState().getPeriods().isEmpty())return null;selectedPeriodId=getState().getPeriods().get(getState().getPeriods().size()-1).getId();}return CloseEngine.period(getState(),selectedPeriodId);}
  public List<String> getBlockers(){return getPeriod()==null?List.of():CloseEngine.blockers(getPeriod());}
  public List<WorkItem> getMyWork(){if(getPeriod()==null)return List.of();return CloseEngine.myWork(getState(),getActor()).stream().filter(w->getPeriod().getId().equals(w.getPeriodId())).collect(java.util.stream.Collectors.toList());}
  public List<Notice> getNotices(){Actor a=getActor();List<Notice> list=new ArrayList<>();for(Notice n:getState().getNotifications())if(getPeriod()!=null&&getPeriod().getId().equals(n.getPeriodId())&&(a.getUsername().equals(n.getRecipient())||a.has(n.getRecipient())))list.add(n);Collections.reverse(list);return list.subList(0,Math.min(50,list.size()));}
  public List<Audit> getAudit(){List<Audit> list=new ArrayList<>();for(Audit e:getState().getAudit())if(getPeriod()!=null&&getPeriod().getId().equals(e.getPeriodId()))list.add(e);Collections.reverse(list);return list;}
  public long getOverdueCount(){return getPeriod()==null?0:getPeriod().getTasks().stream().filter(CloseTask::isOverdue).count();}
  public List<String> getRoles(){return List.of("Accountant","SeniorAccountant","FinanceManager","FinancialController","CFO","SystemAdministrator");}
  public List<String> getReasons(){return List.of("Timing difference","Missing transaction","Duplicate","Bank charge","Incorrect posting","Unknown transaction","Other");}
  public void selectPeriod(){editPeriodInput=null;editingPeriodId=null;editingFinancialDocumentId=null;pendingFinancialFiles.clear();financialDocumentFields=new HashMap<>();financialDocumentRecordId=null;financialDocumentProfile=null;refresh();}
  public String taskLink(WorkItem item){return CloseService.taskLink(item);}
  private void message(String text){FacesContext.getCurrentInstance().addMessage(null,new FacesMessage(FacesMessage.SEVERITY_INFO,"Done",text));}
  private void run(Runnable action){try{action.run();refresh();}catch(RuntimeException e){FacesContext context=FacesContext.getCurrentInstance();context.addMessage(null,new FacesMessage(FacesMessage.SEVERITY_ERROR,"Action could not be completed",e.getMessage()==null?"Refresh and retry. Check the runtime log for details.":e.getMessage()));context.validationFailed();context.renderResponse();}}
  public void openPeriod(String id){if(id!=null&&!id.isBlank()&&selectedPeriodId==null){selectedPeriodId=id;refresh();}}
  public void createFromForm(finance.close.management.StartMonthEndCloseData data){run(()->data.setPeriodId(CloseService.createFromForm(data)));}
  public void createPeriod(){
    // Keep Create Period selected after success or server-side validation failure.
    activeTabIndex=createPeriodTabIndex();
    run(()->{periodInput.setYear(FinancialYearSettings.calendarYear(fiscalStartYear,periodInput.getMonth()));CloseService.create(periodInput);message("Close period created. Native workflow tasks are being assigned.");});
  }
  private String editSelectedPeriodId;
  public String getEditSelectedPeriodId(){return editSelectedPeriodId;}
  public void setEditSelectedPeriodId(String id){editSelectedPeriodId=id;}
  public void chooseEditPeriod(){editPeriodInput=null;editingPeriodId=null;}
  private PeriodInput editPeriodInput;
  private String editingPeriodId;
  public PeriodInput getEditPeriodInput(){return editPeriodInput;}
  public void beginEditPeriod(){run(()->{
    getActor().require("FinanceManager");
    if(editSelectedPeriodId==null||editSelectedPeriodId.isBlank())throw new IllegalArgumentException("Choose an existing financial period first.");
    Period p=CloseEngine.period(getState(),editSelectedPeriodId);
    if(p==null)throw new IllegalArgumentException("The selected period no longer exists. Refresh and try again.");
    if(!"OPEN".equals(p.getStatus()))throw new IllegalArgumentException("Only OPEN periods can be edited.");
    editingPeriodId=p.getId();editPeriodInput=new PeriodInput();
    editPeriodInput.setEntityId(p.getEntityId());editPeriodInput.setYear(p.getYear());editPeriodInput.setMonth(p.getMonth());editPeriodInput.setTargetDate(p.getTargetDate());editPeriodInput.setClosingDate(p.getClosingDate());editPeriodInput.setManager(p.getManager());editPeriodInput.setController(p.getController());editPeriodInput.setCfo(p.getCfo());
  });}
  public void cancelEditPeriod(){editPeriodInput=null;editingPeriodId=null;}
  public void savePeriod(){run(()->{
    if(editPeriodInput==null||editingPeriodId==null||!editingPeriodId.equals(editSelectedPeriodId))throw new IllegalArgumentException("Load the chosen period before editing.");
    CloseService.editPeriod(editingPeriodId,editPeriodInput);cancelEditPeriod();message("Financial month updated. Existing records retained.");
  });}
  public void requestClose(){run(()->{Actor a=getActor();String pid=getPeriod().getId();CloseService.update(s->CloseEngine.requestClose(s,pid,a));message("Close sent to the controller for approval.");});}
  public void createJournal(){run(()->{Actor a=getActor();String pid=getPeriod().getId();CloseService.update(s->CloseEngine.createJournal(s,pid,journalInput,a));journalInput=new JournalInput();message("Balanced journal request created and routed for approval.");});}
  public void cancelJournal(Journal journal){run(()->{Actor a=getActor();String pid=getPeriod().getId();CloseService.update(s->CloseEngine.cancelJournal(s,pid,journal.getId(),a));message("Rejected journal cancelled.");});}
  public void markPosted(Journal journal){run(()->{Actor a=getActor();String pid=getPeriod().getId();CloseService.update(s->CloseEngine.markPosted(s,pid,journal.getId(),postingReference,a));message("Posting reference recorded. No ERP transaction was sent.");});}
  public void saveRules(){run(()->{Actor a=getActor();Rules rules=getState().getRules();CloseService.update(s->CloseEngine.saveRules(s,rules,a));message("Rules saved for new requests.");});}
  public void editTemplate(Template row){templateInput=row;}
  public void saveTemplate(){run(()->{Actor a=getActor();Template template=templateInput;if(template.getOwnerUsername()!=null&&!template.getOwnerUsername().isBlank())CloseService.validateUser(template.getOwnerUsername(),template.getOwnerRole());CloseService.update(s->CloseEngine.saveTemplate(s,template,a));templateInput=new Template();templateInput.setOwnerRole("Accountant");templateInput.setReviewerRole("SeniorAccountant");templateInput.setActive(true);templateInput.setMandatory(true);message("Template saved. Existing periods are unchanged.");});}
  public void addEntity(){run(()->{Actor a=getActor();CloseService.update(s->CloseEngine.addEntity(s,entityName,entityCurrency,a));entityName="";message("Entity added.");});}
  public void assignTask(){run(()->{Actor a=getActor();String pid=getPeriod().getId();CloseTask t=CloseEngine.task(getPeriod(),selectedRecordId);CloseService.validateUser(assignedUsername,t.getOwnerRole());CloseService.update(s->CloseEngine.assign(s,pid,selectedRecordId,assignedUsername,assignedDueDate,a));CloseService.reconcileNativeAssignments();message("Task reassigned.");});}
  public void runDeadlineCheck(){run(()->{getActor().require("FinanceManager","SystemAdministrator");CloseService.runDeadlines();message("Deadline checks and due accrual reversals processed.");});}
  public void migrateLegacy(){run(()->{CloseService.migrateLegacy();message("Previous Ivy business data imported into MySQL.");});}
  public void recoverMissingTasks(){run(()->{
    int queued=CloseService.recoverMissingTasks();
    message(queued+" missing workflow task(s) queued for recreation. Refresh Home after dispatch finishes. Existing business records were retained.");
  });}
  public void retryDispatch(){run(()->{getActor().require("SystemAdministrator");CloseService.retryDispatch();message("Undispatched workflow items retried. See runtime log if items remain queued.");});}
  public void openWork(String id){if(id!=null&&!id.equals(workId)){workId=id;refresh();WorkItem w=CloseEngine.work(getState(),id);if(!CloseEngine.canWork(w,getActor()))throw new IllegalArgumentException("This work item belongs to another user or role.");CloseService.registerOpenedWork(id);refresh();selectedPeriodId=w.getPeriodId();workInput=new WorkInput();if("TASK_EXECUTE".equals(w.getKind())){CloseTask t=CloseEngine.task(getPeriod(),w.getRecordId());workInput.setComment(t.getComment());workInput.setAccount(t.getAccount());workInput.setOpeningBalance(t.getOpeningBalance());workInput.setBankBalance(t.getBankBalance());workInput.setErpBalance(t.getErpBalance());}selectedRecordId=w.getRecordId();}}
  public WorkItem getCurrentWork(){return workId==null?null:CloseEngine.work(getState(),workId);}
  public CloseTask getCurrentTask(){WorkItem w=getCurrentWork();return w!=null&&w.getKind().startsWith("TASK_")?CloseEngine.task(getPeriod(),w.getRecordId()):null;}
  public Journal getCurrentJournal(){WorkItem w=getCurrentWork();return w!=null&&"JOURNAL_APPROVAL".equals(w.getKind())?CloseEngine.journal(getPeriod(),w.getRecordId()):null;}
  public ExceptionRecord getCurrentException(){WorkItem w=getCurrentWork();if(w==null||!"EXCEPTION".equals(w.getKind()))return null;return getPeriod().getExceptions().stream().filter(e->e.getId().equals(w.getRecordId())).findFirst().orElse(null);}
  public List<String> getDecisions(){WorkItem w=getCurrentWork();if(w==null)return List.of();switch(w.getKind()){case "TASK_EXECUTE":return getCurrentTask().isReconciliation()?List.of("SUBMIT","EXCEPTION"):List.of("SUBMIT");case "TASK_REVIEW":case "CLOSE_CONTROLLER":case "CLOSE_CFO":return List.of("APPROVE","RETURN");case "JOURNAL_APPROVAL":return List.of("APPROVE","REJECT");case "EXCEPTION":return List.of("RESOLVE");default:return List.of("ACKNOWLEDGE");}}
  public boolean isWorkPending(){return getCurrentWork()!=null&&"PENDING".equals(getCurrentWork().getStatus());}
  public void completeWork(){run(()->{CloseService.complete(workId,workInput);message("Work completed.");});}
  public List<Attachment> getEvidence(){if(getPeriod()==null)return List.of();List<Attachment> list=new ArrayList<>();for(Attachment f:getPeriod().getAttachments())if(selectedRecordId==null||selectedRecordId.equals(f.getRecordId()))list.add(f);return list;}
  public void upload(FileUploadEvent event){run(()->{if(selectedRecordId==null||selectedRecordId.isBlank())throw new IllegalArgumentException("Select a task or journal before uploading evidence.");byte[] bytes=event.getFile().getContent();if(bytes==null||bytes.length>2*1024*1024)throw new IllegalArgumentException("File must be at most 2 MB.");String name=event.getFile().getFileName();String lower=name.toLowerCase(Locale.ROOT);if(!lower.matches(".*\\.(pdf|png|jpg|jpeg|txt|csv|docx|xlsx)$"))throw new IllegalArgumentException("Use PDF, image, TXT, CSV, DOCX or XLSX evidence.");Attachment f=new Attachment();f.setRecordId(selectedRecordId);f.setFilename(name.replaceAll(".*[/\\\\]",""));f.setMediaType("application/octet-stream");f.setBase64(Base64.getEncoder().encodeToString(bytes));Actor a=getActor();String pid=getPeriod().getId();CloseService.update(s->CloseEngine.addAttachment(s,pid,f,a));message("Evidence uploaded.");});}
  public StreamedContent download(Attachment f){return DefaultStreamedContent.builder().name(f.getFilename()).contentType("application/octet-stream").stream(()->new ByteArrayInputStream(Base64.getDecoder().decode(f.getBase64()))).build();}
  public StreamedContent getAuditDownload(){StringBuilder out=new StringBuilder("timestamp,actor,action,period,record,detail\r\n");for(Audit e:getAudit())out.append(csv(e.getTimestamp())).append(',').append(csv(e.getActor())).append(',').append(csv(e.getAction())).append(',').append(csv(e.getPeriodId())).append(',').append(csv(e.getRecordId())).append(',').append(csv(e.getDetail())).append("\r\n");byte[] bytes=out.toString().getBytes(StandardCharsets.UTF_8);return DefaultStreamedContent.builder().name("close-audit.csv").contentType("text/csv").stream(()->new ByteArrayInputStream(bytes)).build();}
  private String csv(String value){String v=value==null?"":value;if(v.matches("^[=+@-].*"))v="'"+v;return "\""+v.replace("\"","\"\"")+"\"";}
  public PeriodInput getPeriodInput(){return periodInput;} public JournalInput getJournalInput(){return journalInput;} public WorkInput getWorkInput(){return workInput;} public Template getTemplateInput(){return templateInput;}
  public String getSelectedPeriodId(){return selectedPeriodId;}public void setSelectedPeriodId(String v){selectedPeriodId=v;}
  public String getEntityName(){return entityName;}public void setEntityName(String v){entityName=v;}public String getEntityCurrency(){return entityCurrency;}public void setEntityCurrency(String v){entityCurrency=v;}
  public String getSelectedRecordId(){return selectedRecordId;}public void setSelectedRecordId(String v){selectedRecordId=v;}public String getPostingReference(){return postingReference;}public void setPostingReference(String v){postingReference=v;}
  public String getAssignedUsername(){return assignedUsername;}public void setAssignedUsername(String v){assignedUsername=v;}public String getAssignedDueDate(){return assignedDueDate;}public void setAssignedDueDate(String v){assignedDueDate=v;}
}
