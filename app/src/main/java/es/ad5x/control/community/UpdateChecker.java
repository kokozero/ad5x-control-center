// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import android.content.SharedPreferences;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;
import javax.net.ssl.HttpsURLConnection;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Opt-in public release metadata check. No credentials, APK downloads, or printer access. */
final class UpdateChecker {
    static final String RELEASES = "https://github.com/kokozero/ad5x-control-center/releases";
    private static final String API = "https://api.github.com/repos/kokozero/ad5x-control-center/releases?per_page=30";
    private static final long DAILY = 24L*60*60*1000, MANUAL_GAP=10000;
    private final SharedPreferences prefs;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private boolean busy=false, closed=false;
    UpdateChecker(SharedPreferences prefs){this.prefs=prefs;}
    synchronized boolean enabled(){return prefs.getBoolean("autoCheck",false);}
    synchronized void setEnabled(boolean enabled){prefs.edit().putBoolean("autoCheck",enabled).apply();}
    static boolean due(long now,long last,boolean manual){
        return last<=0||now<last||now-last>=(manual?MANUAL_GAP:DAILY);
    }
    synchronized boolean request(boolean manual){
        if(closed||busy||(!manual&&!enabled()))return false;
        long now=System.currentTimeMillis();
        if(!due(now,prefs.getLong("lastAttempt",0),manual))return false;
        busy=true;
        prefs.edit().putLong("lastAttempt",now).apply();
        try{
            worker.execute(new Runnable(){public void run(){
                String tag="",status="error";
                try{tag=fetch();status=tag.isEmpty()?"none":"found";}catch(Exception ignored){}
                complete(status,tag);
            }});
        }catch(RuntimeException ex){busy=false;return false;}
        return true;
    }
    private synchronized void complete(String status,String tag){
        busy=false;
        if(!closed)prefs.edit().putString("lastStatus",status).putString("lastTag",tag)
            .putLong("lastChecked",System.currentTimeMillis()).apply();
    }
    synchronized String snapshot(){
        String tag=prefs.getString("lastTag","");
        if(ReleaseVersion.parse(tag)==null)tag="";
        String state=prefs.getString("lastStatus","idle");
        if("found".equals(state))state=tag.isEmpty()?"none":ReleaseVersion.newer(tag)?"available":"current";
        if(!"available".equals(state)&&!"current".equals(state)&&!"none".equals(state)&&!"error".equals(state))state="idle";
        try{return new JSONObject().put("enabled",enabled()).put("busy",busy).put("status",state)
            .put("current",ReleaseVersion.CURRENT).put("tag",tag).put("checkedAt",prefs.getLong("lastChecked",0))
            .put("retryAllowed",!busy&&due(System.currentTimeMillis(),prefs.getLong("lastAttempt",0),true)).toString();}
        catch(Exception ignored){return "{}";}
    }
    synchronized void close(){closed=true;worker.shutdownNow();}
    private static String fetch() throws Exception {
        HttpsURLConnection c=(HttpsURLConnection)new URL(API).openConnection();
        try{
            c.setInstanceFollowRedirects(false);
            c.setRequestMethod("GET");
            c.setConnectTimeout(5000);c.setReadTimeout(5000);
            c.setUseCaches(false);
            c.setRequestProperty("Accept","application/vnd.github+json");
            c.setRequestProperty("User-Agent","AD5X-Control-Center-Community");
            if(c.getResponseCode()!=200)throw new java.io.IOException("Release endpoint unavailable");
            ByteArrayOutputStream buffer=new ByteArrayOutputStream();
            long until=SystemClock.elapsedRealtime()+7000;
            try(InputStream in=c.getInputStream()){
                byte[] bytes=new byte[4096];int n;
                while((n=in.read(bytes))!=-1){
                    if(Thread.currentThread().isInterrupted()||buffer.size()+n>1024*1024||SystemClock.elapsedRealtime()>until)
                        throw new java.io.IOException("Response limit");
                    buffer.write(bytes,0,n);
                }
            }
            return ReleaseVersion.latest(new JSONArray(new String(buffer.toByteArray(),StandardCharsets.UTF_8)));
        }finally{c.disconnect();}
    }
}
