// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

final class PrinterClient {
    static final class Result {
        final JSONObject data;
        final String error;
        Result(JSONObject data, String error) { this.data=data; this.error=error; }
    }
    static boolean localIp(String ip) {
        if (ip == null || !ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false;
        String[] parts = ip.split("\\.");
        int[] n = new int[4];
        for (int i=0;i<4;i++) {
            n[i] = Integer.parseInt(parts[i]);
            if (n[i] > 255 || (parts[i].length() > 1 && parts[i].startsWith("0"))) return false;
        }
        return n[0]==10 || (n[0]==172 && n[1]>=16 && n[1]<=31) || (n[0]==192 && n[1]==168);
    }
    static boolean credentials(String sn, String pin) {
        return sn != null && pin != null && sn.length() > 0 && sn.length() <= 100 && pin.length() > 0 && pin.length() <= 50;
    }
    static Result fetch(String ip, String sn, String pin) {
        return request(ip,sn,pin,"/detail",null);
    }
    /** Grams per colour of one stored file. Read-only; empty data means the printer does not report them reliably. */
    static Result tools(String ip,String sn,String pin,String file){
        Result list=request(ip,sn,pin,"/gcodeList",null);
        if(list.data==null)return list;
        JSONObject plan=toolPlan(list.data,file);
        return new Result(plan==null?new JSONObject():plan,"");
    }
    private static double number(JSONObject o,String k,double max){
        Object v=o.opt(k);if(!(v instanceof Number))return -1;
        double n=((Number)v).doubleValue();return Double.isFinite(n)&&n>=0&&n<=max?n:-1;
    }
    static String material(JSONObject o){
        Object v=o.opt("materialName");if(!(v instanceof String))return "";
        String s=((String)v).trim();return s.length()>24?s.substring(0,24):s;
    }
    static String color(JSONObject o){
        Object v=o.opt("materialColor");
        return v instanceof String&&((String)v).matches("#[0-9a-fA-F]{6}")?((String)v).toUpperCase(java.util.Locale.ROOT):"";
    }
    /** Untrusted input: anything malformed, or two different files with the same name, gives null. */
    static JSONObject toolPlan(JSONObject root,String file){
        JSONArray files=root.optJSONArray("gcodeListDetail");JSONObject found=null;
        if(files==null||file.isEmpty())return null;
        try{
            for(int i=0;i<files.length();i++){
                JSONObject f=files.optJSONObject(i);
                if(f==null||!file.equals(f.optString("gcodeFileName","").trim()))continue;
                JSONArray in=f.optJSONArray("gcodeToolDatas"),out=new JSONArray();
                if(in==null||in.length()<1||in.length()>4)return null;
                int used=0;
                for(int j=0;j<in.length();j++){
                    JSONObject t=in.optJSONObject(j);if(t==null)return null;
                    double id=number(t,"toolId",3),grams=number(t,"filamentWeight",100000),slot=number(t,"slotId",4);
                    if(id<0||id!=Math.rint(id)||grams<0||(used&1<<(int)id)!=0)return null;
                    used|=1<<(int)id;
                    if(grams>0)out.put(new JSONObject().put("t",(int)id+1).put("g",grams).put("s",slot>0&&slot==Math.rint(slot)?(int)slot:0).put("m",material(t)).put("c",color(t)));
                }
                if(out.length()==0)return null;
                JSONObject plan=new JSONObject().put("tools",out);
                double total=number(f,"totalFilamentWeight",100000);
                if(total>0)plan.put("total",total);
                if(Boolean.FALSE.equals(f.opt("useMatlStation")))plan.put("ifs",false);
                if(found!=null&&!found.toString().equals(plan.toString()))return null;
                found=plan;
            }
        }catch(Exception ex){return null;}
        return found;
    }
    static Result control(String ip,String sn,String pin,ControlPolicy.Action action){
        try{return request(ip,sn,pin,"/control",ControlPolicy.payload(action));}
        catch(Exception ex){return new Result(null,"No se pudo preparar la orden.");}
    }
    private static Result request(String ip, String sn, String pin, String route, JSONObject payload) {
        HttpURLConnection conn = null;
        try {
            // Fixed local destination and three allowlisted routes. Never follow redirects.
            if(!localIp(ip)||!credentials(sn,pin))return new Result(null,"Datos de conexión no válidos.");
            conn = VpnRoute.open(new URL("http://" + ip + ":8898"+route));
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(3500);
            conn.setReadTimeout(3500);
            conn.setUseCaches(false);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type","application/json; charset=utf-8");
            JSONObject requestBody=new JSONObject().put("serialNumber",sn).put("checkCode",pin);
            if(payload!=null)requestBody.put("payload",payload);
            byte[] body=requestBody.toString().getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(body.length);
            try(OutputStream out=conn.getOutputStream()) { out.write(body); }
            int http=conn.getResponseCode();
            if (http != 200) { return new Result(null,"Respuesta HTTP " + http + ". Comprueba la red local y el firmware."); }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try(InputStream in = conn.getInputStream()) {
                byte[] chunk=new byte[4096]; int count,total=0;
                int limit="/gcodeList".equals(route)?2*1024*1024:512*1024; // one entry per stored file
                long deadline=android.os.SystemClock.elapsedRealtime()+5000;
                while((count=in.read(chunk))!=-1) {
                    total+=count;
                    if(total>limit || android.os.SystemClock.elapsedRealtime()>deadline) throw new java.io.IOException();
                    buffer.write(chunk,0,count);
                }
            }
            JSONObject root = new JSONObject(new String(buffer.toByteArray(),StandardCharsets.UTF_8));
            int code=root.optInt("code", Integer.MIN_VALUE);
            if(code != 0) {
                String message;
                if(code==1) message="La impresora ha rechazado el número de serie o PIN.";
                else if(code==-2) message="Activa el modo Solo LAN en la impresora.";
                else if(code==-1) message="La impresora no acepta esta consulta. Revisa los datos o el firmware.";
                else message="La impresora respondió con un código no reconocido.";
                return new Result(null,message);
            }
            if(payload!=null)return new Result(new JSONObject().put("ack",true),"");
            if("/gcodeList".equals(route))return new Result(root,"");
            JSONObject detail=root.optJSONObject("detail");
            if(detail==null || detail.optString("status","").isEmpty()) { return new Result(null,"Respuesta inesperada. Puede ser una variante de firmware."); }
            // Avoid forwarding unrelated registration codes and identifiers into the UI.
            JSONObject safe=new JSONObject();
            String[] fields={"status","printFileName","printProgress","estimatedTime","printDuration","printLayer","targetPrintLayer","rightTemp","rightTargetTemp","platTemp","platTargetTemp","coolingFanSpeed","printSpeedAdjust","errorCode","firmwareVersion","matlStationInfo","jobID","estimatedRightWeight","nozzleCnt","nozzleTemps","nozzleTargetTemps","model","pid"};
            for(String field:fields) if(detail.has(field)) safe.put(field,detail.get(field));
            return new Result(safe,"");
        } catch(VpnRoute.Blocked ex) { return new Result(null,VpnRoute.BLOCKED); }
        catch(SocketTimeoutException ex) { return new Result(null,"Tiempo de espera agotado. Comprueba que la impresora está encendida y en tu wifi."); }
        catch(Exception ex) { return new Result(null,"No se pudo consultar la impresora. Revisa la IP, la red y el modo Solo LAN."); }
        finally { if(conn!=null) conn.disconnect(); }
    }
}
