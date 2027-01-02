// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import org.json.JSONObject;

/** On the phone: turns the tablet's answers into warnings, also when nobody is watching. */
final class RemoteWatch {
    enum Event {NONE,FAILURE,BLIND}
    static final int LOST=6;
    private String status="OFF",seen="";
    private double risk=Double.NaN;
    private int misses=0;
    private boolean warned=false,ignored=false;

    /** answer: null when the tablet did not reply. */
    synchronized Event observe(JSONObject answer){
        risk=Double.NaN;
        if(ignored){status="IGNORED";return Event.NONE;}
        String alert="";
        if(answer==null)status="UNREACHABLE";
        else{
            try{status=FailureWatch.Status.valueOf(answer.optString("status")).name();}catch(IllegalArgumentException e){status="OFF";}
            double r=answer.optDouble("risk",Double.NaN);if(r>=0&&r<=1)risk=r;
            alert=answer.optString("alert","");
        }
        boolean watched="WATCHING".equals(status)||"WAITING".equals(status)||"IGNORED".equals(status);
        if(watched){misses=0;warned=false;}else misses++;
        if(!alert.isEmpty()&&!alert.equals(seen)){seen=alert;return Event.FAILURE;}
        if(misses<LOST||warned)return Event.NONE;
        warned=true;return Event.BLIND;
    }
    /** The print ended. The last alert is remembered so that it is not repeated. */
    synchronized void reset(){status="OFF";risk=Double.NaN;misses=0;warned=ignored=false;}
    synchronized void ignore(){ignored=true;status="IGNORED";risk=Double.NaN;}
    synchronized String status(){return status;}
    synchronized double risk(){return risk;}
}
