// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import org.json.JSONObject;
import org.json.JSONArray;

/** Standalone cache unit test. The Android service itself needs on-device verification. */
public final class MonitorStateTest {
    private static final MonitorState state=new MonitorState();
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static JSONObject snapshot()throws Exception{return new JSONObject(state.snapshot(true));}
    public static void main(String[] args)throws Exception{
        state.clear();
        final long now=System.currentTimeMillis();
        long token=state.begin();
        for(int i=0;i<20;i++){
            // Samples taken by the native collector independently of any UI reads.
            JSONObject data=new JSONObject().put("rightTemp",205+i).put("platTemp",60);
            state.record(token,new PrinterClient.Result(data,""),now-60000+i*3000);
        }
        JSONObject s=snapshot();
        check(s.getJSONArray("history").length()==20,"all background readings");
        check(s.getJSONObject("latest").getInt("rightTemp")==224,"last temperature");
        check(snapshot().getJSONArray("history").length()==20,"snapshot does not duplicate measurements");
        state.record(token,new PrinterClient.Result(null,"offline"),now-1000);
        s=snapshot();
        check(s.isNull("latest"),"failed query hides live values");
        check(s.getJSONArray("history").getJSONObject(20).isNull("n"),"failed query inserts true gap");
        state.stop(token);
        check(!snapshot().getBoolean("running"),"explicit stop");
        int count=snapshot().getJSONArray("history").length();
        state.record(token,new PrinterClient.Result(new JSONObject().put("rightTemp",999),""),now);
        check(snapshot().getJSONArray("history").length()==count,"stale worker ignored");
        long token2=state.begin();
        state.record(token2,new PrinterClient.Result(new JSONObject().put("rightTemp",218).put("platTemp",59),""),System.currentTimeMillis());
        check(snapshot().getJSONArray("history").length()==count+1,"restart retains recent samples");
        state.clear();
        check(snapshot().getJSONArray("history").length()==0,"configuration change clears samples");
        long token3=state.begin();
        state.record(token3,new PrinterClient.Result(new JSONObject().put("rightTemp",210),""),now-16*60*1000);
        check(snapshot().getJSONArray("history").length()==0,"old sample pruned");
        state.record(token3,new PrinterClient.Result(new JSONObject().put("rightTemp",210),""),System.currentTimeMillis());
        check(snapshot().getJSONArray("history").getJSONObject(0).isNull("b"),"missing sensor is not zero");
        // Independent fleet states cannot share tokens, samples or pending commands.
        MonitorState other=new MonitorState();
        long otherToken=other.begin();
        other.record(otherToken,new PrinterClient.Result(new JSONObject().put("rightTemp",111).put("platTemp",45),""),System.currentTimeMillis());
        check(new JSONObject(other.snapshot(true)).getJSONObject("latest").getInt("rightTemp")==111,"second printer own telemetry");
        check(snapshot().getJSONObject("latest").getInt("rightTemp")==210,"first printer still unchanged");
        other.stop(otherToken);
        check(snapshot().getBoolean("running"),"stopping second leaves first running");
        System.out.println("MonitorState: all tests passed");
    }
}
