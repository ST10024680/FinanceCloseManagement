package finance.close.management.core;

import java.beans.Introspector;
import java.beans.IntrospectionException;
import java.beans.PropertyDescriptor;
import java.math.BigDecimal;
import java.sql.*;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;

/** JDBC mapping for the supplied normalized schema. No fc_* tables or JSON columns. */
public final class MySqlCloseStore {
  public interface Connections { Connection open() throws SQLException; }
  private final Connections connections;
  public MySqlCloseStore(Connections connections){this.connections=connections;}
  public State read(){return transaction(false,s->s);}
  public <T> T update(Function<State,T> action){return transaction(true,action);}
  private <T> T transaction(boolean write,Function<State,T> action){
    try(Connection c=connections.open()){
      c.setAutoCommit(false);c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
      try{
        lock(c);State state=load(c);Map<Key,Row> previous=rows(state);
        T result=action.apply(state);
        if(write)save(c,previous,rows(state));
        c.commit();return result;
      }catch(Exception e){try{c.rollback();}catch(SQLException rollback){e.addSuppressed(rollback);}if(e instanceof RuntimeException)throw (RuntimeException)e;throw failure(e);}
    }catch(SQLException e){throw failure(e);}
  }
  private static void lock(Connection c)throws SQLException{
    try(Statement q=c.createStatement()){q.execute("SET time_zone='+00:00'");}
    // Existing single configuration row provides an InnoDB lock shared across JVMs.
    try(PreparedStatement q=c.prepareStatement("SELECT id FROM approval_rules WHERE id=1 FOR UPDATE");ResultSet r=q.executeQuery()){
      if(!r.next())throw new SQLException("approval_rules id=1 is missing. Install the supplied normalized schema and seed rules.");
    }
  }
  public void importLegacy(State legacy){
    if(legacy==null)throw new IllegalArgumentException("No previous Ivy business data was found.");
    try(Connection c=connections.open()){
      c.setAutoCommit(false);c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
      try{
        lock(c);State current=load(c);
        if(!current.getPeriods().isEmpty()||!current.getWork().isEmpty()||!current.getAudit().isEmpty())throw new IllegalStateException("MySQL already contains business or configuration changes. Import will not overwrite them.");
        // Replace only unreferenced starter templates, preserving the imported template IDs.
        try(Statement q=c.createStatement()){q.executeUpdate("DELETE FROM task_template");}
        current.getTemplates().clear();save(c,rows(current),rows(legacy));c.commit();
      }catch(Exception e){try{c.rollback();}catch(SQLException rollback){e.addSuppressed(rollback);}if(e instanceof RuntimeException)throw (RuntimeException)e;throw failure(e);}
    }catch(SQLException e){throw failure(e);}
  }
  private static IllegalStateException failure(Exception cause){return new IllegalStateException("MySQL storage failed. Check the normalized schema (approval_rules, close_period, close_task), financeClose.db variables and database availability.",cause);}

  private static final class Mapping<T>{
    final String table;final Class<T> type;final LinkedHashMap<String,PropertyDescriptor> fields=new LinkedHashMap<>();
    Mapping(String table,Class<T> type,String spec){
      this.table=table;this.type=type;
      try{Map<String,PropertyDescriptor> properties=new HashMap<>();for(PropertyDescriptor d:Introspector.getBeanInfo(type).getPropertyDescriptors())properties.put(d.getName(),d);
        for(String item:spec.split(" ")){String[] pair=item.split("=");String field=pair.length==2?pair[1]:pair[0];PropertyDescriptor d=properties.get(field);if(d==null||d.getWriteMethod()==null)throw new IllegalArgumentException("Unmapped property: "+field);fields.put(pair[0],d);}
      }catch(IntrospectionException e){throw new ExceptionInInitializerError(e);}
    }
    T read(ResultSet r)throws Exception{
      T value=type.getDeclaredConstructor().newInstance();
      for(Map.Entry<String,PropertyDescriptor> f:fields.entrySet()){
        String col=f.getKey();Class<?> t=f.getValue().getPropertyType();Object v;
        if(t==boolean.class)v=r.getBoolean(col);else if(t==int.class)v=r.getInt(col);else if(t==long.class)v=r.getLong(col);else if(t==BigDecimal.class)v=r.getBigDecimal(col);
        else if(time(col)){Timestamp stamp=r.getTimestamp(col,utc());v=stamp==null?null:stamp.toInstant().toString();}
        else if(date(col)){java.sql.Date day=r.getDate(col);v=day==null?null:day.toLocalDate().toString();}
        else v=r.getString(col);
        f.getValue().getWriteMethod().invoke(value,v);
      }
      return value;
    }
    LinkedHashMap<String,Object> values(T value)throws Exception{
      LinkedHashMap<String,Object> row=new LinkedHashMap<>();
      for(Map.Entry<String,PropertyDescriptor> f:fields.entrySet()){
        Object v=f.getValue().getReadMethod().invoke(value);
        if(v!=null&&time(f.getKey())){Timestamp stamp=Timestamp.from(Instant.parse((String)v));stamp.setNanos(stamp.getNanos()/1000000*1000000);v=stamp;}
        else if(v!=null&&date(f.getKey()))v=java.sql.Date.valueOf((String)v);
        row.put(f.getKey(),v);
      }
      return row;
    }
  }
  private static boolean time(String col){return Set.of("created_at","uploaded_at","dispatched_at","approved_at").contains(col);}
  private static boolean date(String col){return Set.of("start_date","end_date","target_date","due_date","last_notice_date","reversal_date").contains(col);}
  private static Calendar utc(){return Calendar.getInstance(TimeZone.getTimeZone("UTC"));}
  private static final Mapping<Entity> ENTITY=new Mapping<>("entity",Entity.class,"id name currency");
  private static final Mapping<Rules> RULES=new Mapping<>("approval_rules",Rules.class,"manager_journal_threshold=managerJournalThreshold controller_journal_threshold=controllerJournalThreshold reconciliation_threshold=reconciliationThreshold escalation_days=escalationDays reminder_days=reminderDays");
  private static final Mapping<Template> TEMPLATE=new Mapping<>("task_template",Template.class,"id department name owner_role=ownerRole owner_username=ownerUsername reviewer_role=reviewerRole due_offset=dueOffset is_mandatory=mandatory is_reconciliation=reconciliation is_active=active");
  private static final Mapping<Period> PERIOD=new Mapping<>("close_period",Period.class,"id entity_id=entityId company currency period_year=year period_month=month start_date=startDate end_date=endDate target_date=targetDate manager controller cfo status created_by=createdBy created_at=createdAt");
  private static final Mapping<CloseTask> TASK=new Mapping<>("close_task",CloseTask.class,"id template_id=templateId name department owner_role=ownerRole owner_username=ownerUsername reviewer_role=reviewerRole is_mandatory=mandatory is_reconciliation=reconciliation due_offset=dueOffset due_date=dueDate status comment submitted_by=submittedBy reviewed_by=reviewedBy account opening_balance=openingBalance bank_balance=bankBalance erp_balance=erpBalance difference last_notice_date=lastNoticeDate is_escalated=escalated");
  private static final Mapping<ExceptionRecord> EXCEPTION=new Mapping<>("exception_record",ExceptionRecord.class,"id task_id=taskId reason description amount status resolution created_by=createdBy resolved_by=resolvedBy");
  private static final Mapping<Journal> JOURNAL=new Mapping<>("journal",Journal.class,"id description reason currency amount status created_by=createdBy stage posting_reference=postingReference");
  private static final Mapping<JournalLine> LINE=new Mapping<>("journal_line",JournalLine.class,"account debit credit");
  private static final Mapping<Accrual> ACCRUAL=new Mapping<>("accrual",Accrual.class,"id journal_id=journalId description amount reversal_date=reversalDate status reversal_journal_id=reversalJournalId");
  private static final Mapping<Attachment> FILE=new Mapping<>("attachment",Attachment.class,"id record_id=recordId filename media_type=mediaType uploaded_by=uploadedBy uploaded_at=uploadedAt");
  private static final Mapping<WorkItem> WORK=new Mapping<>("work_item",WorkItem.class,"id period_id=periodId record_id=recordId kind title role_name=role owner_username=ownerUsername due_date=dueDate status native_task_id=nativeTaskId dispatched_at=dispatchedAt");
  private static final Mapping<Notice> NOTICE=new Mapping<>("notice",Notice.class,"id period_id=periodId recipient message created_at=createdAt");
  private static final Mapping<Audit> AUDIT=new Mapping<>("audit_log",Audit.class,"id period_id=periodId record_id=recordId actor action detail created_at=timestamp");

  private State load(Connection c)throws Exception{
    State s=new State();s.setEntities(list(c,ENTITY,"id"));s.setTemplates(list(c,TEMPLATE,"department,due_offset,name,id"));
    List<Rules> rules=list(c,RULES,"id");if(rules.size()!=1)throw new SQLException("approval_rules must have exactly one row, id=1.");s.setRules(rules.get(0));
    s.setPeriods(list(c,PERIOD,"created_at,id"));s.setWork(list(c,WORK,"id"));s.setNotifications(list(c,NOTICE,"created_at,id"));s.setAudit(list(c,AUDIT,"created_at,id"));
    Map<String,Period> periods=new HashMap<>();Map<String,Journal> journals=new HashMap<>();for(Period p:s.getPeriods())periods.put(p.getId(),p);
    children(c,TASK,(r,t)->parent(periods,r).getTasks().add(t));
    children(c,EXCEPTION,(r,e)->parent(periods,r).getExceptions().add(e));
    children(c,JOURNAL,(r,j)->{parent(periods,r).getJournals().add(j);journals.put(j.getId(),j);});
    children(c,ACCRUAL,(r,a)->parent(periods,r).getAccruals().add(a));
    children(c,FILE,(r,a)->{a.setBase64(Base64.getEncoder().encodeToString(r.getBytes("content")));parent(periods,r).getAttachments().add(a);});
    try(Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT * FROM journal_line ORDER BY journal_id,line_no")){while(r.next())journal(journals,r).getLines().add(LINE.read(r));}
    try(Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT * FROM journal_route_stage ORDER BY journal_id,stage_no")){while(r.next())journal(journals,r).getRoute().add(r.getString("role_name"));}
    try(Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT * FROM journal_approval ORDER BY journal_id,stage_no")){while(r.next())journal(journals,r).getApprovals().add(r.getString("approver"));}
    return s;
  }
  private static Period parent(Map<String,Period> map,ResultSet r)throws SQLException{Period p=map.get(r.getString("period_id"));if(p==null)throw new SQLException("Orphan period reference.");return p;}
  private static Journal journal(Map<String,Journal> map,ResultSet r)throws SQLException{Journal j=map.get(r.getString("journal_id"));if(j==null)throw new SQLException("Orphan journal reference.");return j;}
  private interface Child<T>{void add(ResultSet r,T row)throws Exception;}
  private <T> void children(Connection c,Mapping<T> m,Child<T> target)throws Exception{try(Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT * FROM `"+m.table+"` ORDER BY id")){while(r.next())target.add(r,m.read(r));}}
  private <T> List<T> list(Connection c,Mapping<T> m,String order)throws Exception{List<T> result=new ArrayList<>();try(Statement q=c.createStatement();ResultSet r=q.executeQuery("SELECT * FROM `"+m.table+"` ORDER BY "+order)){while(r.next())result.add(m.read(r));}return result;}

  private record Key(String table,List<Object> ids){}
  private record Row(String table,LinkedHashMap<String,Object> values,List<String> keys,boolean appendOnly){}
  private static void add(Map<Key,Row> rows,String table,LinkedHashMap<String,Object> values,List<String> keys,boolean appendOnly){List<Object> ids=new ArrayList<>();for(String key:keys)ids.add(values.get(key));Key id=new Key(table,ids);if(rows.put(id,new Row(table,values,keys,appendOnly))!=null)throw new IllegalArgumentException("Duplicate record ID in "+table);}
  private <T> void add(Map<Key,Row> rows,Mapping<T> m,T value,String parent)throws Exception{LinkedHashMap<String,Object> cols=m.values(value);if(parent!=null)cols.put("period_id",parent);add(rows,m.table,cols,List.of("id"),m==AUDIT);}
  private Map<Key,Row> rows(State s)throws Exception{
    Map<Key,Row> rows=new LinkedHashMap<>();
    for(Entity e:s.getEntities())add(rows,ENTITY,e,null);
    for(Template t:s.getTemplates())add(rows,TEMPLATE,t,null);
    LinkedHashMap<String,Object> rules=RULES.values(s.getRules());rules.put("id",1);add(rows,"approval_rules",rules,List.of("id"),false);
    // All periods first, then all journals, then accruals: reversal journals may belong to another period.
    for(Period p:s.getPeriods())add(rows,PERIOD,p,null);
    for(Period p:s.getPeriods()){
      for(CloseTask t:p.getTasks())add(rows,TASK,t,p.getId());
      for(ExceptionRecord e:p.getExceptions())add(rows,EXCEPTION,e,p.getId());
      for(Journal j:p.getJournals()){
        add(rows,JOURNAL,j,p.getId());int i=0;
        for(JournalLine line:j.getLines()){LinkedHashMap<String,Object> cols=LINE.values(line);cols.put("journal_id",j.getId());cols.put("line_no",i++);add(rows,"journal_line",cols,List.of("journal_id","line_no"),false);}
        i=0;for(String role:j.getRoute()){LinkedHashMap<String,Object> cols=new LinkedHashMap<>();cols.put("journal_id",j.getId());cols.put("stage_no",i++);cols.put("role_name",role);add(rows,"journal_route_stage",cols,List.of("journal_id","stage_no"),false);}
        i=0;for(String user:j.getApprovals()){LinkedHashMap<String,Object> cols=new LinkedHashMap<>();cols.put("journal_id",j.getId());cols.put("stage_no",i++);cols.put("approver",user);add(rows,"journal_approval",cols,List.of("journal_id","stage_no"),true);}
      }
      for(Attachment a:p.getAttachments()){LinkedHashMap<String,Object> cols=FILE.values(a);cols.put("period_id",p.getId());cols.put("content",Base64.getDecoder().decode(a.getBase64()));add(rows,"attachment",cols,List.of("id"),false);}
    }
    for(Period p:s.getPeriods())for(Accrual a:p.getAccruals())add(rows,ACCRUAL,a,p.getId());
    for(WorkItem w:s.getWork())add(rows,WORK,w,null);
    for(Notice n:s.getNotifications())add(rows,NOTICE,n,null);
    for(Audit a:s.getAudit())add(rows,AUDIT,a,null);
    return rows;
  }
  private static boolean equalValues(Row a,Row b){if(!a.values.keySet().equals(b.values.keySet()))return false;for(String col:a.values.keySet()){Object x=a.values.get(col),y=b.values.get(col);if(x instanceof byte[]&&y instanceof byte[]){if(!Arrays.equals((byte[])x,(byte[])y))return false;}else if(!Objects.equals(x,y))return false;}return true;}
  private void save(Connection c,Map<Key,Row> before,Map<Key,Row> after)throws SQLException{
    for(Map.Entry<Key,Row> entry:after.entrySet()){
      Row row=entry.getValue(),old=before.get(entry.getKey());
      if(old!=null&&(row.appendOnly||equalValues(old,row)))continue;
      List<String> cols=new ArrayList<>(row.values.keySet());String sql;List<Object> params=new ArrayList<>();
      if(old==null){sql="INSERT INTO `"+row.table+"` ("+quoted(cols)+") VALUES ("+String.join(",",Collections.nCopies(cols.size(),"?"))+")";for(String col:cols)params.add(row.values.get(col));}
      else{List<String> changes=new ArrayList<>();for(String col:cols)if(!row.keys.contains(col)){changes.add("`"+col+"`=?");params.add(row.values.get(col));}List<String> where=new ArrayList<>();for(String key:row.keys){where.add("`"+key+"`=?");params.add(row.values.get(key));}sql="UPDATE `"+row.table+"` SET "+String.join(",",changes)+" WHERE "+String.join(" AND ",where);}
      try(PreparedStatement q=c.prepareStatement(sql)){for(int i=0;i<params.size();i++){Object v=params.get(i);if(v instanceof Timestamp)q.setTimestamp(i+1,(Timestamp)v,utc());else if(v instanceof byte[])q.setBytes(i+1,(byte[])v);else q.setObject(i+1,v);}q.executeUpdate();}
    }
    // Business transitions do not delete records. Reject removal rather than silently orphaning rows.
    for(Key key:before.keySet())if(!after.containsKey(key))throw new SQLException("Removing records is not supported: "+key.table);
  }
  private static String quoted(List<String> names){List<String> result=new ArrayList<>();for(String n:names)result.add("`"+n+"`");return String.join(",",result);}
}
