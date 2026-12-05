package com.yagay.ydouyin;
import java.util.*;
import java.util.concurrent.*;
public class MigrationNextTest {
 static int checks;
 static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  GestureControl g=new GestureControl(20,50,100,100,50,10,5000,10000,.5f,5);
  check(g.move(25,52,10).mode()==GestureControl.PENDING);
  check(g.move(80,49,10).seek()==9999);
  check(g.move(20,0,10).mode()==GestureControl.SEEK);
  g.cancel();check(g.move(100,100,10).mode()==GestureControl.CANCELLED);
  g=new GestureControl(20,50,100,100,50,10,5000,10000,.5f,5);
  check(g.move(20,0,10).mode()==GestureControl.BRIGHTNESS);
  check(g.move(20,0,10).brightness()==1f);
  check(g.move(20,200,10).brightness()==.02f);
  g=new GestureControl(80,50,100,100,50,10,5000,10000,.5f,5);
  check(g.move(80,0,10).mode()==GestureControl.VOLUME);
  check(g.move(80,0,10).volume()==10);
  check(g.move(80,200,10).volume()==0);
  check(g.move(Float.NaN,0,10).mode()==GestureControl.CANCELLED);
  FeedPageLedger ledger=new FeedPageLedger();Object source=new Object(),other=new Object();
  var a=new FeedPageLedger.Stamp("a",0,10,100);var b=new FeedPageLedger.Stamp("b",10,20,200);
  check(ledger.prior(source,a).isEmpty());ledger.commit(source,a,List.of("1","2","invalid"));
  check(ledger.prior(source,b).equals(Set.of("1","2")));
  check(ledger.prior(other,b).isEmpty());check(ledger.prior(source,a).isEmpty());
  check(ledger.prior(source,new FeedPageLedger.Stamp("x",0,20,200)).isEmpty());
  check(ledger.prior(source,new FeedPageLedger.Stamp("x",11,20,200)).isEmpty());
  check(ledger.prior(source,new FeedPageLedger.Stamp("x",10,20,130000)).isEmpty());
  check(ledger.prior(source,new FeedPageLedger.Stamp("a",10,20,200)).isEmpty());
  ledger.commit(source,b,List.of("3"));var c=new FeedPageLedger.Stamp("c",20,30,300);
  check(ledger.prior(source,c).equals(Set.of("1","2","3")));
  ledger.commit(source,b,List.of("999"));check(!ledger.prior(source,c).contains("999"));
  ledger.clear();check(ledger.prior(source,c).isEmpty());
  MediaJob job=new MediaJob();check(job.state()==MediaJob.State.QUEUED);check(job.cancel());check(!job.start());check(job.terminal());check(!job.reject());
  job=new MediaJob();check(job.start());check(!job.cancel());job.finish(false);check(job.state()==MediaJob.State.RETURNED);check(job.terminal());
  job=new MediaJob();check(job.start());job.finish(true);check(job.state()==MediaJob.State.ERROR);
  job=new MediaJob();check(job.reject());check(!job.start());check(job.state()==MediaJob.State.REJECTED);
  for(int i=0;i<100;i++){var contested=new MediaJob();Thread t=new Thread(contested::start);t.start();boolean cancelled=contested.cancel();t.join();check(cancelled?contested.state()==MediaJob.State.CANCELLED:contested.state()==MediaJob.State.RUNNING);}
  System.out.println(checks+" migration gesture/feed/task checks passed");
 }
}
