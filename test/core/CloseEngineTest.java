import finance.close.management.core.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** Executable regression checks; no Ivy runtime or external accounting system required. */
public class CloseEngineTest {
 static Actor manager=new Actor("manager",Set.of("FinanceManager"));
 static Actor accountant=new Actor("accountant",Set.of("Accountant"));
 static Actor senior=new Actor("senior",Set.of("SeniorAccountant"));
 static Actor controller=new Actor("controller",Set.of("FinancialController"));
 static Actor cfo=new Actor("cfo",Set.of("CFO"));
 static Actor admin=new Actor("admin",Set.of("SystemAdministrator"));
 static int checks;
 static void ok(boolean condition,String label){checks++;if(!condition)throw new AssertionError(label);}
 static void rejects(Runnable action,String label){checks++;try{action.run();}catch(IllegalArgumentException e){return;}throw new AssertionError("Expected rejection: "+label);}
 static PeriodInput periodInput(int month){PeriodInput i=new PeriodInput();i.setEntityId("abc-manufacturing");i.setYear(2026);i.setMonth(month);i.setTargetDate(LocalDate.of(2026,month,1).plusMonths(1).plusDays(4).toString());i.setManager("manager");i.setController("controller");i.setCfo("cfo");return i;}
 static WorkInput decision(String d){WorkInput i=new WorkInput();i.setDecision(d);i.setComment("Evidence reviewed and verified");i.setAccount("Operating account");i.setOpeningBalance(BigDecimal.ZERO);i.setBankBalance(new BigDecimal("100000"));i.setErpBalance(new BigDecimal("100000"));return i;}
 static WorkItem pending(State s,String kind,String record){return s.getWork().stream().filter(w->"PENDING".equals(w.getStatus())&&kind.equals(w.getKind())&&(record==null||record.equals(w.getRecordId()))).findFirst().orElseThrow();}
 static JournalInput journalInput(String amount){JournalInput i=new JournalInput();i.setDescription("Electricity accrual");i.setReason("September invoice not received");i.setDebitAccount("Utilities Expense");i.setCreditAccount("Accrued Expenses");i.setAmount(new BigDecimal(amount));return i;}
 static void approveJournal(State s,Journal j){for(Actor a:List.of(senior,manager,controller))if(j.getRoute().stream().anyMatch(a::has))CloseEngine.complete(s,pending(s,"JOURNAL_APPROVAL",j.getId()).getId(),decision("APPROVE"),a);}
 public static void main(String[] args){
  State edits=CloseEngine.initial();Period edited=CloseEngine.create(edits,periodInput(8),manager);
  String taskId=edited.getTasks().get(0).getId();int workCount=edits.getWork().size();
  PeriodInput change=periodInput(9);change.setManager("new-manager");
  rejects(()->CloseEngine.editPeriod(edits,edited.getId(),change,accountant),"editing requires manager");
  CloseEngine.editPeriod(edits,edited.getId(),change,manager);
  ok(edited.getMonth()==9&&"2026-09-30".equals(edited.getEndDate()),"month dates updated");
  ok(edited.getTasks().get(0).getId().equals(taskId)&&edits.getWork().size()==workCount,"edit preserves generated tasks and workflow items");
  ok(edits.getWork().get(0).getDueDate().equals(edited.getTasks().get(0).getDueDate()),"workflow deadline synchronized");
  ok(edits.getAudit().stream().anyMatch(a->"PERIOD_UPDATED".equals(a.getAction())),"edit audited");
  CloseEngine.create(edits,periodInput(10),manager);
  rejects(()->CloseEngine.editPeriod(edits,edited.getId(),periodInput(10),manager),"duplicate edit blocked");
  CloseEngine.createJournal(edits,edited.getId(),journalInput("100"),accountant);
  rejects(()->CloseEngine.editPeriod(edits,edited.getId(),periodInput(11),manager),"financial records protect month identity");
  change.setTargetDate("2026-10-10");CloseEngine.editPeriod(edits,edited.getId(),change,manager);
  ok(edited.getJournals().size()==1,"target edit retains financial records");
  edited.setStatus("CLOSED");rejects(()->CloseEngine.editPeriod(edits,edited.getId(),change,manager),"closed month locked");
  State s=CloseEngine.initial();ok(s.getTemplates().size()==42,"42 starter templates");
  rejects(()->CloseEngine.create(s,periodInput(9),accountant),"period creation role");
  Period p=CloseEngine.create(s,periodInput(9),manager);ok(p.getTasks().size()==42,"42 generated tasks");ok(s.getWork().size()==42,"42 execution work items");
  rejects(()->CloseEngine.create(s,periodInput(9),manager),"duplicate entity period");
  rejects(()->CloseEngine.requestClose(s,p.getId(),manager),"incomplete tasks block closure");
  CloseTask bank=p.getTasks().stream().filter(t->t.getName().equals("Bank reconciliation")).findFirst().orElseThrow();
  WorkItem bw=pending(s,"TASK_EXECUTE",bank.getId());
  WorkInput discrepancy=decision("SUBMIT");discrepancy.setBankBalance(new BigDecimal("175000"));
  rejects(()->CloseEngine.complete(s,bw.getId(),discrepancy,accountant),"difference cannot submit");
  ok("PENDING".equals(bank.getStatus())&&bank.getSubmittedBy()==null,"failed reconciliation leaves task pending");
  discrepancy.setDecision("EXCEPTION");discrepancy.setReason("Missing transaction");CloseEngine.complete(s,bw.getId(),discrepancy,accountant);
  ok(p.getOpenExceptionCount()==1&&"BLOCKED".equals(bank.getStatus()),"discrepancy creates exception");
  WorkItem ew=pending(s,"EXCEPTION",null);ok(ew.getRole().equals("FinanceManager"),"75000 exceeds reconciliation limit");
  rejects(()->CloseEngine.complete(s,ew.getId(),decision("RESOLVE"),senior),"exception role protected");
  WorkInput resolution=decision("RESOLVE");resolution.setResolution("Missing payment recorded with supporting statement");CloseEngine.complete(s,ew.getId(),resolution,manager);
  ok(p.getOpenExceptionCount()==0&&"RETURNED".equals(bank.getStatus()),"resolution requires resubmission");
  CloseEngine.complete(s,pending(s,"TASK_EXECUTE",bank.getId()).getId(),decision("SUBMIT"),accountant);
  Actor multi=new Actor("accountant",Set.of("Accountant","SeniorAccountant"));
  WorkItem review=pending(s,"TASK_REVIEW",bank.getId());rejects(()->CloseEngine.complete(s,review.getId(),decision("APPROVE"),multi),"self review protected");
  CloseEngine.complete(s,review.getId(),decision("APPROVE"),senior);
  for(CloseTask task:p.getTasks())if(!"APPROVED".equals(task.getStatus())){
   WorkItem w=pending(s,"TASK_EXECUTE",task.getId());CloseEngine.complete(s,w.getId(),decision("SUBMIT"),accountant);
   CloseEngine.complete(s,pending(s,"TASK_REVIEW",task.getId()).getId(),decision("APPROVE"),senior);
  }
  ok(p.getApprovedCount()==42&&p.getCompletion()==100,"all tasks independently approved");
  Journal j=CloseEngine.createJournal(s,p.getId(),journalInput("350000"),accountant);ok(j.getRoute().equals(List.of("SeniorAccountant","FinanceManager")),"350000 approval route");
  ok(j.getLines().get(0).getDebit().equals(j.getLines().get(1).getCredit()),"journal balanced");
  rejects(()->CloseEngine.complete(s,pending(s,"JOURNAL_APPROVAL",j.getId()).getId(),decision("APPROVE"),multi),"own journal protected");
  rejects(()->CloseEngine.requestClose(s,p.getId(),manager),"pending journals block close");approveJournal(s,j);
  ok("APPROVED".equals(j.getStatus()),"journal approved");
  rejects(()->CloseEngine.createJournal(s,p.getId(),journalInput("0"),accountant),"zero journal amount");
  Journal boundary=CloseEngine.createJournal(s,p.getId(),journalInput("100000"),accountant);ok(boundary.getRoute().equals(List.of("SeniorAccountant")),"threshold is strictly above");approveJournal(s,boundary);
  JournalInput ai=journalInput("600000");ai.setAccrual(true);ai.setReversalDate("2026-10-01");Journal accrual=CloseEngine.createJournal(s,p.getId(),ai,accountant);
  ok(accrual.getRoute().size()==3,"high value controller approval");approveJournal(s,accrual);CloseEngine.markPosted(s,p.getId(),accrual.getId(),"ERP-001",manager);
  Journal rejected=CloseEngine.createJournal(s,p.getId(),journalInput("50"),accountant);CloseEngine.complete(s,pending(s,"JOURNAL_APPROVAL",rejected.getId()).getId(),decision("REJECT"),senior);
  ok(!CloseEngine.blockers(p).isEmpty(),"rejected journal blocks until cancelled");CloseEngine.cancelJournal(s,p.getId(),rejected.getId(),accountant);
  ok(CloseEngine.blockers(p).isEmpty(),"close ready");
  CloseEngine.requestClose(s,p.getId(),manager);ok("CONTROLLER_REVIEW".equals(p.getStatus()),"manager starts final approvals");
  rejects(()->CloseEngine.createJournal(s,p.getId(),journalInput("20"),accountant),"approval lock");
  CloseEngine.complete(s,pending(s,"CLOSE_CONTROLLER",p.getId()).getId(),decision("APPROVE"),controller);
  CloseEngine.complete(s,pending(s,"CLOSE_CFO",p.getId()).getId(),decision("APPROVE"),cfo);ok("CLOSED".equals(p.getStatus()),"final close complete");
  rejects(()->CloseEngine.assign(s,p.getId(),bank.getId(),"accountant","2026-10-06",manager),"closed period immutable");
  PeriodInput next=periodInput(10);next.setPreviousPeriodId(p.getId());Period october=CloseEngine.create(s,next,manager);
  ok(october.getTasks().size()==42&&october.getApprovedCount()==0,"previous-month definitions copied fresh");ok(october.getExceptions().isEmpty()&&october.getAttachments().isEmpty(),"no old balances evidence exceptions copied");
  CloseEngine.deadlines(s,LocalDate.of(2026,10,1));ok(october.getJournals().size()==1,"posted accrual reversal request created");
  Journal reversal=october.getJournals().get(0);ok(reversal.getLines().get(0).getCredit().equals(accrual.getAmount()),"reversal swaps debit credit");
  CloseEngine.deadlines(s,LocalDate.of(2026,10,1));ok(october.getJournals().size()==1,"reversal idempotent");
  LocalDate overdue=LocalDate.of(2026,11,8);CloseEngine.deadlines(s,overdue);long escalations=s.getWork().stream().filter(w->w.getKind().equals("ESCALATION")).count();int notices=s.getNotifications().size();CloseEngine.deadlines(s,overdue);
  ok(escalations==42,"overdue escalations generated");ok(notices==s.getNotifications().size(),"same-day reminders deduplicated");ok(escalations==s.getWork().stream().filter(w->w.getKind().equals("ESCALATION")).count(),"escalations deduplicated");
  Rules rules=new Rules();rules.setManagerJournalThreshold(new BigDecimal("10"));rules.setControllerJournalThreshold(new BigDecimal("20"));rules.setReconciliationThreshold(new BigDecimal("5"));rules.setEscalationDays(2);rules.setReminderDays(1);
  rejects(()->CloseEngine.saveRules(s,rules,accountant),"config admin role");CloseEngine.saveRules(s,rules,admin);ok(j.getRoute().size()==2,"existing journal route retained");
  Journal small=CloseEngine.createJournal(s,october.getId(),journalInput("25"),accountant);ok(small.getRoute().size()==3,"new routes use configured rules");
  ok(!s.getAudit().isEmpty(),"audit trail retained");
  System.out.println("PASS: "+checks+" business-rule checks");
 }
}
