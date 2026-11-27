package finance.close.management.core;

import java.time.*;
import java.util.*;
import java.util.function.Consumer;
import ch.ivyteam.ivy.environment.Ivy;
import ch.ivyteam.ivy.security.IRole;
import ch.ivyteam.ivy.security.IUser;
import finance.close.management.StartMonthEndCloseData;

/** Axon Ivy adapter. Finance business data is stored transactionally in MySQL. */
public final class CloseService {
  private static final MySqlCloseStore STORE = new MySqlCloseStore(CloseService::openMySql);
  private static java.sql.Connection openMySql() throws java.sql.SQLException {
    String url = Ivy.var().get("financeClose.db.url");
    String user = Ivy.var().get("financeClose.db.user");
    String password = Ivy.var().get("financeClose.db.password");
    if (url == null || !url.startsWith("jdbc:mysql:") || user == null || user.isBlank()) {
      throw new java.sql.SQLException("Configure financeClose.db.url and financeClose.db.user in Ivy Variables.");
    }
    try { Class.forName("com.mysql.cj.jdbc.Driver"); }
    catch (ClassNotFoundException e) { throw new java.sql.SQLException("MySQL Connector/J is missing. Refresh Maven dependencies.",e); }
    java.util.Properties options = new java.util.Properties();
    options.setProperty("user", user);
    options.setProperty("password", password == null ? "" : password);
    options.setProperty("connectTimeout", "10000");
    options.setProperty("socketTimeout", "60000");
    return java.sql.DriverManager.getConnection(url, options);
  }
  public static java.sql.Connection openDocumentConnection() throws java.sql.SQLException { return openMySql(); }
  public static final String SIGNAL="finance:close:work";
  private CloseService() { }
  public static Actor actor() {
    IUser user=Ivy.session().getSessionUser();
    if(user==null)throw new IllegalArgumentException("Sign in with a finance user before opening this application.");
    Set<String> roles=new HashSet<>();for(String name:CloseEngine.ROLES){IRole role=Ivy.security().roles().find(name);if(role!=null&&Ivy.session().hasRole(role,true))roles.add(name);}
    return new Actor(user.getName(),roles);
  }
  public static State load() { return STORE.read(); }
  public static State snapshot(){
    actor().require("Accountant","SeniorAccountant","FinanceManager","FinancialController","CFO","SystemAdministrator");
    return load(); // Each JDBC read constructs detached objects.
  }
  /** Explicit, one-time import; never used as a storage fallback. */
  public static void migrateLegacy(){
    actor().require("SystemAdministrator");
    State legacy = Ivy.repo().find("finance-close-state-v1",State.class);
    STORE.importLegacy(legacy);
    dispatch();
  }
  /** Called from IvyScript: exception construction stays in Java. */
  public static void assertPeriodCreated(String id) {
    if (id == null || id.isBlank()) {
      throw new IllegalStateException("Create the close period before continuing.");
    }
    CloseEngine.period(load(), id);
  }
  public static void assertFinished(String id){if("PENDING".equals(getWork(id).getStatus()))throw new IllegalStateException("Complete the business decision before finishing the workflow task.");}
  public static void update(Consumer<State> change){STORE.update(s->{change.accept(s);return null;});dispatch();}
  public static String create(PeriodInput input){Actor a=actor();validateUser(input.getManager(),"FinanceManager");validateUser(input.getController(),"FinancialController");validateUser(input.getCfo(),"CFO");if(input.getManager().equals(input.getController())||input.getManager().equals(input.getCfo())||input.getController().equals(input.getCfo()))throw new IllegalArgumentException("Choose three different users for manager, controller and CFO.");final String[] id=new String[1];update(s->id[0]=CloseEngine.create(s,input,a).getId());return id[0];}
  public static void editPeriod(String id,PeriodInput input){
    Actor a=actor();a.require("FinanceManager");
    validateUser(input.getManager(),"FinanceManager");validateUser(input.getController(),"FinancialController");validateUser(input.getCfo(),"CFO");
    update(s->CloseEngine.editPeriod(s,id,input,a));
    reconcileNativeAssignments();
  }
  public static void validateUser(String username,String roleName){IUser user=Ivy.security().users().find(username);IRole role=Ivy.security().roles().find(roleName);if(user==null||!user.isEnabled()||role==null||!role.isMember(user.getUserToken(),false))throw new IllegalArgumentException("Username '"+username+"' must exist and hold role "+roleName+".");}
  public static String createFromForm(StartMonthEndCloseData data){
    PeriodInput input=new PeriodInput();State s=load();Entity entity=s.getEntities().stream().filter(e->e.getName().equalsIgnoreCase(data.getCompany())).findFirst().orElseThrow(()->new IllegalArgumentException("Company must match a configured entity name. Default: ABC Manufacturing."));
    input.setEntityId(entity.getId());input.setMonth(Month.valueOf(data.getMonth().toUpperCase(Locale.ROOT)).getValue());input.setYear(FinancialYearSettings.calendarYear(data.getFinancial_Year().intValue(),input.getMonth()));input.setTargetDate(toDate(data.getTarget_Close_Date()));input.setManager(data.getFinance_Manager());input.setController(data.getController());input.setCfo(data.getCfo());input.setPreviousPeriodId(data.getPreviousPeriodId());
    YearMonth ym=YearMonth.of(input.getYear(),input.getMonth());if(!ym.atDay(1).toString().equals(toDate(data.getPeriod_start_date()))||!ym.atEndOfMonth().toString().equals(toDate(data.getPeriod_End_Date())))throw new IllegalArgumentException("Start and end dates must match the selected calendar month.");return create(input);
  }
  private static String toDate(ch.ivyteam.ivy.scripting.objects.Date date){if(date==null)throw new IllegalArgumentException("Date is required.");return new java.text.SimpleDateFormat("yyyy-MM-dd").format(date.toJavaDate());}
  public static WorkItem getWork(String id){return CloseEngine.work(load(),id);}
  public static void complete(String id,WorkInput input){Actor a=actor();update(s->CloseEngine.complete(s,id,input,a));}
  public static void register(String id,long nativeId){
    STORE.update(s->{WorkItem w=CloseEngine.work(s,id);if(w.getNativeTaskId()!=0&&w.getNativeTaskId()!=nativeId)throw new IllegalStateException("Work item already has a native task.");w.setNativeTaskId(nativeId);return null;});
  }
  /** Repair legacy signal-task mappings when their real work dialog opens from Home. */
  public static void registerOpenedWork(String id){
    Actor a=actor();WorkItem item=getWork(id);
    if(!CloseEngine.canWork(item,a))throw new IllegalArgumentException("This work item belongs to another user or role.");
    ch.ivyteam.ivy.workflow.ITask current=Ivy.wfTask();
    if(current==null)throw new IllegalArgumentException("Open this work through its finance workflow task.");
    String path=current.getStartLink().getRelativeEncoded();
    if(!path.contains("/1A2018DE87F9E2D8/1A2018DE87F9E2D8-role/TaskA.ivp")&&!path.contains("/1A2018DE87F9E2D8/1A2018DE87F9E2D8-user/TaskA.ivp"))
      throw new IllegalArgumentException("Open this work through its finance workflow task.");
    if(item.getNativeTaskId()==current.getId())return;
    STORE.update(s->{WorkItem w=CloseEngine.work(s,id);
      if(w.getNativeTaskId()!=item.getNativeTaskId())throw new IllegalStateException("Task assignment changed. Refresh and retry.");
      w.setNativeTaskId(current.getId());return null;
    });
  }
  public static void dispatch(){
    // Queue signals only after the MySQL transaction has committed; never hold its lock while signaling Ivy.
    if(load().getWork().stream().noneMatch(w->"PENDING".equals(w.getStatus())&&w.getNativeTaskId()==0&&w.getDispatchedAt()==null))return;
    List<String> queued=STORE.update(s->{List<String> ids=new ArrayList<>();for(WorkItem w:s.getWork())if("PENDING".equals(w.getStatus())&&w.getNativeTaskId()==0&&w.getDispatchedAt()==null){w.setDispatchedAt(CloseEngine.now());ids.add(w.getId());}return ids;});
    for(String id:queued)try {Ivy.wf().signals().create().data(id).makeCurrentTaskPersistent().send(SIGNAL);}
    catch(RuntimeException e){STORE.update(s->{WorkItem w=CloseEngine.work(s,id);if(w.getNativeTaskId()==0)w.setDispatchedAt(null);return null;});Ivy.log().error("Finance work dispatch failed; retry from Configuration.",e);}
  }
  public static void retryDispatch(){
    actor().require("SystemAdministrator");
    STORE.update(s->{for(WorkItem w:s.getWork())if("PENDING".equals(w.getStatus())&&w.getNativeTaskId()==0&&w.getDispatchedAt()!=null&&java.time.Instant.parse(w.getDispatchedAt()).isBefore(java.time.Instant.now().minusSeconds(120)))w.setDispatchedAt(null);return null;});
    dispatch();
  }
  /** Explicit administrator recovery after native Designer tasks have disappeared. */
  public static int recoverMissingTasks(){
    actor().require("SystemAdministrator");
    State snapshot=load();Map<String,WorkItem> pending=new HashMap<>();
    for(WorkItem w:snapshot.getWork())if("PENDING".equals(w.getStatus()))pending.put(w.getId(),w);
    Map<String,List<Long>> found=new HashMap<>();
    // Inspect all finance tasks, including tasks assigned to other users and completed tasks.
    // An unreadable candidate aborts recovery before any database mutation.
    for(ch.ivyteam.ivy.workflow.ITask task:Ivy.wf().getTaskQueryExecutor().getResults(ch.ivyteam.ivy.workflow.query.TaskQuery.create())){
      if(!isFinanceTask(task))continue;
      try{
        ch.ivyteam.ivy.scripting.objects.CompositeObject data=task.getStartProcessData();
        if(data==null)throw new IllegalStateException("Cannot verify finance task "+task.getId()+". Recovery stopped.");
        Object key=data.get("workId");
        if(!(key instanceof String))throw new IllegalStateException("Finance task has no readable workId. Recovery stopped.");
        if(pending.containsKey(key))found.computeIfAbsent((String)key,k->new ArrayList<>()).add(task.getId());
      }catch(NoSuchFieldException e){throw new IllegalStateException("Cannot verify task workId. Recovery stopped.",e);}
    }
    Set<String> missing=new HashSet<>();
    for(WorkItem w:pending.values()){
      if(found.containsKey(w.getId()))continue;
      // Never reset an ID that still resolves, including an in-flight signal task.
      if(w.getNativeTaskId()>0&&Ivy.wf().findTask(w.getNativeTaskId())!=null)continue;
      if(w.getDispatchedAt()!=null&&Instant.parse(w.getDispatchedAt()).isAfter(Instant.now().minusSeconds(120)))continue;
      missing.add(w.getId());
    }
    int queued=STORE.update(s->{int count=0;
      for(WorkItem w:s.getWork()){
        WorkItem old=pending.get(w.getId());
        if(old==null||!"PENDING".equals(w.getStatus())||w.getNativeTaskId()!=old.getNativeTaskId()||!Objects.equals(w.getDispatchedAt(),old.getDispatchedAt()))continue;
        List<Long> ids=found.get(w.getId());
        if(ids!=null&&ids.size()==1){w.setNativeTaskId(ids.get(0));continue;}
        if(missing.contains(w.getId())){w.setNativeTaskId(0);w.setDispatchedAt(null);count++;}
      }return count;
    });
    dispatch();return queued;
  }
  public static boolean dispatchable(String id){WorkItem w=getWork(id);return "PENDING".equals(w.getStatus())&&w.getNativeTaskId()==0;}
  public static void runDeadlines(){STORE.update(s->{CloseEngine.deadlines(s,CloseEngine.today());return null;});dispatch();}
  public static void reconcileNativeAssignments(){State s=load();for(WorkItem w:s.getWork())if(w.getNativeTaskId()>0&&"PENDING".equals(w.getStatus())&&w.getOwnerUsername()!=null&&!w.getOwnerUsername().isBlank()){ch.ivyteam.ivy.workflow.ITask nativeTask=Ivy.wf().findTask(w.getNativeTaskId());if(nativeTask!=null&&isFinanceTask(nativeTask))nativeTask.setActivator(Ivy.security().users().find(w.getOwnerUsername()));}}
  private static boolean isFinanceTask(ch.ivyteam.ivy.workflow.ITask task){
    if(task==null)return false;
    try {
      if(task.getStartLink()==null)return false;
      String path=task.getStartLink().getRelativeEncoded();
      return path!=null&&(path.contains("/1A2018DE87F9E2D8/1A2018DE87F9E2D8-role/TaskA.ivp")||path.contains("/1A2018DE87F9E2D8/1A2018DE87F9E2D8-user/TaskA.ivp"));
    } catch (RuntimeException e) {
      Ivy.log().warn("Cannot resolve finance task start link for task "+task.getId()+": "+e.getMessage());
      return false;
    }
  }
  /** Match legacy business records to live tasks by their exact workId, never by title or row order. */
  public static int repairTaskLinks(State snapshot){
    Actor a=actor();
    List<WorkItem> missing=new ArrayList<>();
    for(WorkItem w:CloseEngine.myWork(snapshot,a))if(taskLink(w).isEmpty())missing.add(w);
    if(missing.isEmpty())return 0;
    Set<String> needed=new HashSet<>();for(WorkItem w:missing)needed.add(w.getId());
    Map<String,List<Long>> matches=new HashMap<>();
    ch.ivyteam.ivy.workflow.query.TaskQuery query=ch.ivyteam.ivy.workflow.query.TaskQuery.create().where().currentUserCanWorkOn();
    for(ch.ivyteam.ivy.workflow.ITask task:Ivy.wf().getTaskQueryExecutor().getResults(query)){
      if(!isFinanceTask(task))continue;
      try{
        ch.ivyteam.ivy.scripting.objects.CompositeObject data=task.getStartProcessData();
        if(data==null)continue;
        Object key=data.get("workId");
        if(key instanceof String&&needed.contains(key))matches.computeIfAbsent((String)key,k->new ArrayList<>()).add(task.getId());
      }catch(NoSuchFieldException e){
        Ivy.log().warn("Finance task does not contain workId: "+task.getId());
      }catch(RuntimeException e){
        Ivy.log().warn("Cannot inspect finance task "+task.getId()+" for link recovery: "+e.getMessage());
      }
    }
    Map<String,Long> replacements=new HashMap<>();
    for(WorkItem w:missing){List<Long> ids=matches.get(w.getId());if(ids!=null&&ids.size()==1)replacements.put(w.getId(),ids.get(0));}
    if(replacements.isEmpty())return 0;
    return STORE.update(s->{int repaired=0;
      for(WorkItem old:missing){Long replacement=replacements.get(old.getId());if(replacement==null)continue;
        WorkItem live=CloseEngine.work(s,old.getId());
        if("PENDING".equals(live.getStatus())&&CloseEngine.canWork(live,a)&&live.getNativeTaskId()==old.getNativeTaskId()){
          live.setNativeTaskId(replacement);repaired++;
        }
      }return repaired;
    });
  }
  /** Old MySQL mappings can outlive Designer tasks. Rendering must tolerate them. */
  public static String taskLink(WorkItem w){
    if(w==null||w.getNativeTaskId()<=0||!"PENDING".equals(w.getStatus()))return "";
    try {
      ch.ivyteam.ivy.workflow.ITask task=Ivy.wf().findTask(w.getNativeTaskId());
      if(!isFinanceTask(task))return "";
      return task.getStartLink()==null?"":task.getStartLink().getRelativeEncoded();
    } catch (RuntimeException e) {
      Ivy.log().warn("Cannot resolve workflow link for finance work "+w.getId()+" (native task "+w.getNativeTaskId()+"): "+e.getMessage());
      return "";
    }
  }
}
