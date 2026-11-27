package finance.close.management.core;
import ch.ivyteam.ivy.process.eventstart.AbstractProcessStartEventBean;
/** Engine-managed polling; no unmanaged background threads and no simulated future dates. */
public class DeadlineStart extends AbstractProcessStartEventBean {
  private boolean firstPoll=true;
  private final DeadlineSchedule schedule=new DeadlineSchedule();
  public DeadlineStart(){super("Finance deadline monitor","Hourly reminders, escalation and scheduled accrual reversal requests");}
  @Override public void poll(){
    // Give Designer/engine startup or project reload time to settle before starting a case.
    if(firstPoll){firstPoll=false;getEventBeanRuntime().poll().every(DeadlineSchedule.STARTUP_DELAY);return;}
    try{
      getEventBeanRuntime().processStarter().withReason("Finance deadline check").start();
      getEventBeanRuntime().poll().every(schedule.succeeded());
    }catch(Exception e){
      java.time.Duration next=schedule.failed(e);
      getEventBeanRuntime().poll().every(next);
      getEventBeanRuntime().getRuntimeLogLogger().error("Finance deadline process could not start; next check in "+next.toSeconds()+" seconds",e);
    }
  }
}
