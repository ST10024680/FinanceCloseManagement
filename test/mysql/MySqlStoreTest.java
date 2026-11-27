import finance.close.management.core.*;
import java.sql.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;

/** Integration checks against an EMPTY, separately provisioned finance_close_test database. */
public class MySqlStoreTest {
  static int checks;
  static Actor manager=new Actor("manager",Set.of("FinanceManager"));
  static Actor accountant=new Actor("accountant",Set.of("Accountant"));
  static Actor admin=new Actor("admin",Set.of("SystemAdministrator"));
  static void ok(boolean condition,String message){checks++;if(!condition)throw new AssertionError(message);}
  static String setting(String key,String fallback){return System.getenv().getOrDefault(key,fallback);}
  static Connection connection() throws SQLException {
    String url=setting("FINANCE_TEST_URL","jdbc:mysql://localhost:3306/finance_close_test");
    if(!url.matches("jdbc:mysql://[^/]+/finance_close_test(\\?.*)?"))throw new IllegalArgumentException("Use a separate finance_close_test database.");
    return DriverManager.getConnection(url,setting("FINANCE_TEST_USER","root"),setting("FINANCE_TEST_PASSWORD",""));
  }
  static MySqlCloseStore store(){return new MySqlCloseStore(MySqlStoreTest::connection);}
  static PeriodInput input(){PeriodInput i=new PeriodInput();i.setEntityId("abc-manufacturing");i.setYear(2026);i.setMonth(9);i.setTargetDate("2026-10-05");i.setManager("manager");i.setController("controller");i.setCfo("cfo");return i;}
  public static void main(String[] args) throws Exception {
    Class.forName("com.mysql.cj.jdbc.Driver");
    try(Connection c=connection();Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT COUNT(*) FROM close_period")){
      if(!r.next()||r.getInt(1)!=0)throw new IllegalStateException("Integration test requires a freshly installed, empty test schema.");
    }
    MySqlCloseStore first=store();State seeded=first.read();
    ok(seeded.getTemplates().size()==42,"reads the 42 existing SQL templates");
    ok(store().read().getEntities().size()==seeded.getEntities().size(),"defaults persist across store instances");
    State legacy=CloseEngine.initial();Period legacyPeriod=CloseEngine.create(legacy,input(),manager);
    legacy.getWork().get(0).setNativeTaskId(12345);
    first.importLegacy(legacy);
    String periodId=legacyPeriod.getId();State loaded=store().read();Period p=CloseEngine.period(loaded,periodId);
    ok(p.getTasks().size()==42&&loaded.getWork().size()==42,"period tasks and work records reload");
    ok(loaded.getWork().stream().anyMatch(w->w.getNativeTaskId()==12345),"migration preserves native task references");
    try{first.importLegacy(CloseEngine.initial());throw new AssertionError("migration overwrote data");}catch(IllegalStateException expected){checks++;}
    loaded.getEntities().get(0).setName("Detached mutation");
    ok(!store().read().getEntities().get(0).getName().equals("Detached mutation"),"reads are detached");
    String originalName=p.getTasks().get(0).getName();
    try{first.update(s->{CloseEngine.period(s,periodId).getTasks().get(0).setName("Failed change");throw new IllegalArgumentException("deliberate rollback");});throw new AssertionError("failure swallowed");}catch(IllegalArgumentException expected){checks++;}
    ok(CloseEngine.period(store().read(),periodId).getTasks().get(0).getName().equals(originalName),"domain failure rolls back");
    JournalInput journal=new JournalInput();journal.setDescription("Electricity accrual");journal.setReason("Invoice pending");journal.setDebitAccount("Utilities");journal.setCreditAccount("Accruals");journal.setAmount(new BigDecimal("350000.12"));journal.setAccrual(true);journal.setReversalDate("2026-10-01");
    String journalId=first.update(s->CloseEngine.createJournal(s,periodId,journal,accountant).getId());
    Journal j=CloseEngine.journal(CloseEngine.period(store().read(),periodId),journalId);
    ok(j.getLines().size()==2&&j.getLines().get(0).getDebit().compareTo(new BigDecimal("350000.12"))==0,"journal lines retain exact amounts");
    ok(j.getRoute().equals(List.of("SeniorAccountant","FinanceManager")),"journal approval route persists");
    ok(CloseEngine.period(store().read(),periodId).getAccruals().size()==1,"accrual schedule persists");
    CloseTask bank=p.getTasks().stream().filter(t->t.getName().equals("Bank reconciliation")).findFirst().orElseThrow();
    WorkInput difference=new WorkInput();difference.setDecision("EXCEPTION");difference.setReason("Missing transaction");difference.setComment("Investigate missing receipt");difference.setAccount("Operating account");difference.setOpeningBalance(BigDecimal.ZERO);difference.setBankBalance(new BigDecimal("175000"));difference.setErpBalance(new BigDecimal("100000"));
    first.update(s->{WorkItem w=s.getWork().stream().filter(x->x.getRecordId().equals(bank.getId())&&x.getKind().equals("TASK_EXECUTE")).findFirst().orElseThrow();CloseEngine.complete(s,w.getId(),difference,accountant);return null;});
    ok(CloseEngine.period(store().read(),periodId).getOpenExceptionCount()==1,"exception persists and blocks closure");
    byte[] evidence={0,1,2,3,(byte)255,10,13};Attachment file=new Attachment();file.setRecordId(bank.getId());file.setFilename("Bank evidence — September.txt");file.setMediaType("text/plain");file.setBase64(Base64.getEncoder().encodeToString(evidence));
    first.update(s->{CloseEngine.addAttachment(s,periodId,file,manager);return null;});
    Attachment restored=CloseEngine.period(store().read(),periodId).getAttachments().get(0);
    ok(Arrays.equals(evidence,Base64.getDecoder().decode(restored.getBase64())),"binary evidence survives reload");
    ok(restored.getFilename().equals(file.getFilename()),"UTF-8 filename survives reload");
    try(Connection c=connection();Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT content FROM attachment")){r.next();ok(Arrays.equals(evidence,r.getBytes(1)),"evidence stored as raw BLOB");}
    first.update(s->{Rules rules=s.getRules();rules.setManagerJournalThreshold(new BigDecimal("250000"));CloseEngine.saveRules(s,rules,admin);return null;});
    ok(store().read().getRules().getManagerJournalThreshold().compareTo(new BigDecimal("250000"))==0,"configuration persists");
    ok(store().read().getAudit().stream().anyMatch(a->a.getPeriodId()==null),"configuration audit without period persists");
    ok(!store().read().getNotifications().isEmpty(),"notifications persist");
    try{first.update(s->{Period duplicate=new Period();duplicate.setId("duplicate-test");duplicate.setEntityId(p.getEntityId());duplicate.setYear(p.getYear());duplicate.setMonth(p.getMonth());duplicate.setCompany(p.getCompany());duplicate.setCurrency(p.getCurrency());duplicate.setStartDate(p.getStartDate());duplicate.setEndDate(p.getEndDate());duplicate.setManager(p.getManager());duplicate.setController(p.getController());duplicate.setCfo(p.getCfo());duplicate.setCreatedBy("manager");duplicate.setCreatedAt(CloseEngine.now());duplicate.setStatus("OPEN");duplicate.setTargetDate(p.getTargetDate());s.getPeriods().add(duplicate);return null;});throw new AssertionError("duplicate database key accepted");}catch(IllegalStateException expected){checks++;}
    ok(store().read().getPeriods().size()==1&&CloseEngine.period(store().read(),periodId).getAttachments().size()==1,"SQL constraint failure rolls back entire aggregate including evidence");
    ExecutorService workers=Executors.newFixedThreadPool(2);
    try{
      Future<?> a=workers.submit(()->store().update(s->{CloseEngine.addEntity(s,"Concurrent A","ZAR",admin);return null;}));
      Future<?> b=workers.submit(()->store().update(s->{CloseEngine.addEntity(s,"Concurrent B","USD",admin);return null;}));
      a.get(30,TimeUnit.SECONDS);b.get(30,TimeUnit.SECONDS);
    }finally{workers.shutdownNow();}
    ok(store().read().getEntities().stream().filter(e->e.getName().startsWith("Concurrent ")).count()==2,"independent connections do not lose concurrent updates");
    try(Connection c=connection();Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT total_tasks,open_exceptions,pending_journal_amount FROM v_period_dashboard")){r.next();ok(r.getInt(1)==42&&r.getInt(2)==1&&r.getBigDecimal(3).compareTo(new BigDecimal("350000.12"))==0,"SQL dashboard matches business records");}
    // Direct relational edits must be visible to the application without a JSON copy.
    try(Connection c=connection();PreparedStatement q=c.prepareStatement("UPDATE close_task SET comment=? WHERE id=?")){q.setString(1,"Changed in Workbench");q.setString(2,bank.getId());q.executeUpdate();}
    ok(CloseEngine.task(CloseEngine.period(store().read(),periodId),bank.getId()).getComment().equals("Changed in Workbench"),"reads actual SQL columns");
    String[] auditStamp=new String[1];String[] approvalStamp=new String[1];
    WorkInput approve=new WorkInput();approve.setDecision("APPROVE");approve.setComment("Verified accrual estimate");
    first.update(s->{WorkItem w=s.getWork().stream().filter(x->x.getRecordId().equals(journalId)&&x.getKind().equals("JOURNAL_APPROVAL")&&x.getStatus().equals("PENDING")).findFirst().orElseThrow();CloseEngine.complete(s,w.getId(),approve,new Actor("senior",Set.of("SeniorAccountant")));return null;});
    first.update(s->{WorkItem w=s.getWork().stream().filter(x->x.getRecordId().equals(journalId)&&x.getKind().equals("JOURNAL_APPROVAL")&&x.getStatus().equals("PENDING")).findFirst().orElseThrow();CloseEngine.complete(s,w.getId(),approve,manager);return null;});
    ok(CloseEngine.journal(CloseEngine.period(store().read(),periodId),journalId).getApprovals().equals(List.of("senior","manager")),"journal approvals retain stage order");
    try(Connection c=connection();Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT COUNT(*) FROM journal_approval")){r.next();ok(r.getInt(1)==2,"approvals have separate relational rows");}
    try(Connection c=connection();Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT approved_at FROM journal_approval ORDER BY stage_no LIMIT 1")){r.next();approvalStamp[0]=r.getString(1);}
    try(Connection c=connection();Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT created_at FROM audit_log ORDER BY created_at,id LIMIT 1")){r.next();auditStamp[0]=r.getString(1);}
    first.update(s->{CloseEngine.markPosted(s,periodId,journalId,"ERP-TEST-001",manager);return null;});
    first.update(s->{PeriodInput next=input();next.setMonth(10);next.setTargetDate("2026-11-05");CloseEngine.create(s,next,manager);CloseEngine.deadlines(s,java.time.LocalDate.of(2026,10,1));return null;});
    Period october=store().read().getPeriods().stream().filter(x->x.getMonth()==10).findFirst().orElseThrow();
    ok(october.getJournals().size()==1&&CloseEngine.period(store().read(),periodId).getAccruals().get(0).getReversalJournalId().equals(october.getJournals().get(0).getId()),"cross-period reversal foreign key persists");
    try(Connection c=connection();Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT approved_at FROM journal_approval ORDER BY stage_no LIMIT 1")){r.next();ok(approvalStamp[0].equals(r.getString(1)),"approval timestamps survive unrelated saves");}
    try(Connection c=connection();Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT created_at FROM audit_log ORDER BY created_at,id LIMIT 1")){r.next();ok(auditStamp[0].equals(r.getString(1)),"original audit timestamp is preserved");}
    first.update(s->{s.getAudit().get(0).setDetail("tampered");return null;});
    ok(store().read().getAudit().stream().noneMatch(a->"tampered".equals(a.getDetail())),"existing audit rows are append-only");
    try(Connection c=connection();Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name LIKE 'fc_%'")){r.next();ok(r.getInt(1)==0,"no fc_* tables required");}
    System.out.println("PASS: "+checks+" MySQL integration checks");
  }
}
