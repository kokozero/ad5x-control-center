// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;

final class WorkshopStore {
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("ad5x_workshop",Context.MODE_PRIVATE);}
    static String get(Context c,String sn){return prefs(c).getString(MonitorService.key(sn),"{}");}
    static String save(Context c,String sn,String raw){
        if(sn.isEmpty())return "Configura primero la impresora.";
        if(raw==null||raw.length()>60000)return "Datos demasiado grandes.";
        try{
            JSONObject data=new JSONObject(raw);
            return prefs(c).edit().putString(MonitorService.key(sn),data.toString()).commit()?"":"No se pudo guardar.";
        }catch(Exception e){return "Datos no válidos.";}
    }
    static boolean remind(Context c,String key,double seconds){
        try{
            SharedPreferences p=prefs(c);
            JSONObject m=new JSONObject(p.getString(key,"{}")).optJSONObject("maintenance");
            if(m==null)m=new JSONObject();
            double base=m.optDouble("base",0),prior=m.optDouble("prior",0),limit=m.optDouble("limit",1000);
            if(!Double.isFinite(base)||!Double.isFinite(prior)||!Double.isFinite(limit)||base<0||prior<0||limit<1)return false;
            String sig=base+":"+prior+":"+limit+":"+m.optString("done","");
            if(prior+Math.max(0,seconds-base)/3600<limit||sig.equals(p.getString(key+"_reminder","")))return false;
            return p.edit().putString(key+"_reminder",sig).commit();
        }catch(Exception e){return false;}
    }
}
