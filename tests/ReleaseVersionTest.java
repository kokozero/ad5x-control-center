// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
import org.json.JSONArray;
import org.json.JSONObject;
public class ReleaseVersionTest {
    private static void ck(boolean test,String what){if(!test)throw new AssertionError(what);}
    private static JSONObject row(String tag,boolean draft,boolean apk) throws Exception {
        JSONArray assets=new JSONArray();
        if(apk)assets.put(new JSONObject().put("name",ReleaseVersion.PREFIX+tag+".apk").put("state","uploaded").put("size",1234));
        return new JSONObject().put("draft",draft).put("tag_name",tag).put("assets",assets);
    }
    public static void main(String[] args) throws Exception {
        ck(ReleaseVersion.newer("v0.6.0-ce.4"),"later candidate");
        ck(ReleaseVersion.newer("v0.6.0"),"stable newer than candidate");
        ck(ReleaseVersion.newer("v0.10.0-ce.1"),"numeric comparison");
        ck(!ReleaseVersion.newer("v0.5.0-ce.99"),"older");
        ck(!ReleaseVersion.newer(ReleaseVersion.CURRENT),"same");
        for(String invalid:new String[]{"v0.6.0-ce.0","v01.2.3","v1.2.3-beta","v1.2.3-ce.1/other","https://bad.invalid/v9.0.0","v9999999.2.3"}){
            ck(ReleaseVersion.parse(invalid)==null,"reject malformed "+invalid);
        }
        JSONArray list=new JSONArray().put(row("v0.9.0-ce.1",true,true))
            .put(row("v0.8.0-ce.1",false,false)).put(row("v0.6.0-ce.4",false,true))
            .put(row("v0.7.0-ce.1",false,true)).put(row("v0.5.0-ce.1",false,true))
            .put(row("v9.9.9-ce.1/@",false,true));
        ck("v0.7.0-ce.1".equals(ReleaseVersion.latest(list)),"choose newest published valid APK");
        ck("".equals(ReleaseVersion.latest(new JSONArray().put(row("v1.0.0-ce.1",false,false)))),"no APK");
        long now=200000000;
        ck(UpdateChecker.due(now,0,false),"first check");
        ck(!UpdateChecker.due(now,now-86399999,false),"daily bound");
        ck(UpdateChecker.due(now,now-86400000,false),"daily due");
        ck(!UpdateChecker.due(now,now-9999,true),"manual bound");
        ck(UpdateChecker.due(now,now-10000,true),"manual due");
        ck(UpdateChecker.due(now,now+1,false),"clock reset");
        System.out.println("ReleaseVersionTest PASS");
    }
}
