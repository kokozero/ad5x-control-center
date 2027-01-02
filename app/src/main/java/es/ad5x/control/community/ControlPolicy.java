// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
import org.json.JSONObject;

/** Fixed allowlist. No arbitrary G-code, free-form targets or unattended start. */
final class ControlPolicy {
    static final class Action {
        static final Action PAUSE=new Action("PAUSE","pause",0,0), RESUME=new Action("RESUME","continue",0,0),
            CANCEL=new Action("CANCEL","cancel",0,0), PLA=new Action("PLA","",210,50), PETG=new Action("PETG","",235,60),
            TPU=new Action("TPU","",230,40), COOL=new Action("COOL","",0,0);
        final String name,jobAction;final int nozzle,bed;
        Action(String name,String j,int n,int b){this.name=name;jobAction=j;nozzle=n;bed=b;}
        boolean isJob(){return !jobAction.isEmpty();}
        boolean isHeating(){return "PLA".equals(name)||"PETG".equals(name)||"TPU".equals(name);}
        boolean isAdjustment(){return "SPEED".equals(name)||"FAN".equals(name);}
    }
    static Action parse(String s){
        if(s==null)return null;
        for(Action a:new Action[]{Action.PAUSE,Action.RESUME,Action.CANCEL,Action.PLA,Action.PETG,Action.TPU,Action.COOL})
            if(a.name.equals(s))return a;
        try{
            String[] p=s.split(":",-1);
            if(p.length==2&&p[1].matches("[0-9]{1,3}")){
                int n=Integer.parseInt(p[1]);
                if(("SPEED".equals(p[0])&&n>=50&&n<=150)||("FAN".equals(p[0])&&n>=0&&n<=100))
                    return new Action(p[0],"",n,0);
            }
            if(p.length==3&&p[1].matches("[0-9]{1,3}")&&p[2].matches("[0-9]{1,2}")){
                int n=Integer.parseInt(p[1]),b=Integer.parseInt(p[2]);
                if(("PLA".equals(p[0])&&n>=180&&n<=230&&b<=65)||
                   ("PETG".equals(p[0])&&n>=210&&n<=260&&b<=85)||
                   ("TPU".equals(p[0])&&n>=200&&n<=245&&b<=65))
                    return new Action(p[0],"",n,b);
            }
        }catch(Exception ignored){}
        return null;
    }
    static String state(JSONObject d){return d==null||d.isNull("status")?"":d.optString("status","").toLowerCase(java.util.Locale.ROOT);}
    static String file(JSONObject d){return d==null||d.isNull("printFileName")?"":d.optString("printFileName","").trim();}
    static boolean paused(String s){return "pause".equals(s)||"paused".equals(s);}
    static boolean active(String s){return "printing".equals(s)||paused(s)||"pausing".equals(s)||"canceling".equals(s);}
    static double elapsed(JSONObject d){return d==null?Double.NaN:d.optDouble("printDuration",Double.NaN);}
    static boolean sameJob(JSONObject d,String expected,double priorDuration){
        if(expected==null||expected.isEmpty()||!expected.equals(file(d)))return false;
        double now=elapsed(d);
        return !(Double.isFinite(priorDuration)&&Double.isFinite(now)&&now+5<priorDuration);
    }
    /** Creator 5 Pro and other multi-toolhead printers: the quick presets only address one extruder. */
    static boolean multiToolhead(JSONObject d){
        double n=d==null?Double.NaN:d.optDouble("nozzleCnt",Double.NaN);
        org.json.JSONArray temps=d==null?null:d.optJSONArray("nozzleTemps");
        String model=d==null?"":d.optString("model","");
        return (Double.isFinite(n)&&n>1)||(temps!=null&&temps.length()>1)||model.matches("(?i).*creator\\s*5\\s*pro.*");
    }
    /** Commands are only verified on the AD5X. pid (hex text, 0x26) decides, then model; the IFS block only when neither is reported. */
    static boolean controllable(JSONObject d){
        if(d==null||multiToolhead(d))return false;
        String pid=d.isNull("pid")?"":d.optString("pid","").trim();
        if(!pid.isEmpty())return d.opt("pid") instanceof Number?d.optInt("pid")==38:pid.matches("(?i)(0x)?0*26");
        String model=d.isNull("model")?"":d.optString("model","").trim();
        if(!model.isEmpty())return model.matches("(?i)(flash\\s*forge\\s*)?(ad5x|adventurer\\s*5x)");
        return d.optJSONObject("matlStationInfo")!=null;
    }
    /** Away from home only the order that stops a failing print; nothing that heats or moves the printer unseen. */
    static boolean remote(Action a){return a==Action.PAUSE;}
    static String allowed(Action a,JSONObject d,String expected,double priorDuration){
        if(a==null||d==null)return "No hay datos recientes para ejecutar la orden.";
        if(!controllable(d))return "Solo monitorización: los controles de este modelo aún no están verificados. Usa la pantalla de la impresora.";
        String s=state(d);
        String e=d.isNull("errorCode")?"":d.optString("errorCode","").trim();
        if((a.isHeating()||a.isAdjustment()||a==Action.RESUME)&&!e.isEmpty()&&!"0".equals(e)&&!"0000".equals(e)&&!"E0000".equals(e))return "Hay un aviso de la impresora. Comprueba su pantalla antes de calentar o reanudar.";
        if(a.isAdjustment())return "printing".equals(s)&&sameJob(d,expected,priorDuration)?"":"El trabajo ha cambiado o no está imprimiendo.";
        if(a.isJob()){
            if(!sameJob(d,expected,priorDuration))return "El trabajo ha cambiado o no se ha identificado. No se envió ninguna orden.";
            if(a==Action.PAUSE&&"printing".equals(s))return "";
            if(a==Action.RESUME&&paused(s))return "";
            if(a==Action.CANCEL&&("printing".equals(s)||paused(s)))return "";
            return "La impresora ya no está en un estado compatible con esa acción.";
        }
        if(a.isHeating())return "ready".equals(s)?"":"El precalentamiento solo se habilita cuando la impresora está preparada y sin impresión.";
        if(a==Action.COOL){
            if("ready".equals(s))return "";
            if("heating".equals(s)&&file(d).isEmpty()&&d.optDouble("printProgress",Double.NaN)==0&&d.optDouble("printDuration",Double.NaN)==0)return "";
            return "Para no afectar una impresión, apaga los calentadores desde la pantalla física si el estado no es seguro.";
        }
        return "Acción no permitida.";
    }
    static JSONObject payload(Action a)throws Exception{
        if(a==null)throw new IllegalArgumentException();
        JSONObject args=new JSONObject();
        if(a.isJob())return new JSONObject().put("cmd","jobCtl_cmd").put("args",args.put("jobID","").put("action",a.jobAction));
        if(a.isAdjustment())return new JSONObject().put("cmd","printerCtl_cmd").put("args",args.put("SPEED".equals(a.name)?"speed":"coolingFan",a.nozzle));
        return new JSONObject().put("cmd","temperatureCtl_cmd")
            .put("args",args.put("rightNozzle",a.nozzle).put("platform",a.bed));
    }
    static boolean verified(Action a,JSONObject d,String expected,double priorDuration){
        if(d==null||a==null)return false;
        String s=state(d);
        if(a==Action.CANCEL)return "cancel".equals(s)&&(file(d).isEmpty()||file(d).equals(expected));
        // The job was checked just before sending; the elapsed time may be restated on pause or resume.
        if(a==Action.PAUSE)return paused(s)&&sameJob(d,expected,Double.NaN);
        if(a==Action.RESUME)return "printing".equals(s)&&sameJob(d,expected,Double.NaN);
        if(a.isAdjustment())return "printing".equals(s)&&sameJob(d,expected,priorDuration)&&Math.abs(d.optDouble("SPEED".equals(a.name)?"printSpeedAdjust":"coolingFanSpeed",Double.NaN)-a.nozzle)<=1;
        double n=d.optDouble("rightTargetTemp",Double.NaN),b=d.optDouble("platTargetTemp",Double.NaN);
        if(a==Action.COOL)return Double.isFinite(n)&&Double.isFinite(b)&&n<=0&&b<=0&&n>=-100&&b>=-100;
        return Math.abs(n-a.nozzle)<=1&&Math.abs(b-a.bed)<=1;
    }
    static String label(Action a){
        if(a==Action.PAUSE)return "Pausar";
        if(a==Action.RESUME)return "Reanudar";
        if(a==Action.CANCEL)return "Cancelar impresión";
        if(a==Action.COOL)return "Apagar calentadores";
        if(a.isAdjustment())return ("SPEED".equals(a.name)?"Velocidad":"Ventilador de capa")+" "+a.nozzle+" %";
        return "Precalentar "+a.name;
    }
}
