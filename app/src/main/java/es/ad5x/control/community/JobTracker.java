// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Tracks explicitly observed jobs; never guesses a success from a lost connection. */
final class JobTracker {
    static final class Alert {
        final String title,message,titleEn,messageEn,titleZh,messageZh;
        Alert(String t,String m,String te,String me,String tz,String mz){titleZh=tz;messageZh=mz;title=t;message=m;titleEn=te;messageEn=me;}
    }
    private JSONObject active;
    private JSONArray entries=new JSONArray();
    private double observedSeconds=0;
    private String lastError="";
    private int failures=0;
    private boolean lostNotice=false;
    private boolean dirty=false;
    private long lastSaved=0;

    JobTracker(String saved){
        try{
            JSONObject root=new JSONObject(saved);
            active=root.optJSONObject("active");
            JSONArray old=root.optJSONArray("entries");
            if(old!=null)entries=old;
            observedSeconds=root.optDouble("observedSeconds",-1);
            if(!Double.isFinite(observedSeconds)||observedSeconds<0){
                observedSeconds=0;
                for(int i=0;i<entries.length();i++){JSONObject item=entries.optJSONObject(i);if(item!=null)observedSeconds+=duration(item);}
            }
            lastError=root.optString("lastError","");
        }catch(Exception ignored){}
    }
    private static double duration(JSONObject item){double d=item.optDouble("elapsed",0);return Double.isFinite(d)&&d>=0&&d<=1e8?d:0;}
    synchronized double observedSeconds(){return observedSeconds;}
    private static void put(JSONObject obj,String k,Object v){
        try{obj.put(k,v==null?JSONObject.NULL:v);}catch(Exception ignored){}
    }
    private static String code(JSONObject d){
        String c=d.isNull("errorCode")?"":d.optString("errorCode","").trim();
        if("0".equals(c)||"0000".equals(c)||"E0000".equals(c))return "";
        return c;
    }
    private static boolean jobState(String state){
        return ControlPolicy.active(state);
    }
    synchronized List<Alert> observe(PrinterClient.Result result,long now){
        List<Alert> alerts=new ArrayList<>();
        if(result.data==null){
            if(++failures>=3&&active!=null&&!lostNotice){
                lostNotice=true;alerts.add(new Alert("Nexo · Sin conexión","No se reciben datos de la impresión. Comprueba la impresora.","Nexo · Offline","No print data is being received. Check the printer.","Nexo · 连接中断","无法接收打印数据，请检查打印机。"));
            }
            return alerts;
        }
        failures=0;lostNotice=false;
        JSONObject d=result.data;String state=ControlPolicy.state(d),name=ControlPolicy.file(d),error=code(d);
        boolean err="error".equals(state)||!error.isEmpty();
        String marker=err?(error.isEmpty()?"estado_error":error):"";
        if(!marker.equals(lastError)){
            if(!marker.isEmpty())alerts.add(new Alert("Nexo · Aviso de impresora",error.isEmpty()?"La impresora ha comunicado un error.":("Código "+error+". Consulta el panel físico."),"Nexo · Printer alert",error.isEmpty()?"The printer reported an error.":("Code "+error+". Check the physical screen."),"Nexo · 打印机警告",error.isEmpty()?"打印机报告了错误。":"错误代码 "+error+"。请查看打印机屏幕。"));
            lastError=marker;dirty=true;
        }
        double elapsed=ControlPolicy.elapsed(d);
        if(jobState(state)&&!name.isEmpty()){
            if(active!=null&&(!name.equals(active.optString("name"))||
                (Double.isFinite(elapsed)&&elapsed+5<active.optDouble("elapsed",0))))finish("unknown",now,alerts);
            if(active==null){
                active=new JSONObject();put(active,"name",name);put(active,"observedAt",now);dirty=true;
            }
            updateActive(d,now);updateUsage(d,state);
        }else if(active!=null){
            // Only explicit terminal states are classified as success/cancel.
            if("completed".equals(state)||"cancel".equals(state)){
                if(name.isEmpty()||name.equals(active.optString("name"))){
                    updateActive(d,now);
                    finish("completed".equals(state)?"completed":"canceled",now,alerts);
                }else finish("unknown",now,alerts);
            }else if("ready".equals(state)){finish("unknown",now,alerts);}
        }
        return alerts;
    }
    private void updateActive(JSONObject d,long now){
        if(active==null)return;
        double dur=ControlPolicy.elapsed(d);
        if(Double.isFinite(dur)&&dur>=0)put(active,"elapsed",Math.max(dur,active.optDouble("elapsed",0)));
        double progress=d.optDouble("printProgress",Double.NaN);
        if(Double.isFinite(progress)&&progress>=0&&progress<=1)put(active,"progress",Math.max(progress,active.optDouble("progress",0)));
        double grams=d.optDouble("estimatedRightWeight",Double.NaN);
        if(Double.isFinite(grams)&&grams>0&&grams<=100000)put(active,"estimatedGrams",Math.max(grams,active.optDouble("estimatedGrams",0)));
        put(active,"lastSeenAt",now);
    }
    /** What the inventory needs to know about the job: slots loaded at the start, slots changed since, slots seen printing. */
    private void updateUsage(JSONObject d,String state){
        JSONObject u=active.optJSONObject("usage");
        if(u==null){u=new JSONObject();put(u,"ad5x",ControlPolicy.controllable(d));put(active,"usage",u);dirty=true;}
        JSONObject station=d.optJSONObject("matlStationInfo");if(station==null)return;
        JSONArray now=slots(station.optJSONArray("slotInfos"));
        if(now!=null){
            JSONArray start=u.optJSONArray("slots");
            if(start==null){put(u,"slots",now);dirty=true;}
            else for(int s=1;s<=4;s++)if(!slot(start,s).equals(slot(now,s)))mark(u,"changed",s);
        }
        int current=station.optInt("currentSlot",0);
        // Before the first layer the printer may still report the slot of the previous job.
        if("printing".equals(state)&&current>=1&&current<=4&&d.optDouble("printProgress",0)>0&&d.optInt("printLayer",0)>0)mark(u,"seen",current);
    }
    private void mark(JSONObject u,String k,int slot){
        int old=u.optInt(k,0);if((old&1<<slot)==0){put(u,k,old|1<<slot);dirty=true;}
    }
    private static String slot(JSONArray a,int s){
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&o.optInt("s")==s)return o.optString("m")+o.optString("c");}
        return "-";
    }
    private static JSONArray slots(JSONArray infos){
        if(infos==null)return null;
        boolean zero=false;JSONArray out=new JSONArray();
        for(int i=0;i<infos.length();i++){JSONObject o=infos.optJSONObject(i);if(o!=null&&o.optInt("slotId",-1)==0)zero=true;}
        for(int i=0;i<infos.length();i++){
            JSONObject o=infos.optJSONObject(i);int s=o==null?0:o.optInt("slotId",-1)+(zero?1:0);
            if(s<1||s>4||!o.has("hasFilament"))return null;
            if(!o.optBoolean("hasFilament")&&o.optInt("hasFilament")!=1)continue;
            JSONObject x=new JSONObject();put(x,"s",s);put(x,"m",PrinterClient.material(o));put(x,"c",PrinterClient.color(o));out.put(x);
        }
        return out;
    }
    synchronized boolean running(){return active!=null;}
    private JSONObject usage(){return active==null?null:active.optJSONObject("usage");}
    synchronized boolean needsSpools(){return usage()!=null&&!usage().has("spools");}
    /** Spools assigned to a slot when the job was first seen, so a later change is never charged to the wrong one. */
    synchronized void setSpools(String workshop){
        if(!needsSpools())return;
        JSONArray out=new JSONArray();
        try{
            JSONArray all=new JSONObject(workshop).optJSONArray("spools");
            for(int i=0;all!=null&&i<all.length();i++){
                JSONObject s=all.optJSONObject(i),x=new JSONObject();if(s==null||s.optInt("slot")<1)continue;
                for(String k:new String[]{"id","name","material","g","slot"})put(x,k,s.opt(k));
                out.put(x);
            }
        }catch(Exception ignored){}
        put(usage(),"spools",out);dirty=true;
    }
    /** File whose grams per colour are still unknown, or "". One answer per job; a lost connection is retried twice. */
    synchronized String needsTools(){
        JSONObject u=usage();
        return u!=null&&u.optBoolean("ad5x")&&u.optInt("asked")<3?active.optString("name"):"";
    }
    synchronized void setTools(String file,PrinterClient.Result result){
        JSONObject u=usage();if(u==null||!file.equals(needsTools()))return;
        put(u,"asked",result.data==null?u.optInt("asked")+1:3);dirty=true;
        if(result.data!=null)for(String k:new String[]{"tools","total","ifs"})if(result.data.has(k))put(u,k,result.data.opt(k));
    }
    /** Running job and newest finished one; small enough for the panel to read on every refresh. */
    synchronized String job(){
        JSONObject root=new JSONObject(),last=entries.optJSONObject(0);
        if(active!=null)put(root,"active",active);
        put(root,"last",last==null?0:last.optLong("observedAt",0));
        return root.toString();
    }
    private void finish(String outcome,long now,List<Alert> alerts){
        if(active==null)return;
        observedSeconds+=duration(active);
        put(active,"outcome",outcome);put(active,"endedAt",now);
        if("completed".equals(outcome))put(active,"progress",1);
        JSONArray next=new JSONArray();next.put(active);
        for(int i=0;i<Math.min(entries.length(),199);i++)next.put(entries.opt(i));
        entries=next;
        // shortcut: stock is settled when the panel opens, so 50 jobs in a row without opening it is the limit; raise it if that happens.
        JSONObject stale=entries.optJSONObject(50);if(stale!=null)stale.remove("usage");
        if("completed".equals(outcome))alerts.add(new Alert("Nexo · Impresión finalizada",active.optString("name","Tu trabajo")+" ha terminado.","Nexo · Print complete",active.optString("name","Your job")+" has completed.","Nexo · 打印完成",active.optString("name","打印任务")+" 已完成。"));
        else if("canceled".equals(outcome))alerts.add(new Alert("Nexo · Impresión cancelada",active.optString("name","Tu trabajo")+" fue cancelado.","Nexo · Print cancelled",active.optString("name","Your job")+" was cancelled.","Nexo · 打印已取消",active.optString("name","打印任务")+" 已取消。"));
        active=null;dirty=true;
    }
    synchronized boolean needsSave(long now){return dirty||(active!=null&&now-lastSaved>=30000);}
    synchronized String save(long now){
        JSONObject root=new JSONObject();
        put(root,"active",active);put(root,"entries",entries);put(root,"lastError",lastError);put(root,"observedSeconds",observedSeconds);
        dirty=false;lastSaved=now;return root.toString();
    }
    synchronized String history(){return entries.toString();}
}
