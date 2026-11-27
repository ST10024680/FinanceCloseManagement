package finance.close.management.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

/** Pure business rules. Persistence and Axon Ivy workflow adapters live in CloseService. */
public final class CloseEngine {
  public static final Set<String> ROLES = Set.of("Accountant", "SeniorAccountant", "FinanceManager", "FinancialController", "CFO", "SystemAdministrator");
  private CloseEngine() { }
  public static String id() { return UUID.randomUUID().toString(); }
  public static String now() { return Instant.now().toString(); }
  public static LocalDate today() { return LocalDate.now(ZoneId.of("Africa/Johannesburg")); }
  private static void check(boolean ok, String message) { if(!ok) throw new IllegalArgumentException(message); }
  public static String text(String value, String label) { check(value!=null && !value.trim().isEmpty(), label+" is required."); check(value.length()<=4000,label+" is too long."); return value.trim(); }
  private static BigDecimal money(BigDecimal value) { check(value!=null,"Amount is required."); check(value.scale()<=2,"Use at most two decimal places."); return value; }
  public static State initial() {
    State s=new State(); Entity entity=new Entity();entity.setId("abc-manufacturing");entity.setName("ABC Manufacturing");entity.setCurrency("ZAR");s.getEntities().add(entity);
    Rules r=s.getRules();r.setManagerJournalThreshold(new BigDecimal("100000"));r.setControllerJournalThreshold(new BigDecimal("500000"));r.setReconciliationThreshold(new BigDecimal("10000"));r.setEscalationDays(2);r.setReminderDays(1);
    String[][] groups={
      {"Accounts Payable","AP reconciliation","Outstanding invoices","GRNI review","Supplier statement reconciliation","AP ageing review","AP cut-off review","Supplier debit balances"},
      {"Accounts Receivable","AR reconciliation","Customer ageing","Bad debt review","Credit notes","Receipts reconciliation","AR cut-off review","Customer credit balances"},
      {"General Ledger","Suspense account review","Accruals","Prepayments","Journal review","GL reconciliation","Trial balance review","Tax control reconciliation"},
      {"Bank","Bank reconciliation","Outstanding payments","Unidentified receipts","Bank charges","Petty cash reconciliation","Cash clearing review","Payment cut-off review"},
      {"Fixed Assets","Asset additions","Asset disposals","Depreciation","Asset register reconciliation","Capital work in progress","Asset impairment review","Asset supporting evidence"},
      {"Intercompany","Intercompany balances","Difference investigation","Confirmation between entities","Intercompany reconciliation","Intercompany journals","Intercompany cut-off","Intercompany sign-off"}
    };
    int index=0;
    for(String[] group:groups) for(int i=1;i<group.length;i++) {
      Template t=new Template();t.setId(id());t.setDepartment(group[0]);t.setName(group[i]);t.setOwnerRole("Accountant");t.setReviewerRole("SeniorAccountant");t.setDueOffset(-3+(index++%4));t.setMandatory(true);t.setReconciliation(group[i].toLowerCase().contains("reconciliation"));t.setActive(true);s.getTemplates().add(t);
    }
    return s;
  }
  public static Period period(State s,String id) { return s.getPeriods().stream().filter(p->p.getId().equals(id)).findFirst().orElseThrow(()->new IllegalArgumentException("Close period not found.")); }
  public static WorkItem work(State s,String id) { return s.getWork().stream().filter(w->w.getId().equals(id)).findFirst().orElseThrow(()->new IllegalArgumentException("Workflow item not found.")); }
  public static CloseTask task(Period p,String id) { return p.getTasks().stream().filter(t->t.getId().equals(id)).findFirst().orElseThrow(()->new IllegalArgumentException("Close task not found.")); }
  public static Journal journal(Period p,String id) { return p.getJournals().stream().filter(j->j.getId().equals(id)).findFirst().orElseThrow(()->new IllegalArgumentException("Journal not found.")); }
  private static ExceptionRecord exception(Period p,String id) { return p.getExceptions().stream().filter(e->e.getId().equals(id)).findFirst().orElseThrow(()->new IllegalArgumentException("Exception not found.")); }
  private static void editable(Period p) { check("OPEN".equals(p.getStatus()),"This period is locked for close approval or already closed."); }
  private static void audit(State s,Period p,String record,Actor a,String action,String detail) {
    Audit e=new Audit();e.setId(id());e.setPeriodId(p==null?null:p.getId());e.setRecordId(record);e.setActor(a.getUsername());e.setAction(action);e.setDetail(detail);e.setTimestamp(now());s.getAudit().add(e);
  }
  private static void notice(State s,Period p,String recipient,String message) { Notice n=new Notice();n.setId(id());n.setPeriodId(p.getId());n.setRecipient(recipient);n.setMessage(message);n.setCreatedAt(now());s.getNotifications().add(n); }
  private static WorkItem queue(State s,Period p,String record,String kind,String title,String role,String owner,String due) {
    WorkItem w=new WorkItem();w.setId(id());w.setPeriodId(p.getId());w.setRecordId(record);w.setKind(kind);w.setTitle(title+" — "+p.getLabel());w.setRole(role);w.setOwnerUsername(owner);w.setDueDate(due);w.setStatus("PENDING");s.getWork().add(w);notice(s,p,owner==null||owner.isBlank()?role:owner,"Assigned: "+w.getTitle());return w;
  }
  private static String owner(Period p,String role) { if("FinanceManager".equals(role))return p.getManager();if("FinancialController".equals(role))return p.getController();if("CFO".equals(role))return p.getCfo();return null; }
  public static boolean canWork(WorkItem w,Actor a) { return a.has(w.getRole()) && (w.getOwnerUsername()==null||w.getOwnerUsername().isBlank()||w.getOwnerUsername().equals(a.getUsername())); }
  private static String resolveClosingDate(String raw, LocalDate target, YearMonth ym) {
    LocalDate date = raw == null || raw.isBlank() ? target : LocalDate.parse(raw);
    check(!date.isBefore(ym.atEndOfMonth()), "Planned closing date cannot precede the period end.");
    return date.toString();
  }
  public static Period create(State s,PeriodInput in,Actor a) {
    a.require("FinanceManager");check(in.getYear()>=2000&&in.getYear()<=2100,"Financial year must be between 2000 and 2100.");check(in.getMonth()>=1&&in.getMonth()<=12,"Select a valid month.");
    Entity entity=s.getEntities().stream().filter(e->e.getId().equals(in.getEntityId())).findFirst().orElseThrow(()->new IllegalArgumentException("Select a configured entity."));
    check(s.getPeriods().stream().noneMatch(p->p.getEntityId().equals(entity.getId())&&p.getYear()==in.getYear()&&p.getMonth()==in.getMonth()),"A close period already exists for this entity and month.");
    YearMonth ym=YearMonth.of(in.getYear(),in.getMonth());LocalDate target=LocalDate.parse(text(in.getTargetDate(),"Target date"));check(!target.isBefore(ym.atEndOfMonth()),"Target close date cannot be before the period end.");
    Period p=new Period();p.setId(id());p.setEntityId(entity.getId());p.setCompany(entity.getName());p.setCurrency(entity.getCurrency());p.setYear(in.getYear());p.setMonth(in.getMonth());p.setStartDate(ym.atDay(1).toString());p.setEndDate(ym.atEndOfMonth().toString());p.setTargetDate(target.toString());p.setClosingDate(resolveClosingDate(in.getClosingDate(),target,ym));p.setManager(text(in.getManager(),"Finance manager username"));p.setController(text(in.getController(),"Controller username"));p.setCfo(text(in.getCfo(),"CFO username"));check(!p.getManager().equals(p.getController())&&!p.getManager().equals(p.getCfo())&&!p.getController().equals(p.getCfo()),"Manager, controller and CFO must be different users.");p.setStatus("OPEN");p.setCreatedBy(a.getUsername());p.setCreatedAt(now());
    if(in.getPreviousPeriodId()!=null&&!in.getPreviousPeriodId().isBlank()) {
      Period previous=period(s,in.getPreviousPeriodId());check(previous.getEntityId().equals(p.getEntityId()),"Select a previous period for the same entity.");check(YearMonth.of(previous.getYear(),previous.getMonth()).isBefore(ym),"Template period must be earlier than the new period.");
      for(CloseTask source:previous.getTasks()) {CloseTask t=new CloseTask();t.setId(id());t.setTemplateId(source.getTemplateId());t.setName(source.getName());t.setDepartment(source.getDepartment());t.setOwnerRole(source.getOwnerRole());t.setOwnerUsername(source.getOwnerUsername());t.setReviewerRole(source.getReviewerRole());t.setMandatory(source.isMandatory());t.setReconciliation(source.isReconciliation());t.setDueOffset(source.getDueOffset());addTask(s,p,t,target);}
    } else for(Template source:s.getTemplates()) if(source.isActive()) {CloseTask t=new CloseTask();t.setId(id());t.setTemplateId(source.getId());t.setName(source.getName());t.setDepartment(source.getDepartment());t.setOwnerRole(source.getOwnerRole());t.setOwnerUsername(source.getOwnerUsername());t.setReviewerRole(source.getReviewerRole());t.setMandatory(source.isMandatory());t.setReconciliation(source.isReconciliation());t.setDueOffset(source.getDueOffset());addTask(s,p,t,target);}
    check(!p.getTasks().isEmpty(),"The template must contain at least one active task.");s.getPeriods().add(p);audit(s,p,p.getId(),a,"PERIOD_CREATED",p.getTasks().size()+" tasks generated");return p;
  }
  /** Update the existing period without regenerating its tasks or records. */
  public static void editPeriod(State s,String periodId,PeriodInput in,Actor a) {
    a.require("FinanceManager");Period p=period(s,periodId);editable(p);
    check(in.getYear()>=2000&&in.getYear()<=2100,"Financial year must be between 2000 and 2100.");
    check(in.getMonth()>=1&&in.getMonth()<=12,"Select a valid month.");
    Entity entity=s.getEntities().stream().filter(e->e.getId().equals(in.getEntityId())).findFirst().orElseThrow(()->new IllegalArgumentException("Select a configured entity."));
    check(s.getPeriods().stream().noneMatch(other->!other.getId().equals(periodId)&&other.getEntityId().equals(entity.getId())&&other.getYear()==in.getYear()&&other.getMonth()==in.getMonth()),"A close period already exists for this entity and month.");
    boolean identityChanged=!p.getEntityId().equals(entity.getId())||p.getYear()!=in.getYear()||p.getMonth()!=in.getMonth();
    check(!identityChanged||(p.getJournals().isEmpty()&&p.getAccruals().isEmpty()&&p.getExceptions().isEmpty()&&p.getAttachments().isEmpty()&&p.getTasks().stream().allMatch(t->"PENDING".equals(t.getStatus()))),"Entity, year and month cannot change after work or financial records have been recorded. Target date and approvers can still be edited.");
    YearMonth ym=YearMonth.of(in.getYear(),in.getMonth());
    LocalDate target=LocalDate.parse(text(in.getTargetDate(),"Target date"));
    check(!target.isBefore(ym.atEndOfMonth()),"Target close date cannot be before the period end.");
    String manager=text(in.getManager(),"Finance manager username"),controller=text(in.getController(),"Controller username"),cfo=text(in.getCfo(),"CFO username");
    check(!manager.equals(controller)&&!manager.equals(cfo)&&!controller.equals(cfo),"Manager, controller and CFO must be different users.");
    String before=p.getLabel()+"; target="+p.getTargetDate()+"; manager="+p.getManager()+"; controller="+p.getController()+"; CFO="+p.getCfo();
    String oldLabel=p.getLabel();boolean targetChanged=!target.toString().equals(p.getTargetDate());
    p.setEntityId(entity.getId());p.setCompany(entity.getName());p.setCurrency(entity.getCurrency());p.setYear(in.getYear());p.setMonth(in.getMonth());p.setStartDate(ym.atDay(1).toString());p.setEndDate(ym.atEndOfMonth().toString());p.setTargetDate(target.toString());p.setClosingDate(resolveClosingDate(in.getClosingDate(),target,ym));p.setManager(manager);p.setController(controller);p.setCfo(cfo);
    if(targetChanged)for(CloseTask t:p.getTasks())if(!"APPROVED".equals(t.getStatus())){t.setDueDate(target.plusDays(t.getDueOffset()).toString());t.setEscalated(false);t.setLastNoticeDate(null);}
    for(WorkItem w:s.getWork())if(periodId.equals(w.getPeriodId())&&"PENDING".equals(w.getStatus())){
      String title=w.getTitle();if(title.endsWith(oldLabel))w.setTitle(title.substring(0,title.length()-oldLabel.length())+p.getLabel());
      String namedOwner=owner(p,w.getRole());if(namedOwner!=null)w.setOwnerUsername(namedOwner);
      if(targetChanged){if(w.getKind().startsWith("TASK_"))w.setDueDate(task(p,w.getRecordId()).getDueDate());else if("JOURNAL_APPROVAL".equals(w.getKind()))w.setDueDate(p.getTargetDate());}
    }
    audit(s,p,p.getId(),a,"PERIOD_UPDATED",before+" -> "+p.getLabel()+"; target="+p.getTargetDate()+"; manager="+manager+"; controller="+controller+"; CFO="+cfo);
  }
  private static void addTask(State s,Period p,CloseTask t,LocalDate target) {t.setDueDate(target.plusDays(t.getDueOffset()).toString());t.setStatus("PENDING");p.getTasks().add(t);queue(s,p,t.getId(),"TASK_EXECUTE",t.getName(),t.getOwnerRole(),t.getOwnerUsername(),t.getDueDate());}
  public static List<String> blockers(Period p) {
    List<String> b=new ArrayList<>();for(CloseTask t:p.getTasks())if(t.isMandatory()&&!"APPROVED".equals(t.getStatus()))b.add(t.getName()+": "+t.getStatus());
    for(ExceptionRecord e:p.getExceptions())if(!"RESOLVED".equals(e.getStatus()))b.add("Exception "+e.getId().substring(0,8)+": "+e.getReason());
    for(Journal j:p.getJournals())if(!Set.of("APPROVED","POSTED","CANCELLED").contains(j.getStatus()))b.add("Journal: "+j.getDescription()+" ("+j.getStatus()+")");return b;
  }
  public static void requestClose(State s,String periodId,Actor a) {a.require("FinanceManager");Period p=period(s,periodId);editable(p);check(p.getManager().equals(a.getUsername()),"Only the assigned finance manager can request this close.");check(blockers(p).isEmpty(),"Close blocked: "+String.join("; ",blockers(p)));p.setStatus("CONTROLLER_REVIEW");queue(s,p,p.getId(),"CLOSE_CONTROLLER","Review period closure","FinancialController",p.getController(),p.getTargetDate());audit(s,p,p.getId(),a,"CLOSE_REQUESTED","Period locked for approval");}
  public static void complete(State s,String workId,WorkInput input,Actor a) {
    WorkItem w=work(s,workId);check("PENDING".equals(w.getStatus()),"This work item has already been completed.");check(canWork(w,a),"This task belongs to another user or role.");Period p=period(s,w.getPeriodId());String decision=text(input.getDecision(),"Decision");
    switch(w.getKind()) {
      case "TASK_EXECUTE": {
        editable(p);CloseTask t=task(p,w.getRecordId());
        String notes=text(input.getComment(),"Work notes");
        check("SUBMIT".equals(decision)||"EXCEPTION".equals(decision),"Choose Submit or Create exception.");
        if(t.isReconciliation()) {
          text(input.getAccount(),"Account");money(input.getOpeningBalance());money(input.getBankBalance());money(input.getErpBalance());
          if("SUBMIT".equals(decision))check(input.getBankBalance().subtract(input.getErpBalance()).signum()==0,"An unreconciled difference requires an exception.");
        }
        if("EXCEPTION".equals(decision)){check(t.isReconciliation(),"Exceptions here require a reconciliation task.");text(input.getReason(),"Exception reason");}
        t.setComment(notes);t.setSubmittedBy(a.getUsername());
        if(t.isReconciliation()) {t.setAccount(text(input.getAccount(),"Account"));t.setOpeningBalance(money(input.getOpeningBalance()));t.setBankBalance(money(input.getBankBalance()));t.setErpBalance(money(input.getErpBalance()));t.setDifference(t.getBankBalance().subtract(t.getErpBalance()));}
        if("EXCEPTION".equals(decision)) {check(t.isReconciliation(),"Exceptions here require a reconciliation task.");ExceptionRecord e=new ExceptionRecord();e.setId(id());e.setTaskId(t.getId());e.setReason(text(input.getReason(),"Exception reason"));e.setDescription(t.getComment());e.setAmount(t.getDifference());e.setStatus("OPEN");e.setCreatedBy(a.getUsername());p.getExceptions().add(e);t.setStatus("BLOCKED");String role=e.getAmount().abs().compareTo(s.getRules().getReconciliationThreshold())>0?"FinanceManager":"SeniorAccountant";queue(s,p,e.getId(),"EXCEPTION","Investigate "+t.getName(),role,owner(p,role),t.getDueDate());}
        else {check("SUBMIT".equals(decision),"Choose Submit or Create exception.");check(!t.isReconciliation()||t.getDifference().signum()==0,"An unreconciled difference requires an exception.");t.setStatus("SUBMITTED");queue(s,p,t.getId(),"TASK_REVIEW","Review "+t.getName(),t.getReviewerRole(),owner(p,t.getReviewerRole()),t.getDueDate());}
        break;
      }
      case "TASK_REVIEW": {editable(p);CloseTask t=task(p,w.getRecordId());check(!a.getUsername().equals(t.getSubmittedBy()),"A submitter cannot approve their own work.");check("SUBMITTED".equals(t.getStatus()),"Task is no longer awaiting review.");check("APPROVE".equals(decision)||"RETURN".equals(decision),"Choose Approve or Return.");if("RETURN".equals(decision))text(input.getComment(),"Return reason");t.setReviewedBy(a.getUsername());if("APPROVE".equals(decision))t.setStatus("APPROVED");else {check("RETURN".equals(decision),"Choose Approve or Return.");t.setComment(text(input.getComment(),"Return reason"));t.setStatus("RETURNED");queue(s,p,t.getId(),"TASK_EXECUTE",t.getName()+" (returned)",t.getOwnerRole(),t.getOwnerUsername(),t.getDueDate());}break;}
      case "EXCEPTION": {editable(p);check("RESOLVE".equals(decision),"Choose Resolve.");ExceptionRecord e=exception(p,w.getRecordId());e.setResolution(text(input.getResolution(),"Resolution"));e.setStatus("RESOLVED");e.setResolvedBy(a.getUsername());CloseTask t=task(p,e.getTaskId());t.setStatus("RETURNED");queue(s,p,t.getId(),"TASK_EXECUTE",t.getName()+" (reconcile after investigation)",t.getOwnerRole(),t.getOwnerUsername(),t.getDueDate());break;}
      case "JOURNAL_APPROVAL": {editable(p);Journal j=journal(p,w.getRecordId());check("PENDING".equals(j.getStatus()),"Journal is not pending approval.");check(!j.getCreatedBy().equals(a.getUsername()),"You cannot approve your own journal.");check(!j.getApprovals().contains(a.getUsername()),"Each journal approval stage needs a different person.");check(j.getRoute().get(j.getStage()).equals(w.getRole()),"Approval route changed. Refresh.");if("APPROVE".equals(decision)){j.getApprovals().add(a.getUsername());j.setStage(j.getStage()+1);if(j.getStage()==j.getRoute().size())j.setStatus("APPROVED");else queueJournal(s,p,j);}else{check("REJECT".equals(decision),"Choose Approve or Reject.");text(input.getComment(),"Rejection reason");j.setStatus("REJECTED");notice(s,p,j.getCreatedBy(),"Journal rejected: "+j.getDescription()+" — "+input.getComment());}break;}
      case "CLOSE_CONTROLLER": case "CLOSE_CFO": {String expected="CLOSE_CONTROLLER".equals(w.getKind())?"CONTROLLER_REVIEW":"CFO_REVIEW";check(expected.equals(p.getStatus()),"Period is not at this approval stage.");check(!a.getUsername().equals(p.getManager()),"Final approvers must be different from the requesting manager.");if("CLOSE_CFO".equals(w.getKind()))check(!a.getUsername().equals(p.getController()),"CFO and controller approvals require different people.");if("APPROVE".equals(decision)){check(blockers(p).isEmpty(),"Close blocked: "+String.join("; ",blockers(p)));if("CLOSE_CONTROLLER".equals(w.getKind())){p.setStatus("CFO_REVIEW");queue(s,p,p.getId(),"CLOSE_CFO","Final close approval","CFO",p.getCfo(),p.getTargetDate());}else {p.setStatus("CLOSED");for(WorkItem other:s.getWork())if(other.getPeriodId().equals(p.getId())&&!other.getId().equals(w.getId())&&"PENDING".equals(other.getStatus()))other.setStatus("CANCELLED");notice(s,p,p.getManager(),p.getLabel()+" — Close complete");}}else {check("RETURN".equals(decision),"Choose Approve or Return.");text(input.getComment(),"Return reason");p.setStatus("OPEN");}break;}
      case "ESCALATION": {check("ACKNOWLEDGE".equals(decision),"Choose Acknowledge.");text(input.getComment(),"Escalation response");break;}
      default: throw new IllegalArgumentException("Unsupported work item type.");
    }
    w.setStatus("DONE");audit(s,p,w.getRecordId(),a,w.getKind()+"_"+decision, input.getComment()==null?"":input.getComment());
  }
  public static Journal createJournal(State s,String periodId,JournalInput in,Actor a) {
    a.require("Accountant","SeniorAccountant","FinanceManager");Period p=period(s,periodId);editable(p);money(in.getAmount());check(in.getAmount().signum()>0,"Journal amount must be positive.");check(!text(in.getDebitAccount(),"Debit account").equals(text(in.getCreditAccount(),"Credit account")),"Debit and credit accounts must differ.");
    if(in.isAccrual()){LocalDate date=LocalDate.parse(text(in.getReversalDate(),"Reversal date"));check(date.isAfter(LocalDate.parse(p.getEndDate())),"Reversal must be after the accrual period end.");}
    Journal j=new Journal();j.setId(id());j.setDescription(text(in.getDescription(),"Description"));j.setReason(text(in.getReason(),"Reason"));j.setCurrency(p.getCurrency());j.setAmount(in.getAmount());j.setStatus("PENDING");j.setCreatedBy(a.getUsername());
    JournalLine debit=new JournalLine();debit.setAccount(in.getDebitAccount());debit.setDebit(in.getAmount());JournalLine credit=new JournalLine();credit.setAccount(in.getCreditAccount());credit.setCredit(in.getAmount());j.getLines().add(debit);j.getLines().add(credit);
    j.getRoute().add("SeniorAccountant");if(j.getAmount().compareTo(s.getRules().getManagerJournalThreshold())>0)j.getRoute().add("FinanceManager");if(j.getAmount().compareTo(s.getRules().getControllerJournalThreshold())>0)j.getRoute().add("FinancialController");
    p.getJournals().add(j);queueJournal(s,p,j);audit(s,p,j.getId(),a,"JOURNAL_CREATED",j.getDescription()+" "+j.getAmount()+" "+p.getCurrency());
    if(in.isAccrual()){Accrual accrual=new Accrual();accrual.setId(id());accrual.setJournalId(j.getId());accrual.setDescription(j.getDescription());accrual.setAmount(j.getAmount());accrual.setReversalDate(in.getReversalDate());accrual.setStatus("SCHEDULED");p.getAccruals().add(accrual);}
    return j;
  }
  private static void queueJournal(State s,Period p,Journal j){String role=j.getRoute().get(j.getStage());queue(s,p,j.getId(),"JOURNAL_APPROVAL","Approve journal: "+j.getDescription(),role,owner(p,role),p.getTargetDate());}
  public static void cancelJournal(State s,String periodId,String journalId,Actor a){Period p=period(s,periodId);editable(p);Journal j=journal(p,journalId);check(j.getCreatedBy().equals(a.getUsername())||a.has("FinanceManager"),"Only the creator or finance manager can cancel a journal.");check("REJECTED".equals(j.getStatus()),"Only a rejected journal can be cancelled. Create a replacement if needed.");j.setStatus("CANCELLED");for(Accrual accrual:p.getAccruals())if(journalId.equals(accrual.getJournalId()))accrual.setStatus("CANCELLED");audit(s,p,journalId,a,"JOURNAL_CANCELLED",j.getDescription());}
  public static void markPosted(State s,String periodId,String journalId,String reference,Actor a){a.require("FinanceManager","FinancialController");Period p=period(s,periodId);Journal j=journal(p,journalId);check("APPROVED".equals(j.getStatus()),"Only an approved journal may be recorded as posted.");j.setPostingReference(text(reference,"ERP posting reference"));j.setStatus("POSTED");audit(s,p,journalId,a,"POSTING_RECORDED",reference);}
  public static void assign(State s,String periodId,String taskId,String username,String due,Actor a){a.require("FinanceManager");Period p=period(s,periodId);editable(p);CloseTask t=task(p,taskId);check(Set.of("PENDING","RETURNED").contains(t.getStatus()),"Reassign only pending or returned tasks.");t.setOwnerUsername(text(username,"Owner username"));t.setDueDate(LocalDate.parse(text(due,"Due date")).toString());t.setDueOffset((int)java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(p.getTargetDate()),LocalDate.parse(due)));t.setEscalated(false);t.setLastNoticeDate(null);for(WorkItem w:s.getWork())if(w.getRecordId().equals(taskId)&&"TASK_EXECUTE".equals(w.getKind())&&"PENDING".equals(w.getStatus())){w.setOwnerUsername(username);w.setDueDate(due);}audit(s,p,taskId,a,"TASK_REASSIGNED",username+" due "+due);}
  public static void saveRules(State s,Rules r,Actor a){a.require("SystemAdministrator");check(money(r.getManagerJournalThreshold()).signum()>=0,"Manager threshold must be nonnegative.");check(money(r.getControllerJournalThreshold()).compareTo(r.getManagerJournalThreshold())>=0,"Controller threshold must be at least the manager threshold.");check(money(r.getReconciliationThreshold()).signum()>=0,"Reconciliation threshold must be nonnegative.");check(r.getEscalationDays()>=1&&r.getEscalationDays()<=30,"Escalation days must be 1–30.");check(r.getReminderDays()>=0&&r.getReminderDays()<=30,"Reminder days must be 0–30.");s.setRules(r);audit(s,null,null,a,"RULES_UPDATED","New journal requests use the new thresholds. Existing approval routes are retained.");}
  public static void saveTemplate(State s,Template in,Actor a){a.require("SystemAdministrator");text(in.getName(),"Task name");text(in.getDepartment(),"Department");check(ROLES.contains(in.getOwnerRole())&&ROLES.contains(in.getReviewerRole()),"Select valid roles.");check(in.getDueOffset()>=-31&&in.getDueOffset()<=31,"Due offset must be between -31 and 31 calendar days.");if(in.getId()==null)in.setId(id());s.getTemplates().removeIf(t->t.getId().equals(in.getId()));s.getTemplates().add(in);audit(s,null,in.getId(),a,"TEMPLATE_SAVED",in.getName());}
  public static void addEntity(State s,String name,String currency,Actor a){a.require("SystemAdministrator");check(currency!=null&&currency.matches("[A-Z]{3}"),"Use a three-letter currency code.");check(s.getEntities().stream().noneMatch(e->e.getName().equalsIgnoreCase(name)),"Entity already exists.");Entity e=new Entity();e.setId(id());e.setName(text(name,"Entity name"));e.setCurrency(currency);s.getEntities().add(e);audit(s,null,e.getId(),a,"ENTITY_CREATED",name+" "+currency);}
  public static void addAttachment(State s,String periodId,Attachment f,Actor a){Period p=period(s,periodId);editable(p);check(f.getBase64()!=null&&f.getBase64().length()<=2800000,"File must be at most 2 MB.");boolean allowed=a.has("FinanceManager");for(CloseTask t:p.getTasks())if(t.getId().equals(f.getRecordId()))allowed=allowed||(a.has(t.getOwnerRole())&&(t.getOwnerUsername()==null||t.getOwnerUsername().isBlank()||t.getOwnerUsername().equals(a.getUsername())));for(Journal j:p.getJournals())if(j.getId().equals(f.getRecordId()))allowed=allowed||j.getCreatedBy().equals(a.getUsername());for(WorkItem w:s.getWork())if(w.getPeriodId().equals(periodId)&&w.getRecordId().equals(f.getRecordId())&&"PENDING".equals(w.getStatus())&&canWork(w,a))allowed=true;check(allowed,"You cannot attach evidence to this record.");check(p.getAttachments().stream().filter(x->x.getRecordId().equals(f.getRecordId())).count()<10,"Maximum ten evidence files per record.");f.setId(id());f.setFilename(text(f.getFilename(),"Filename"));f.setUploadedBy(a.getUsername());f.setUploadedAt(now());p.getAttachments().add(f);audit(s,p,f.getRecordId(),a,"EVIDENCE_UPLOADED",f.getFilename());}
  public static void deadlines(State s,LocalDate date){Actor system=new Actor("SYSTEM",Set.of());for(Period p:s.getPeriods()) {
    if("CLOSED".equals(p.getStatus()))continue;
    for(CloseTask t:p.getTasks())if(!"APPROVED".equals(t.getStatus())){LocalDate due=LocalDate.parse(t.getDueDate());String recipient=t.getOwnerUsername()==null||t.getOwnerUsername().isBlank()?t.getOwnerRole():t.getOwnerUsername();
      if(!date.toString().equals(t.getLastNoticeDate())&&(date.isAfter(due)||date.equals(due.minusDays(s.getRules().getReminderDays())))){notice(s,p,recipient,t.getName()+ (date.isAfter(due)?" is overdue":" is due on "+due));t.setLastNoticeDate(date.toString());}
      if(!t.isEscalated()&&!date.isBefore(due.plusDays(s.getRules().getEscalationDays()))){t.setEscalated(true);queue(s,p,t.getId(),"ESCALATION","Overdue: "+t.getName(),"FinanceManager",p.getManager(),date.toString());audit(s,p,t.getId(),system,"TASK_ESCALATED","Overdue by "+s.getRules().getEscalationDays()+" days");}
    }
  }
  // Reverse posted accruals into an OPEN period for the same entity. Never claim ERP posting.
  for(Period source:s.getPeriods())for(Accrual accrual:source.getAccruals())if("SCHEDULED".equals(accrual.getStatus())&&!LocalDate.parse(accrual.getReversalDate()).isAfter(date)){
    Journal original=journal(source,accrual.getJournalId());if(!"POSTED".equals(original.getStatus()))continue;
    LocalDate reversalDate=LocalDate.parse(accrual.getReversalDate());Period destination=s.getPeriods().stream().filter(p->p.getEntityId().equals(source.getEntityId())&&p.getYear()==reversalDate.getYear()&&p.getMonth()==reversalDate.getMonthValue()&&"OPEN".equals(p.getStatus())).findFirst().orElse(null);
    if(destination==null)continue;
    Journal reversal=new Journal();reversal.setId(id());reversal.setDescription("Reversal: "+original.getDescription());reversal.setReason("Scheduled reversal of "+original.getId());reversal.setCurrency(destination.getCurrency());reversal.setAmount(original.getAmount());reversal.setStatus("PENDING");reversal.setCreatedBy("SYSTEM");for(JournalLine line:original.getLines()){JournalLine inverse=new JournalLine();inverse.setAccount(line.getAccount());inverse.setDebit(line.getCredit());inverse.setCredit(line.getDebit());reversal.getLines().add(inverse);}reversal.getRoute().add("SeniorAccountant");if(reversal.getAmount().compareTo(s.getRules().getManagerJournalThreshold())>0)reversal.getRoute().add("FinanceManager");if(reversal.getAmount().compareTo(s.getRules().getControllerJournalThreshold())>0)reversal.getRoute().add("FinancialController");destination.getJournals().add(reversal);queueJournal(s,destination,reversal);accrual.setReversalJournalId(reversal.getId());accrual.setStatus("REVERSAL_REQUESTED");audit(s,destination,reversal.getId(),system,"REVERSAL_REQUESTED",original.getId());
  }}
  public static List<WorkItem> myWork(State s,Actor a){return s.getWork().stream().filter(w->"PENDING".equals(w.getStatus())&&canWork(w,a)).collect(Collectors.toList());}
}
