// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

/** Decides when several pictures in a row are worth a warning. It never sends anything to the printer. */
final class FailureWatch {
    enum Status {OFF,WAITING,WATCHING,NO_IMAGE,IGNORED,UNPLUGGED,HOT,UNSUPPORTED}
    enum Event {NONE,FAILURE,NO_IMAGE}
    static final double LIMIT=.75,START_SECONDS=300;
    static final int STREAK=3,LOST=6;
    static final long COOLDOWN_MS=10*60_000L;
    private Status status=Status.OFF;
    private String job="";
    private double elapsed=Double.NaN,risk=Double.NaN;
    private int streak=0,lost=0,lastPicture=0;
    private boolean ignored=false,lostWarned=false;
    private long warnedAt=Long.MIN_VALUE;
    private final String run=Long.toHexString(new java.security.SecureRandom().nextLong());
    private int alerts=0;
    private String alert="";

    /** True when a picture of this job should be judged now. */
    synchronized boolean ready(String file,double seconds){
        if(!file.equals(job)||(seconds+5<elapsed)){reset();job=file;}
        if(Double.isFinite(seconds))elapsed=seconds;
        if(ignored){status=Status.IGNORED;return false;}
        if(!(seconds>=START_SECONDS)){idle(Status.WAITING);return false;}
        return true;
    }
    /** picture: hash of the JPEG; the same one twice is a frozen camera. value: NaN when there is no usable picture. */
    synchronized Event observe(int picture,double value,long now){
        if(ignored)return Event.NONE;
        if(Double.isNaN(value)||picture==lastPicture){
            streak=0;risk=Double.NaN;status=Status.NO_IMAGE;
            if(++lost<LOST||lostWarned)return Event.NONE;
            lostWarned=true;return Event.NO_IMAGE;
        }
        lastPicture=picture;lost=0;lostWarned=false;risk=value;status=Status.WATCHING;
        streak=value>=LIMIT?streak+1:0;
        if(streak<STREAK||(warnedAt!=Long.MIN_VALUE&&now-warnedAt<COOLDOWN_MS))return Event.NONE;
        warnedAt=now;streak=0;alert=run+"-"+(++alerts);return Event.FAILURE;
    }
    /** Not judging for now; the same job may go on later. */
    synchronized void idle(Status why){streak=0;lost=0;risk=Double.NaN;status=why;}
    synchronized void reset(){idle(Status.OFF);job="";alert="";elapsed=Double.NaN;lastPicture=0;ignored=lostWarned=false;warnedAt=Long.MIN_VALUE;}
    /** Only for the job being watched. */
    synchronized void ignore(){if(!job.isEmpty()){ignored=true;alert="";idle(Status.IGNORED);}}
    synchronized Status status(){return status;}
    synchronized double risk(){return risk;}
    /** Names the last failure warning of this job, so another device can tell a new one from one it already showed; "" if none. */
    synchronized String alert(){return alert;}
}
