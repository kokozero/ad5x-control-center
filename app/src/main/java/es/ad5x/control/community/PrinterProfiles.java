// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

final class PrinterProfiles {
    static final int LIMIT=12;
    static final class Profile {
        final String name,ip,sn,pin,sealed; // sealed: encrypted PIN as stored, null while it is still plain text
        Profile(String name,String ip,String sn,String pin,String sealed){this.name=name;this.ip=ip;this.sn=sn;this.pin=pin;this.sealed=sealed;}
        boolean same(Profile p){return p!=null&&ip.equals(p.ip)&&sn.equals(p.sn)&&pin.equals(p.pin);}
        JSONObject json() throws Exception{return new JSONObject().put("name",name).put("ip",ip).put("serial",sn);}
    }
    static synchronized List<Profile> list(SharedPreferences prefs){
        List<Profile> result=new ArrayList<>();
        if(!prefs.contains("printers")){
            String ip=prefs.getString("ip",""),sn=prefs.getString("serial",""),pin=prefs.getString("pin","");
            if(PrinterClient.localIp(ip)&&PrinterClient.credentials(sn,pin))result.add(new Profile("AD5X",ip,sn,pin,null));
            if(!result.isEmpty())persist(prefs,result,sn,null,null,false);
            // No valid legacy profile: do not remove partially saved credentials.
            return result;
        }
        try{
            JSONArray a=new JSONArray(prefs.getString("printers","[]"));
            for(int i=0;i<a.length()&&result.size()<LIMIT;i++)try{ // one damaged entry must not hide the others
                JSONObject o=a.getJSONObject(i);
                String sealed=o.isNull("pinEnc")?null:o.getString("pinEnc");
                Profile p=new Profile(o.optString("name","AD5X"),o.getString("ip"),o.getString("serial"),sealed==null?o.getString("pin"):PinVault.open(sealed),sealed);
                // An unreadable encrypted PIN keeps its printer listed, so the user can enter the PIN again.
                if(PrinterClient.localIp(p.ip)&&PrinterClient.credentials(p.sn,sealed==null?p.pin:sealed.substring(0,1)))result.add(p);
            }catch(Exception ignored){}
        }catch(Exception ignored){}
        return result;
    }
    /** Encrypts PINs saved by earlier versions. If the Keystore fails, the stored data stays as it was. */
    static synchronized void secure(SharedPreferences prefs){
        List<Profile> a=list(prefs);
        boolean plain=prefs.contains("pin")&&prefs.contains("printers");
        for(Profile p:a)plain|=p.sealed==null;
        if(plain&&!a.isEmpty())persist(prefs,a,prefs.getString("serial",""),null,null,false);
    }
    static synchronized Profile find(SharedPreferences prefs,String sn){
        for(Profile p:list(prefs))if(p.sn.equals(sn))return p;return null;
    }
    static synchronized boolean matches(SharedPreferences prefs,Profile p){return p.same(find(prefs,p.sn));}
    static synchronized boolean select(SharedPreferences prefs,String sn){
        List<Profile> a=list(prefs);
        for(Profile p:a)if(p.sn.equals(sn))return persist(prefs,a,sn,null,null,false);
        return false;
    }
    /** Printers compare the serial number literally and always show it in capitals. A saved one is left as it is. */
    static String serial(String editing,String typed){
        typed=typed.trim();return typed.equals(editing)?typed:typed.toUpperCase(java.util.Locale.ROOT);
    }
    static synchronized String save(SharedPreferences prefs,String editing,String name,String ip,String sn,String pin,boolean awake,boolean alerts){
        name=name.trim();ip=ip.trim();sn=serial(editing,sn);pin=pin.trim();
        if(name.isEmpty()||name.length()>48)return "Introduce un nombre (1-48 caracteres).";
        if(!PrinterClient.localIp(ip))return "Introduce una IP privada IPv4 válida (por ejemplo 192.168.1.50).";
        List<Profile> a=list(prefs);int index=-1;String sealed=null;
        if(pin.isEmpty())for(Profile p:a)if(p.sn.equals(editing)){pin=p.pin;sealed=p.sealed;} // left blank: keep the saved PIN
        if(!PrinterClient.credentials(sn,pin))return "Introduce el número de serie y el PIN completos.";
        for(int i=0;i<a.size();i++){
            Profile p=a.get(i);
            if(p.sn.equals(editing)){index=i;continue;}
            if(p.sn.equalsIgnoreCase(sn)||p.ip.equals(ip))return "Ya existe una impresora con esa IP o número de serie.";
        }
        if(!editing.isEmpty()&&index<0)return "Para otro número de serie, añade una impresora nueva.";
        if(index<0&&a.size()>=LIMIT)return "Máximo de 12 impresoras.";
        if(sealed==null)sealed=PinVault.seal(pin);
        if(sealed==null)return "No se pudo guardar la configuración."; // never store a new PIN as plain text
        Profile p=new Profile(name,ip,sn,pin,sealed);
        if(index<0)a.add(p);else a.set(index,p);
        return persist(prefs,a,sn,awake,alerts,true)?"":"No se pudo guardar la configuración.";
    }
    static synchronized boolean remove(SharedPreferences prefs,String sn){
        List<Profile> a=list(prefs);boolean removed=false;
        for(int i=a.size()-1;i>=0;i--)if(a.get(i).sn.equals(sn)){a.remove(i);removed=true;}
        if(!removed)return false;
        String selected=prefs.getString("serial","");
        if(selected.equals(sn))selected=a.isEmpty()?"":a.get(0).sn;
        return persist(prefs,a,selected,null,null,false);
    }
    private static boolean persist(SharedPreferences prefs,List<Profile> a,String sn,Boolean awake,Boolean alerts,boolean enable){
        try{
            JSONArray array=new JSONArray();Profile selected=null;
            for(Profile p:a){
                String sealed=p.sealed!=null?p.sealed:PinVault.seal(p.pin);
                array.put(sealed!=null?p.json().put("pinEnc",sealed):p.json().put("pin",p.pin));
                if(p.sn.equals(sn))selected=p;
            }
            SharedPreferences.Editor e=prefs.edit().putString("printers",array.toString());
            e.remove("pin"); // plain-text copy kept by earlier versions
            if(selected==null)e.remove("serial").remove("ip");
            else e.putString("serial",selected.sn).putString("ip",selected.ip);
            if(awake!=null)e.putBoolean("awake",awake);
            if(alerts!=null)e.putBoolean("alertsEnabled",alerts);
            if(enable)e.putBoolean("monitorEnabled",true);
            if(a.isEmpty())e.putBoolean("monitorEnabled",false);
            return e.commit();
        }catch(Exception ignored){return false;}
    }
}