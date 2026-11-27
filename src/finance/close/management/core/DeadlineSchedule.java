package finance.close.management.core;

import java.sql.SQLException;
import java.sql.SQLTransactionRollbackException;
import java.time.Duration;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Schedule retries on later engine polls, never inside a failed Ivy transaction. */
public final class DeadlineSchedule {
  public static final Duration STARTUP_DELAY=Duration.ofSeconds(30);
  public static final Duration NORMAL_INTERVAL=Duration.ofHours(1);
  private int transientFailures;
  public Duration succeeded(){transientFailures=0;return NORMAL_INTERVAL;}
  public Duration failed(Throwable cause){
    if(isRollback(cause)&&++transientFailures<=3)return Duration.ofMinutes(1);
    transientFailures=0;return NORMAL_INTERVAL;
  }
  public static boolean isRollback(Throwable error){
    Set<Throwable> seen=Collections.newSetFromMap(new IdentityHashMap<>());
    while(error!=null&&seen.add(error)){
      if(error instanceof SQLTransactionRollbackException)return true;
      if(error instanceof SQLException&&"40001".equals(((SQLException)error).getSQLState()))return true;
      error=error.getCause();
    }
    return false;
  }
}
