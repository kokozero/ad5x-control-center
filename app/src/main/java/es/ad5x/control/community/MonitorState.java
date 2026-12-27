// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayDeque;

/** Single process-local cache shared by the foreground service and the UI bridge. */
final class MonitorState {
    private static final long WINDOW_MS=15*60*1000L;
    private static final ArrayDeque<JSONObject> history=new ArrayDeque<>();
    private static long epoch=0, lastGoodAt=0, sampledAt=0;
    private static boolean running=false;
    private static JSONObject latest=null;
    private static String error="";
    private static PendingControl command=null;
    private static String controlMessage="",controlLevel="";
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
    private MonitorState() {}
    static synchronized String requestControl(long token,ControlPolicy.Action action,String file,double duration,long shownAt){
        long now=System.currentTimeMillis();
        if(!isCurrent(token)||latest==null||now-sampledAt>15000||sampledAt>now)
            return "No hay una lectura reciente de la impresora.";
        if(shownAt<=0||shownAt>now||now-shownAt>30000)
            return "La lectura anterior ya es antigua. Comprueba el estado y vuelve a confirmar.";
        if(command!=null)return "Hay otra orden pendiente. Espera la confirmación.";
        String reason=ControlPolicy.allowed(action,latest,file,duration);
        if(!reason.isEmpty())return reason;
        command=new PendingControl(token,action,file,duration,System.nanoTime()/1000000L);
        controlMessage=ControlPolicy.label(action)+" · comprobando estado actual…";controlLevel="pending";
        return "";
    }
    static synchronized PendingControl pending(long token){
        return command!=null&&isCurrent(token)&&command.token==token?command:null;
    }
    static synchronized boolean isPending(PendingControl p){return p!=null&&command==p&&isCurrent(p.token);}
    static synchronized void sent(PendingControl p,boolean ack){
        if(!isPending(p))return;
        p.sentAt=System.nanoTime()/1000000L;
        controlMessage=ack?"Orden recibida por la impresora; comprobando el resultado…":"No se pudo confirmar el envío; comprobando el resultado…";
        controlLevel="pending";
    }
    static synchronized void finish(PendingControl p,String msg,String level){
        if(!isPending(p))return;
        command=null;controlMessage=msg;controlLevel=level;
    }
    private static void observeCommand(JSONObject data){
        if(command==null||command.sentAt==0)return;
        if(ControlPolicy.verified(command.action,data,command.file,command.duration)){
            controlMessage=ControlPolicy.label(command.action)+" · confirmado por lectura de estado.";controlLevel="success";command=null;
        }else if(System.nanoTime()/1000000L-command.sentAt>=25000){
            controlMessage="Resultado no confirmado. Comprueba la pantalla física; no se ha repetido la orden.";controlLevel="error";command=null;
        }
    }
    private static void abandon(){
        if(command!=null){controlMessage="Monitor interrumpido: resultado de la orden no confirmado. Consulta la impresora.";controlLevel="error";command=null;}
    }

    static synchronized boolean isRunning(){return running;}
    static synchronized boolean isCurrent(long token){return running && epoch==token;}

    static synchronized long begin(){
        abandon();
        epoch++;
        running=true;
        latest=null;
        sampledAt=0;
        error="";
        return epoch;
    }
    static synchronized void clear(){
        abandon();
        controlMessage=controlLevel="";
        epoch++;
        running=false;
        latest=null;
        lastGoodAt=sampledAt=0;
        error="";
        history.clear();
    }
    static synchronized void stop(long token){
        if(epoch!=token)return;
        stop();
    }
    static synchronized void stop(){
        abandon();
        if(running && !history.isEmpty())try{history.addLast(new JSONObject().put("t",System.currentTimeMillis()).put("n",JSONObject.NULL).put("b",JSONObject.NULL));}catch(Exception ignored){}
        epoch++;
        running=false;
        latest=null;
        sampledAt=0;
        error="";
    }
    static synchronized void startFailed(String message){
        stop();
        error=message;
    }
    /** The nozzle feeding the job: on multi-toolhead printers rightTemp mirrors toolhead 1, not the active one. */
    static Object nozzle(JSONObject d){
        if(d!=null&&d.optDouble("nozzleCnt",0)>1){
            org.json.JSONArray temps=d.optJSONArray("nozzleTemps");
            JSONObject station=d.optJSONObject("matlStationInfo");
            int slot=station==null?0:station.optInt("currentSlot",0);
            if(temps!=null&&slot>=1&&slot<=temps.length()){
                double n=temps.optDouble(slot-1,Double.NaN);
                return Double.isFinite(n)&&n>=0&&n<=500?(Object)n:JSONObject.NULL;
            }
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
    static synchronized void record(long token, PrinterClient.Result result, long now){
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
    private static void prune(long now){
        while(!history.isEmpty() && (history.size()>400||history.peekFirst().optLong("t")<now-WINDOW_MS))
            history.removeFirst();
    }
    static synchronized String snapshot(boolean enabled){
        long now=System.currentTimeMillis();
        prune(now);
        JSONArray points=new JSONArray();
        for(JSONObject point:history)points.put(point);
        try{
            return new JSONObject().put("enabled",enabled).put("running",running)
                .put("latest",latest==null?JSONObject.NULL:latest).put("error",error)
                .put("sampledAt",sampledAt).put("lastGoodAt",lastGoodAt)
                .put("history",points).put("controlBusy",command!=null).put("controlMessage",controlMessage).put("controlLevel",controlLevel).toString();
        }catch(Exception ignored){return "{}";}
    }
}
