import finance.close.management.core.DeadlineSchedule;
import java.sql.*;
import java.time.Duration;

public class DeadlineScheduleTest {
  static int checks;
  static void ok(boolean value){checks++;if(!value)throw new AssertionError("Schedule check "+checks);}
  public static void main(String[] args){
    DeadlineSchedule s=new DeadlineSchedule();
    Throwable wrapped=new RuntimeException(new SQLTransactionRollbackException("serialization failure"));
    ok(DeadlineSchedule.STARTUP_DELAY.equals(Duration.ofSeconds(30)));
    ok(DeadlineSchedule.isRollback(wrapped));
    ok(DeadlineSchedule.isRollback(new SQLException("serialization failure","40001")));
    for(int i=0;i<3;i++)ok(s.failed(wrapped).equals(Duration.ofMinutes(1)));
    ok(s.failed(wrapped).equals(Duration.ofHours(1)));
    ok(s.succeeded().equals(Duration.ofHours(1)));
    ok(s.failed(wrapped).equals(Duration.ofMinutes(1)));
    ok(s.failed(new SQLException("missing table","42S02")).equals(Duration.ofHours(1)));
    System.out.println("PASS: "+checks+" deadline scheduling checks");
  }
}
