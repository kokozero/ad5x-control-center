// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
import org.json.JSONObject;
import org.json.JSONArray;
import java.util.List;

public final class ControlAndHistoryTest {
    private static final MonitorState state=new MonitorState();
    private static void ck(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static JSONObject d(String state,String file,double elapsed)throws Exception{
        return new JSONObject().put("pid","0026").put("status",state).put("printFileName",file).put("printDuration",elapsed).put("printProgress",0.5).put("rightTemp",210).put("platTemp",60);
    }
    private static PrinterClient.Result r(JSONObject d){return new PrinterClient.Result(d,"");}
    public static void main(String[] args)throws Exception{
        ControlPolicy.Action pause=ControlPolicy.Action.PAUSE,resume=ControlPolicy.Action.RESUME,cancel=ControlPolicy.Action.CANCEL,pla=ControlPolicy.Action.PLA;
        ck(ControlPolicy.parse("arbitrary G-code")==null,"reject unlisted command");
        for(String s:new String[]{"PAUSE","RESUME","CANCEL","PLA","PETG:235:60","TPU","COOL","SPEED:100","FAN:50"})ck(ControlPolicy.remote(ControlPolicy.parse(s))=="PAUSE".equals(s),"VPN only allows just the pause: "+s);
        JSONObject payload=ControlPolicy.payload(resume);
        ck("jobCtl_cmd".equals(payload.getString("cmd"))&&"continue".equals(payload.getJSONObject("args").getString("action")),"resume wire command");
        payload=ControlPolicy.payload(cancel);
        ck("cancel".equals(payload.getJSONObject("args").getString("action")),"cancel wire command");
        payload=ControlPolicy.payload(pla);
        ck("temperatureCtl_cmd".equals(payload.getString("cmd"))&&payload.getJSONObject("args").getInt("rightNozzle")==210&&payload.getJSONObject("args").getInt("platform")==50,"PLA preset");
        ck(ControlPolicy.payload(ControlPolicy.Action.COOL).getJSONObject("args").getInt("platform")==0,"cool bed");
        JSONObject active=d("printing","a.3mf",30);
        ck(ControlPolicy.allowed(pause,active,"a.3mf",20).isEmpty(),"pause permitted");
        ck(!ControlPolicy.allowed(pause,active,"b.3mf",20).isEmpty(),"different job blocked");
        ck(!ControlPolicy.allowed(pause,active,"a.3mf",70).isEmpty(),"same file restarted blocked");
        ck(!ControlPolicy.allowed(resume,active,"a.3mf",20).isEmpty(),"resume printing blocked");
        ck(!ControlPolicy.allowed(pla,active,"a.3mf",20).isEmpty(),"no heating during print");
        JSONObject c5=new JSONObject().put("status","ready").put("nozzleCnt",4)
            .put("nozzleTemps",new org.json.JSONArray("[196,31,229,33]")).put("matlStationInfo",new JSONObject().put("currentSlot",3));
        ck(!ControlPolicy.allowed(pla,c5,"",0).isEmpty(),"no quick preheat on multi-toolhead printers");
        ck(!ControlPolicy.allowed(ControlPolicy.Action.COOL,c5,"",0).isEmpty(),"cool not verified on multi-toolhead printers");
        ck(!ControlPolicy.allowed(pause,active.put("model","Creator 5 Pro"),"a.3mf",20).isEmpty(),"new model is read-only");
        active.remove("model");
        ck(MonitorState.nozzle(new JSONObject(c5.toString()).put("matlStationInfo",new JSONObject().put("currentSlot",9)))==JSONObject.NULL,"unknown active head has no temperature");
        ck(((Number)MonitorState.nozzle(c5)).doubleValue()==229,"graph follows the active toolhead");
        for(Object pid:new Object[]{"0026","26","0x0026",38})ck(ControlPolicy.allowed(pla,d("ready","",0).put("pid",pid),"",0).isEmpty(),"AD5X pid "+pid);
        for(Object pid:new Object[]{"0023","0024","38","0029",36,26,"x"})ck(!ControlPolicy.allowed(pla,d("ready","",0).put("pid",pid),"",0).isEmpty(),"other pid is read-only "+pid);
        ck(!ControlPolicy.allowed(pla,d("ready","",0).put("pid","0024").put("model","AD5X"),"",0).isEmpty(),"pid wins over model");
        JSONObject bare=d("ready","",0);bare.remove("pid");
        ck(!ControlPolicy.allowed(pla,bare,"",0).isEmpty(),"unidentified printer is read-only");
        ck(!ControlPolicy.allowed(pla,bare.put("model","Adventurer 5M Pro").put("matlStationInfo",new JSONObject()),"",0).isEmpty(),"5M Pro is read-only");
        ck(ControlPolicy.allowed(pla,bare.put("model","Flashforge AD5X"),"",0).isEmpty(),"AD5X by model");
        bare.remove("model");ck(ControlPolicy.allowed(pla,bare,"",0).isEmpty(),"AD5X by IFS when nothing else is reported");
        ck(!ControlPolicy.allowed(ControlPolicy.Action.COOL,new JSONObject().put("pid","0026").put("status","heating"),"",-1).isEmpty(),"ambiguous heating cannot be cooled remotely");
        ck(ControlPolicy.allowed(pla,d("ready","",0),"",-1).isEmpty(),"idle preset");
        ck(!ControlPolicy.allowed(pla,d("ready","",0).put("errorCode","E001"),"",-1).isEmpty(),"error blocks heating");
        ck(!ControlPolicy.verified(pause,active,"a.3mf",20),"ACK not readback");
        ck(ControlPolicy.verified(pause,d("pause","a.3mf",30),"a.3mf",20),"pause confirmed");
        ck(ControlPolicy.verified(cancel,d("cancel","a.3mf",0),"a.3mf",30),"cancel confirmed despite elapsed reset");
        ck(!ControlPolicy.verified(cancel,d("ready","",0),"a.3mf",30),"ready is not cancellation proof");
        ck(ControlPolicy.verified(pla,d("ready","",0).put("rightTargetTemp",210).put("platTargetTemp",50),"",-1),"temperature target confirmed");
        ControlPolicy.Action speed=ControlPolicy.parse("SPEED:120"),fan=ControlPolicy.parse("FAN:45"),heat=ControlPolicy.parse("PETG:240:75");
        ck(speed!=null&&fan!=null&&heat!=null,"dynamic commands parsed");
        ck(ControlPolicy.parse("SPEED:151")==null&&ControlPolicy.parse("FAN:-1")==null&&ControlPolicy.parse("PLA:245:70")==null&&ControlPolicy.parse("TPU:220:80")==null,"reject values outside bounds");
        ck(ControlPolicy.payload(speed).getJSONObject("args").length()==1&&ControlPolicy.payload(speed).getJSONObject("args").getInt("speed")==120,"speed only");
        ck(ControlPolicy.payload(fan).getJSONObject("args").length()==1&&ControlPolicy.payload(fan).getJSONObject("args").getInt("coolingFan")==45,"fan only");
        ck(ControlPolicy.payload(heat).getJSONObject("args").getInt("platform")==75,"profile bed");
        ck(ControlPolicy.allowed(speed,active,"a.3mf",20).isEmpty(),"adjust active print");
        ck(!ControlPolicy.allowed(fan,active,"b.3mf",20).isEmpty()&&!ControlPolicy.allowed(fan,d("ready","",0),"",0).isEmpty(),"block changed job and idle");
        ck(!ControlPolicy.verified(speed,active,"a.3mf",20)&&ControlPolicy.verified(speed,d("printing","a.3mf",31).put("printSpeedAdjust",120),"a.3mf",20),"speed readback");
        ck(ControlPolicy.verified(fan,d("printing","a.3mf",31).put("coolingFanSpeed",45),"a.3mf",20),"fan readback");
        ck(ControlPolicy.verified(heat,d("ready","",0).put("rightTargetTemp",240).put("platTargetTemp",75),"",0),"custom profile readback");
        state.clear();
        long token=state.begin(),now=System.currentTimeMillis()-10; // later samples must not be in the future
        state.record(token,r(active),now);
        ck(!state.requestControl(token,pause,"a.3mf",30,now-31000).isEmpty(),"stale shown telemetry rejected");
        ck(state.requestControl(token,pause,"a.3mf",30,now).isEmpty(),"control queued");
        ck(!state.requestControl(token,cancel,"a.3mf",30,now).isEmpty(),"only one queued");
        MonitorState.PendingControl queued=state.pending(token);
        state.record(token,r(d("pause","a.3mf",31)),now+1);
        ck(state.isPending(queued),"not confirmed before dispatch");
        state.sent(queued,true);
        state.record(token,r(d("printing","a.3mf",32)),now+2);
        ck(state.isPending(queued),"ACK + unchanged state is not confirmation");
        ck(new JSONObject(state.snapshot(true)).getBoolean("controlBusy"),"buttons wait at first");
        queued.sentAt-=30000;
        state.record(token,r(d("pausing","a.3mf",32)),now+2);
        ck(state.isPending(queued)&&!new JSONObject(state.snapshot(true)).getBoolean("controlBusy"),"slow pause still checked, buttons released");
        state.record(token,r(d("pause","a.3mf",32)),now+3);
        JSONObject snap=new JSONObject(state.snapshot(true));
        ck(!snap.getBoolean("controlBusy")&&"success".equals(snap.getString("controlLevel")),"telemetry confirmed");
        ck(state.requestControl(token,ControlPolicy.Action.RESUME,"a.3mf",32,now).isEmpty(),"resume queued");
        MonitorState.PendingControl slow=state.pending(token);
        state.sent(slow,true);slow.sentAt-=30000;
        ck(state.requestControl(token,cancel,"a.3mf",32,now).isEmpty()&&!state.isPending(slow),"cancel can replace a slow resume");
        slow=state.pending(token);state.sent(slow,true);slow.sentAt-=120000;
        state.record(token,r(d("pause","a.3mf",32)),now+4);
        ck("error".equals(new JSONObject(state.snapshot(true)).getString("controlLevel")),"unconfirmed order still reported");
        ck(ControlPolicy.verified(pause,d("pause","a.3mf",3),"a.3mf",30)&&!ControlPolicy.verified(pause,d("pause","b.3mf",30),"a.3mf",30),"elapsed may change on pause, file may not");
        state.clear();
        JobTracker t=new JobTracker("{}");
        ck(t.observe(r(active.put("estimatedRightWeight",36.5)),now).isEmpty(),"new job no false alert");
        ck(t.observe(r(d("pause","a.3mf",40)),now+1000).isEmpty(),"pause not final");
        List<JobTracker.Alert> alerts=t.observe(r(d("completed","a.3mf",45)),now+2000);
        ck(alerts.size()==1,"completion alert");
        ck(alerts.get(0).title.startsWith("Nexo · ")&&alerts.get(0).titleEn.startsWith("Nexo · ")&&alerts.get(0).titleZh.startsWith("Nexo · "),"Nexo brand across notification titles");
        ck(t.observe(r(d("completed","a.3mf",45)),now+3000).isEmpty(),"no duplicate completion alert");
        JSONArray jobs=new JSONArray(t.history());
        ck(jobs.length()==1&&"completed".equals(jobs.getJSONObject(0).getString("outcome"))&&jobs.getJSONObject(0).getInt("elapsed")==45,"persisted completion");
        ck(jobs.getJSONObject(0).getDouble("estimatedGrams")==36.5&&t.observedSeconds()==45,"estimate and cumulative duration");
        t=new JobTracker(t.save(now+3000));
        ck(t.observedSeconds()==45,"cumulative duration persists");
        ck(t.observe(r(d("completed","a.3mf",45)),now+4000).isEmpty(),"restart dedup");
        t.observe(r(d("printing","b.3mf",10)),now+5000);
        ck(t.observe(r(d("cancel","b.3mf",0)),now+6000).size()==1,"cancel alert");
        t.observe(r(d("printing","c.3mf",15)),now+7000);
        ck(t.observe(r(d("ready","",0)),now+8000).isEmpty(),"missed ending not falsely reported");
        jobs=new JSONArray(t.history());ck("unknown".equals(jobs.getJSONObject(0).getString("outcome")),"unknown result recorded");
        ck(t.observe(r(d("error","",0).put("errorCode","E0100")),now+9000).size()==1,"error alert");
        ck(t.observe(r(d("error","",0).put("errorCode","E0100")),now+10000).isEmpty(),"error dedup");
        t.observe(r(d("printing","d.3mf",10)),now+11000);
        PrinterClient.Result fail=new PrinterClient.Result(null,"offline");
        t.observe(fail,now+12000);t.observe(fail,now+13000);
        ck(t.observe(fail,now+14000).size()==1,"connection lost while printing");
        ck(t.observe(fail,now+15000).isEmpty(),"no repeated disconnect");
        ck(t.observedSeconds()==70,"canceled and unknown durations counted too");
        JobTracker old=new JobTracker(new JSONObject().put("entries",new JSONArray().put(new JSONObject().put("elapsed",3600))).toString());
        ck(old.observedSeconds()==3600,"migrate v0.3 history");
        // Grams per colour: untrusted answer of /gcodeList
        String good="{'gcodeListDetail':[{'gcodeFileName':'otra.3mf'},{'gcodeFileName':'m.3mf','totalFilamentWeight':145.72,'useMatlStation':true,'gcodeToolDatas':["
            +"{'toolId':0,'materialName':'PLA','materialColor':'#ffffff','filamentWeight':2.46,'slotId':0},{'toolId':1,'materialName':'PLA','materialColor':'#FF0000','filamentWeight':140.48,'slotId':2},"
            +"{'toolId':2,'materialName':'PLA','materialColor':'#00FF00','filamentWeight':0,'slotId':3},{'toolId':3,'materialName':'PLA','materialColor':'rojo','filamentWeight':2.78,'slotId':9}]}]}";
        JSONObject plan=PrinterClient.toolPlan(new JSONObject(good),"m.3mf");
        JSONArray tools=plan.getJSONArray("tools");
        ck(tools.length()==3&&plan.getDouble("total")==145.72&&tools.getJSONObject(0).getInt("s")==0&&"#FFFFFF".equals(tools.getJSONObject(0).getString("c")),"grams per colour");
        ck(tools.getJSONObject(1).getInt("s")==2&&tools.getJSONObject(2).getInt("t")==4&&tools.getJSONObject(2).getInt("s")==0&&tools.getJSONObject(2).getString("c").isEmpty(),"invalid slot and colour dropped");
        ck(PrinterClient.toolPlan(new JSONObject("{'gcodeList':['m.3mf']}"),"m.3mf")==null,"names only");
        ck(PrinterClient.toolPlan(new JSONObject(good),"x.3mf")==null,"file not listed");
        for(String[] bad:new String[][]{{"2.46","'2.46'"},{"2.46","-1"},{"2.46","1e9"},{"'toolId':1","'toolId':0"},{"'toolId':1","'toolId':7"},{"'toolId':1","'toolId':0.5"},{"'gcodeToolDatas'","'x'"}})
            ck(PrinterClient.toolPlan(new JSONObject(good.replace(bad[0],bad[1])),"m.3mf")==null,"malformed "+bad[1]);
        ck(PrinterClient.toolPlan(new JSONObject(good.replace("otra.3mf'","m.3mf','gcodeToolDatas':[{'toolId':0,'filamentWeight':9}]")),"m.3mf")==null,"two different files with one name");
        // What the tracker keeps for the inventory
        String station="{'currentSlot':4,'slotInfos':[{'slotId':1,'hasFilament':true,'materialName':'PLA','materialColor':'#ffffff'},{'slotId':2,'hasFilament':true,'materialName':'PLA','materialColor':'#FF0000'},{'slotId':3,'hasFilament':false},{'slotId':4,'hasFilament':false}]}";
        t=new JobTracker("{}");
        JSONObject m=d("printing","m.3mf",5).put("printLayer",0).put("matlStationInfo",new JSONObject(station));
        t.observe(r(m),now);
        ck(t.needsSpools()&&"m.3mf".equals(t.needsTools()),"asks for spools and grams");
        t.setSpools("{'spools':[{'id':'a','name':'Roja','material':'PLA','g':500,'slot':2,'price':20},{'id':'r','name':'Reserva','g':900,'slot':0}]}");
        t.setTools("m.3mf",fail);ck(!t.needsTools().isEmpty(),"lost connection retried");
        t.setTools("b.3mf",r(plan));ck(!new JSONObject(t.job()).getJSONObject("active").getJSONObject("usage").has("tools"),"answer for another file ignored");
        t.setTools("m.3mf",r(plan));ck(t.needsTools().isEmpty(),"asked once per job");
        m.put("printLayer",3);m.getJSONObject("matlStationInfo").put("currentSlot",2);t.observe(r(m),now+1);
        JSONObject u=new JSONObject(t.job()).getJSONObject("active").getJSONObject("usage");
        ck(u.getInt("seen")==4&&!u.has("changed")&&u.getJSONArray("slots").length()==2&&u.getJSONArray("spools").length()==1,"slots and spools at the start");
        t=new JobTracker(t.save(now+2));
        ck(t.needsTools().isEmpty()&&!t.needsSpools(),"restart keeps the answer");
        m.getJSONObject("matlStationInfo").getJSONArray("slotInfos").getJSONObject(1).put("hasFilament",false);t.observe(r(m),now+3);
        t.observe(r(d("completed","m.3mf",50)),now+4);
        JSONObject ended=new JSONArray(t.history()).getJSONObject(0);
        ck(ended.getJSONObject("usage").getInt("changed")==4&&ended.getJSONObject("usage").getJSONArray("tools").length()==3,"finished job keeps its data");
        ck(new JSONObject(t.job()).getLong("last")==now&&!new JSONObject(t.job()).has("active"),"panel is told about the finished job");
        t=new JobTracker("{}");t.observe(r(d("printing","m.3mf",5).put("pid","0029")),now);
        ck(t.needsTools().isEmpty(),"only the AD5X is asked");
        System.out.println("Control policy, command confirmation, history and notifications: OK");
    }
}
