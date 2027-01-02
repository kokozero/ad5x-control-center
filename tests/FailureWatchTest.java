// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
import java.util.Arrays;

public final class FailureWatchTest {
  private static void ck(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  private static int picture=1;
  private static FailureWatch.Event see(FailureWatch w,double risk,long now){return w.observe(++picture,risk,now);}
  public static void main(String[] args){
    FailureWatch.Event none=FailureWatch.Event.NONE,fail=FailureWatch.Event.FAILURE,lost=FailureWatch.Event.NO_IMAGE;
    FailureWatch w=new FailureWatch();
    ck(!w.ready("a",299)&&!w.ready("a",Double.NaN)&&w.status()==FailureWatch.Status.WAITING,"first minutes and unknown time are not judged");
    ck(w.ready("a",300),"starts after five minutes");
    ck(see(w,.9,0)==none&&see(w,.9,1)==none&&see(w,.74,2)==none&&see(w,.9,3)==none&&see(w,.9,4)==none,"a good picture breaks the streak");
    ck(see(w,.75,5)==fail,"third in a row warns");
    for(int i=6;i<20;i++)ck(see(w,1,i)==none,"no repeated warning during the cooldown");
    ck(see(w,1,5+FailureWatch.COOLDOWN_MS)==fail,"warns again after the cooldown");
    ck(w.ready("b",400)&&see(w,1,1)==none&&see(w,1,2)==none&&see(w,Double.NaN,3)==none&&see(w,1,4)==none&&see(w,1,5)==none&&see(w,1,6)==fail,"new job starts over; a missing picture breaks the streak");
    ck(w.ready("c",400),"job c");int frozen=++picture;
    ck(w.observe(frozen,1,1)==none&&w.observe(frozen,1,2)==none&&w.observe(frozen,1,3)==none&&w.status()==FailureWatch.Status.NO_IMAGE,"frozen picture is not a failure");
    FailureWatch.Event e=none;int warnings=0;for(int i=4;i<30;i++)if((e=w.observe(frozen,1,i))!=none){ck(e==lost,"frozen camera reported");warnings++;}
    ck(warnings==1,"lost camera reported once");
    ck(see(w,.1,40)==none&&w.status()==FailureWatch.Status.WATCHING&&w.risk()==.1,"camera back");
    w.ignore();ck(!w.ready("c",500)&&see(w,1,41)==none&&w.status()==FailureWatch.Status.IGNORED,"ignored for this print");
    ck(w.ready("c",310),"same file printed again is a new job");
    w.reset();w.ignore();ck(w.ready("d",300)&&w.status()!=FailureWatch.Status.IGNORED,"nothing to ignore without a job");
    ck(FailureDetector.probability(1.0000001f)==1&&FailureDetector.probability(-1e-7f)==0&&Double.isNaN(FailureDetector.probability(Float.NaN))&&Double.isNaN(FailureDetector.probability(7)),"rounding over 1 is a certain failure");
    ck(Arrays.equals(FailureDetector.squares(720,720),new int[]{0}),"square");
    ck(Arrays.equals(FailureDetector.squares(1280,720),new int[]{0,560})&&Arrays.equals(FailureDetector.squares(720,1280),new int[]{0,560}),"wide and tall pictures are fully covered");
    for(int n=129;n<=512;n++){int[] s=FailureDetector.squares(n,128);ck(s[0]==0&&s[s.length-1]==n-128,"ends "+n);for(int i=1;i<s.length;i++)ck(s[i]-s[i-1]<=103,"overlap "+n);}
    System.out.println("FailureWatchTest PASS: start, streak, cooldown, lost camera, ignore and coverage");
  }
}
