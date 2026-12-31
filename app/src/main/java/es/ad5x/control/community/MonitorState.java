// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayDeque;

/** Independent cache for one printer session. */
final class MonitorState {
    private static final long WINDOW_MS=15*60*1000L;
    private final ArrayDeque<JSONObject> history=new ArrayDeque<>();
    private long epoch=0, lastGoodAt=0, sampledAt=0;
    private boolean running=false;
    private JSONObject latest=null;
    private String error="";
    private PendingControl command=null;
    private String controlMessage="",controlLevel="";
    static final class PendingControl {
        final long token,requestedAt;
        final ControlPolicy.Action action;
        final String file;
        final double duration;
        long sentAt=0;
        PendingControl(long token,ControlPolicy.Action action,String file,double duration,long requestedAt){
            this.token=token;this.action=action;this.file=file;this.duration=duration;this.requestedAt=requestedAt;
        }
    }
    MonitorState() {}
    synchronized String requestControl(long token,ControlPolicy.Action action,String file,double duration,long shownAt){
        long now=System.currentTimeMillis();
        if(!isCurrent(token)||latest==null||now-sampledAt>15000||sampledAt>now)
            return "No hay una lectura reciente de la impresora.";
        if(shownAt<=0||shownAt>now||now-shownAt>30000)
            return "La lectura anterior ya es antigua. Comprueba el estado y vuelve a confirmar.";
        if(busy())return "Hay otra orden pendiente. Espera la confirmación.";
        String reason=ControlPolicy.allowed(action,latest,file,duration);
        if(!reason.isEmpty())return reason;
        command=new PendingControl(token,action,file,duration,System.nanoTime()/1000000L);
        controlMessage=ControlPolicy.label(action)+" · comprobando estado actual…";controlLevel="pending";
        return "";
    }
    /** Pausing and resuming can take over 25 s: after that keep checking, but let the user send another order such as cancel. */
    private boolean busy(){return command!=null&&(command.sentAt==0||System.nanoTime()/1000000L-command.sentAt<25000);}
    synchronized PendingControl pending(long token){
        return command!=null&&isCurrent(token)&&command.token==token?command:null;
    }
    synchronized boolean isPending(PendingControl p){return p!=null&&command==p&&isCurrent(p.token);}
    synchronized void sent(PendingControl p,boolean ack){
        if(!isPending(p))return;
        p.sentAt=System.nanoTime()/1000000L;
        controlMessage=ack?"Orden recibida por la impresora; comprobando el resultado…":"No se pudo confirmar el envío; comprobando el resultado…";
        controlLevel="pending";
    }
    synchronized void finish(PendingControl p,String msg,String level){
        if(!isPending(p))return;
        command=null;controlMessage=msg;controlLevel=level;
    }
    private void observeCommand(JSONObject data){
        if(command==null||command.sentAt==0)return;
        if(ControlPolicy.verified(command.action,data,command.file,command.duration)){
            controlMessage=ControlPolicy.label(command.action)+" · confirmado por lectura de estado.";controlLevel="success";command=null;
        }else if(System.nanoTime()/1000000L-command.sentAt>=120000){
            controlMessage="Resultado no confirmado. Comprueba la pantalla física; no se ha repetido la orden.";controlLevel="error";command=null;
        }
    }
    private void abandon(){
        if(command!=null){controlMessage="Monitor interrumpido: resultado de la orden no confirmado. Consulta la impresora.";controlLevel="error";command=null;}
    }

    synchronized boolean isRunning(){return running;}
    synchronized boolean isCurrent(long token){return running && epoch==token;}

    synchronized long begin(){
        abandon();
        epoch++;
        running=true;
        latest=null;
        sampledAt=0;
        error="";
        return epoch;
    }
    synchronized void clear(){
        abandon();
        controlMessage=controlLevel="";
        epoch++;
        running=false;
        latest=null;
        lastGoodAt=sampledAt=0;
        error="";
        history.clear();
    }
    synchronized void stop(long token){
        if(epoch!=token)return;
        stop();
    }
    synchronized void stop(){
        abandon();
        if(running && !history.isEmpty())try{history.addLast(new JSONObject().put("t",System.currentTimeMillis()).put("n",JSONObject.NULL).put("b",JSONObject.NULL));}catch(Exception ignored){}
        epoch++;
        running=false;
        latest=null;
        sampledAt=0;
        error="";
    }
    synchronized void startFailed(String message){
        stop();
        error=message;
    }
    /** The nozzle feeding the job: on multi-toolhead printers rightTemp mirrors toolhead 1, not the active one. */
    static Object nozzle(JSONObject d){
        if(ControlPolicy.multiToolhead(d)){
            org.json.JSONArray temps=d.optJSONArray("nozzleTemps");
            JSONObject station=d.optJSONObject("matlStationInfo");
            double slotValue=station==null?0:station.optDouble("currentSlot",0);
            int slot=(int)slotValue;
            if(temps!=null&&slotValue==slot&&slot>=1&&slot<=temps.length()&&slot<=d.optInt("nozzleCnt",0)&&!(temps.opt(slot-1) instanceof Boolean)){
                double n=temps.optDouble(slot-1,Double.NaN);
                return Double.isFinite(n)&&n>=0&&n<=500?(Object)n:JSONObject.NULL;
            }
            return JSONObject.NULL; // active toolhead unknown: do not mislabel toolhead 1
        }
        return temperature(d,"rightTemp");
    }
    private static Object temperature(JSONObject d,String key){
        if(d==null || d.isNull(key))return JSONObject.NULL;
        Object v=d.opt(key);
        if(v instanceof Boolean || v==null)return JSONObject.NULL;
        double n=d.optDouble(key,Double.NaN);
        return (Double.isNaN(n)||Double.isInfinite(n)||n<0||n>500)?JSONObject.NULL:n;
    }
    synchronized void record(long token, PrinterClient.Result result, long now){
        if(!isCurrent(token))return;
        if(!history.isEmpty() && history.peekLast().optLong("t")>now)history.clear();
        sampledAt=now;
        latest=result.data;
        error=result.error;
        if(latest!=null)lastGoodAt=now;
        observeCommand(latest);
        try{
            history.addLast(new JSONObject().put("t",now)
                .put("n",nozzle(latest)).put("b",temperature(latest,"platTemp")));
        }catch(Exception ignored){}
        prune(now);
    }
    private void prune(long now){
        while(!history.isEmpty() && (history.size()>400||history.peekFirst().optLong("t")<now-WINDOW_MS))
            history.removeFirst();
    }
    synchronized String snapshot(boolean enabled){
        long now=System.currentTimeMillis();
        prune(now);
        JSONArray points=new JSONArray();
        for(JSONObject point:history)points.put(point);
        try{
            return new JSONObject().put("enabled",enabled).put("running",running)
                .put("latest",latest==null?JSONObject.NULL:latest).put("error",error)
                .put("sampledAt",sampledAt).put("lastGoodAt",lastGoodAt)
                .put("history",points).put("controlBusy",busy()).put("controlMessage",controlMessage).put("controlLevel",controlLevel).toString();
        }catch(Exception ignored){return "{}";}
    }
}
