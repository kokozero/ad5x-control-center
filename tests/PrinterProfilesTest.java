// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

public final class PrinterProfilesTest {
  private static void ck(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  static final class Memory {
    final Map<String,Object> data=new HashMap<>();
    boolean fail=false;
    final SharedPreferences prefs=(SharedPreferences)Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),new Class[]{SharedPreferences.class},(p,m,a)->{
      switch(m.getName()){
        case "contains": return data.containsKey(a[0]);
        case "getString": case "getBoolean": return data.getOrDefault(a[0],a[1]);
        case "edit": {
          Map<String,Object> changes=new HashMap<>();
          return Proxy.newProxyInstance(SharedPreferences.Editor.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(e,em,ea)->{
            switch(em.getName()){
              case "putString": case "putBoolean": changes.put((String)ea[0],ea[1]);return e;
              case "remove": changes.put((String)ea[0],null);return e;
              case "commit": if(fail)return false;for(Map.Entry<String,Object> ent:changes.entrySet())if(ent.getValue()==null)data.remove(ent.getKey());else data.put(ent.getKey(),ent.getValue());return true;
              default: throw new UnsupportedOperationException(em.getName());
            }
          });
        }
        default: throw new UnsupportedOperationException(m.getName());
      }
    });
  }
  static final class FakeBox implements PinVault.Box {
    boolean broken=false;int n=0;
    public String seal(String s)throws Exception{if(broken)throw new Exception();return (n++)+":"+new StringBuilder(s).reverse();}
    public String open(String s)throws Exception{if(broken)throw new Exception();return new StringBuilder(s.substring(s.indexOf(':')+1)).reverse().toString();}
  }
  private static boolean leaks(Memory m,String pin){return m.data.values().toString().contains(pin)||m.data.containsKey("pin");}
  public static void main(String[] args) throws Exception {
    FakeBox box=new FakeBox();PinVault.box=box;
    Memory m=new Memory();m.data.put("ip","192.168.1.50");m.data.put("serial","SN-legacy");m.data.put("pin","TESTPIN");m.data.put("monitorEnabled",false);m.data.put("awake",false);m.data.put("alertsEnabled",false);m.data.put("uiLanguage","es");
    List<PrinterProfiles.Profile> list=PrinterProfiles.list(m.prefs);
    ck(list.size()==1,"legacy migrates");PrinterProfiles.Profile p=list.get(0);
    ck(p.ip.equals("192.168.1.50")&&p.sn.equals("SN-legacy")&&p.pin.equals("TESTPIN"),"credentials unchanged");
    ck(!leaks(m,"TESTPIN"),"migrated PIN is not stored as plain text");ck(!p.json().has("pin"),"PIN is not sent to the page");
    ck(m.data.get("serial").equals("SN-legacy")&&m.data.containsKey("printers"),"selected retained and serialized");
    ck(m.data.get("monitorEnabled").equals(false)&&m.data.get("awake").equals(false)&&m.data.get("alertsEnabled").equals(false)&&m.data.get("uiLanguage").equals("es"),"global preferences preserved");
    ck(PrinterProfiles.list(m.prefs).size()==1,"migration idempotent");
    ck(PrinterProfiles.save(m.prefs,"","Creator","192.168.1.51"," sn-new ","TEST2",false,false).isEmpty(),"second profile saved");
    ck(PrinterProfiles.list(m.prefs).size()==2,"first retained");
    ck(PrinterProfiles.select(m.prefs,"SN-legacy"),"legacy selectable");
    ck(PrinterProfiles.save(m.prefs,"SN-legacy","Taller","192.168.1.50","SN-legacy","TESTPIN",false,false).isEmpty(),"rename legacy");
    ck(PrinterProfiles.find(m.prefs,"SN-legacy").name.equals("Taller"),"name persisted");
    ck(PrinterProfiles.save(m.prefs,"SN-legacy","Taller","192.168.1.50","SN-legacy","",false,false).isEmpty()&&PrinterProfiles.find(m.prefs,"SN-legacy").pin.equals("TESTPIN"),"blank PIN keeps the saved one");
    ck(!PrinterProfiles.save(m.prefs,"","Otra","192.168.1.60","SN-x","",false,false).isEmpty(),"new printer needs a PIN");
    ck(!PrinterProfiles.save(m.prefs,"","Dup","192.168.1.50","SN-dupe","TEST",false,false).isEmpty(),"duplicate IP rejected");
    ck(!PrinterProfiles.save(m.prefs,"SN-NEW","Creator","192.168.1.51","sn-LEGACY","",false,false).isEmpty(),"correction cannot take another printer's serial");
    ck(PrinterProfiles.save(m.prefs,"SN-NEW","Creator","192.168.1.51","sn-fixed","",false,false).isEmpty(),"mistyped serial corrected");
    PrinterProfiles.Profile fixed=PrinterProfiles.find(m.prefs,"SN-FIXED");
    ck(fixed!=null&&fixed.pin.equals("TEST2")&&PrinterProfiles.find(m.prefs,"SN-NEW")==null&&PrinterProfiles.list(m.prefs).size()==2&&m.data.get("serial").equals("SN-FIXED"),"corrected printer keeps its PIN and replaces the old entry");
    ck(!PrinterProfiles.save(m.prefs,"SN-GONE","X","192.168.1.70","SN-X","P",false,false).isEmpty(),"unknown printer cannot be edited");
    ck(PrinterProfiles.save(m.prefs,"SN-FIXED","Creator","192.168.1.51","SN-NEW","",false,false).isEmpty(),"corrected back");
    ck(PrinterProfiles.remove(m.prefs,"SN-NEW")&&PrinterProfiles.list(m.prefs).size()==1,"delete only selected profile");
    Memory incomplete=new Memory();incomplete.data.put("ip","192.168.1.50");incomplete.data.put("serial","SN-incomplete");
    ck(PrinterProfiles.list(incomplete.prefs).isEmpty()&&incomplete.data.containsKey("ip")&&incomplete.data.containsKey("serial"),"incomplete legacy not erased");
    Memory failure=new Memory();failure.data.put("ip","192.168.1.50");failure.data.put("serial","SN-legacy");failure.data.put("pin","TESTPIN");failure.fail=true;
    ck(PrinterProfiles.list(failure.prefs).size()==1&&!failure.data.containsKey("printers")&&failure.data.containsKey("pin"),"migration write failure retains legacy");
    failure.fail=false;ck(PrinterProfiles.list(failure.prefs).size()==1&&failure.data.containsKey("printers"),"retry migration succeeds");
    // Update from multi5: plain-text PINs in both places.
    String multi5="[{\"name\":\"A\",\"ip\":\"192.168.1.50\",\"serial\":\"S1\",\"pin\":\"PINUNO\"},{\"name\":\"B\",\"ip\":\"192.168.1.51\",\"serial\":\"S2\",\"pin\":\"PINDOS\"}]";
    Memory up=new Memory();up.data.put("printers",multi5);up.data.put("serial","S2");up.data.put("ip","192.168.1.51");up.data.put("pin","PINDOS");up.data.put("monitorEnabled",false);
    box.broken=true;PrinterProfiles.secure(up.prefs);
    ck(PrinterProfiles.list(up.prefs).size()==2&&PrinterProfiles.find(up.prefs,"S1").pin.equals("PINUNO"),"broken Keystore loses nothing");
    ck(!PrinterProfiles.save(up.prefs,"","C","192.168.1.52","S3","PINTRES",false,false).isEmpty()&&!leaks(up,"PINTRES"),"new PIN is never stored as plain text");
    box.broken=false;PrinterProfiles.secure(up.prefs);
    ck(!leaks(up,"PINUNO")&&!leaks(up,"PINDOS"),"multi5 PINs encrypted");
    ck(PrinterProfiles.list(up.prefs).size()==2&&PrinterProfiles.find(up.prefs,"S1").pin.equals("PINUNO")&&PrinterProfiles.find(up.prefs,"S2").pin.equals("PINDOS"),"multi5 printers kept");
    ck(up.data.get("serial").equals("S2")&&up.data.get("monitorEnabled").equals(false),"selection and monitor kept");
    String stored=(String)up.data.get("printers");PrinterProfiles.secure(up.prefs);
    ck(stored.equals(up.data.get("printers")),"encrypting is idempotent");
    // Lost key: printers stay listed without a PIN and recover when it is entered again.
    Memory lost=new Memory();lost.data.put("printers","[{\"name\":\"A\",\"ip\":\"192.168.1.50\",\"serial\":\"S1\",\"pinEnc\":\"lost:ANIP\"}]");lost.data.put("serial","S1");
    box.broken=true;ck(PrinterProfiles.list(lost.prefs).size()==1&&PrinterProfiles.find(lost.prefs,"S1").pin.isEmpty(),"printer kept when its PIN is unreadable");
    box.broken=false;ck(PrinterProfiles.save(lost.prefs,"S1","A","192.168.1.50","S1","NUEVO",false,false).isEmpty()&&PrinterProfiles.find(lost.prefs,"S1").pin.equals("NUEVO"),"PIN entered again");
    Memory bad=new Memory();bad.data.put("printers","[{\"name\":\"rota\"},7,{\"name\":\"B\",\"ip\":\"192.168.1.51\",\"serial\":\"S2\",\"pin\":\"PINDOS\"}]");
    ck(PrinterProfiles.list(bad.prefs).size()==1&&PrinterProfiles.find(bad.prefs,"S2")!=null,"damaged entries do not hide the others");
    System.out.println("PrinterProfilesTest PASS: encryption, upgrade, persistence, isolation, duplicate rejection and failed write");
  }
}
