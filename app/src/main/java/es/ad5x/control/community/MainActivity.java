// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final String PAGE = "file:///android_asset/index.html";
    private WebView web;
    private final java.util.concurrent.ExecutorService camera=java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.concurrent.atomic.AtomicBoolean cameraBusy=new java.util.concurrent.atomic.AtomicBoolean(false);
    private SharedPreferences prefs;
    private SharedPreferences appearance;
    private UpdateChecker updates;
    private volatile boolean visible=false;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("local_printer", MODE_PRIVATE);
        appearance=getSharedPreferences("appearance", MODE_PRIVATE);
        updates=new UpdateChecker(getSharedPreferences("release_check", MODE_PRIVATE));
        getWindow().setStatusBarColor(Color.parseColor("#101820"));
        getWindow().setNavigationBarColor(Color.parseColor("#101820"));
        if (prefs.getBoolean("awake", true)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#101820"));
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setBlockNetworkLoads(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest req) {
                return !PAGE.equals(req.getUrl().toString());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView w, String url) { return !PAGE.equals(url); }
        });
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "NativePanel");
        setContentView(web);
        web.loadUrl(PAGE);
    }
    @Override protected void onResume() {
        super.onResume();
        visible=true;
        if(prefs.getBoolean("monitorEnabled",true)&&configured()){
            startMonitor(false);
            maybeRequestNotifications();
        }
        if (web != null) { web.onResume(); web.evaluateJavascript("window.panelVisibility && window.panelVisibility(true)", null); }
    }
    @Override protected void onPause() {
        visible=false;
        if (web != null) { web.evaluateJavascript("window.panelVisibility && window.panelVisibility(false)", null); web.onPause(); }
        super.onPause();
    }
    @Override protected void onDestroy() {
        camera.shutdownNow();
        if(updates!=null)updates.close();
        if (web != null) { web.removeJavascriptInterface("NativePanel"); web.destroy(); web = null; }
        super.onDestroy();
    }
    private boolean configured(){
        return PrinterClient.localIp(prefs.getString("ip","")) &&
            PrinterClient.credentials(prefs.getString("serial",""),prefs.getString("pin",""));
    }
    private void startMonitor(boolean restart){
        if(!visible||!configured()||!prefs.getBoolean("monitorEnabled",true))return;
        if(!restart&&MonitorState.isRunning())return;
        try{ startForegroundService(new Intent(this,MonitorService.class)); }
        catch(RuntimeException ex){ MonitorState.startFailed("Android no ha permitido iniciar el monitor. Pulsa Iniciar monitor para reintentarlo."); }
    }
    private void stopMonitor(){
        MonitorState.stop();
        stopService(new Intent(this,MonitorService.class));
    }
    private void maybeRequestNotifications(){
        if(Build.VERSION.SDK_INT>=33&&visible&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!prefs.getBoolean("notificationPrompted",false)){
            prefs.edit().putBoolean("notificationPrompted",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},12);
        }
    }
        static String defaultUiLanguage(){
            java.util.Locale locale=java.util.Locale.getDefault();
            return "zh".equals(locale.getLanguage()) && ("Hans".equals(locale.getScript()) ||
                (locale.getScript().isEmpty() && ("CN".equals(locale.getCountry()) || "SG".equals(locale.getCountry())))) ? "zh":"es";
        }
    private class Bridge {
        @JavascriptInterface public String getUiLanguage(){return prefs.getString("uiLanguage",defaultUiLanguage());}
        @JavascriptInterface public void setUiLanguage(String language){
            prefs.edit().putString("uiLanguage","zh".equals(language)?"zh":"en".equals(language)?"en":"es").apply();
            runOnUiThread(new Runnable(){public void run(){MonitorService.refreshLanguage();}});
        }
        @JavascriptInterface public String getDashboardMode(){return "instrument".equals(prefs.getString("dashboardMode","normal"))?"instrument":"normal";}
        @JavascriptInterface public void setDashboardMode(String mode){prefs.edit().putString("dashboardMode","instrument".equals(mode)?"instrument":"normal").apply();}
        @JavascriptInterface public String getAppearance(){
            try{return new JSONObject().put("accent",appearance.getString("accent","mint"))
                .put("swap",appearance.getBoolean("swap",false)).put("graph",appearance.getBoolean("graph",true))
                .put("slots",appearance.getBoolean("slots",true)).toString();}
            catch(Exception ignored){return "{}";}
        }
        @JavascriptInterface public void saveAppearance(String accent,boolean swap,boolean graph,boolean slots){
            if(!"cyan".equals(accent)&&!"violet".equals(accent))accent="mint";
            appearance.edit().putString("accent",accent).putBoolean("swap",swap)
                .putBoolean("graph",graph).putBoolean("slots",slots).apply();
        }
        @JavascriptInterface public String getUpdateState(){return updates.snapshot();}
        @JavascriptInterface public void setAutoUpdates(boolean enabled){if(visible)updates.setEnabled(enabled);}
        @JavascriptInterface public boolean checkUpdates(boolean manual){return visible&&updates.request(manual);}
        @JavascriptInterface public void communityAction(final String action){
            if(!visible || action==null)return;
            runOnUiThread(new Runnable(){public void run(){
                if(!visible || isFinishing())return;
                final String project="https://github.com/kokozero/ad5x-control-center";
                boolean en="en".equals(getUiLanguage()), zh="zh".equals(getUiLanguage());
                Intent target;
                if("share".equals(action)){
                    Intent share=new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT,project);
                    target=Intent.createChooser(share,zh?"分享应用":en?"Share the app":"Compartir la aplicación");
                }else{
                    String url=project;
                    if("contribute".equals(action))url+="/blob/main/CONTRIBUTING.md";
                    else if("bug".equals(action)||"idea".equals(action)){
                        boolean bug="bug".equals(action);
                        String body=bug?(en?"Steps to reproduce:\n\nExpected:\n\nWhat happened:":"Pasos para reproducirlo:\n\nResultado esperado:\n\nQué ocurrió:")
                            :(en?"What would you like to do?\n\nHow would this help?":"¿Qué te gustaría hacer?\n\n¿En qué te ayudaría?");
                        if(zh)body=bug?"重现步骤：\n\n预期结果：\n\n实际结果：":"希望增加什么功能？\n\n它能解决什么问题？";
                        url+="/issues/new?title="+android.net.Uri.encode(zh?(bug?"[问题] ":"[建议] "):(bug?"[Bug] ":"[Idea] "))
                            +"&body="+android.net.Uri.encode(body);
                    }else if(!"project".equals(action))return;
                    target=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url));
                }
                try{startActivity(target);}
                catch(RuntimeException e){
                    android.widget.Toast.makeText(MainActivity.this,zh?"未找到兼容的应用":en?"No compatible app found":"No hay una aplicación compatible",android.widget.Toast.LENGTH_LONG).show();
                }
            }});
        }
        @JavascriptInterface public void openReleases(){
            if(!visible)return;
            runOnUiThread(new Runnable(){public void run(){
                if(!visible||isFinishing())return;
                try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(UpdateChecker.RELEASES)));}
                catch(RuntimeException ignored){}
            }});
        }
        @JavascriptInterface public String getConfig() {
            try {
                return new JSONObject().put("ip", prefs.getString("ip",""))
                    .put("serial", prefs.getString("serial","")).put("pin",prefs.getString("pin",""))
                    .put("awake",prefs.getBoolean("awake",true)).put("alerts",prefs.getBoolean("alertsEnabled",true)).toString();
            } catch (Exception ex) { return "{}"; }
        }
        @JavascriptInterface public String saveConfig(String ip, String sn, String pin, boolean awake, boolean alerts) {
            ip = ip.trim(); sn = sn.trim(); pin = pin.trim();
            if (!PrinterClient.localIp(ip)) return "Introduce una IP privada IPv4 válida (por ejemplo 192.168.1.50).";
            if (!PrinterClient.credentials(sn,pin)) return "Introduce el número de serie y el PIN completos.";
            final boolean changed=!ip.equals(prefs.getString("ip",""))||!sn.equals(prefs.getString("serial",""))||!pin.equals(prefs.getString("pin",""));
            boolean saved = prefs.edit().putString("ip",ip).putString("serial",sn).putString("pin",pin)
                .putBoolean("awake",awake).putBoolean("alertsEnabled",alerts).putBoolean("monitorEnabled",true).commit();
            if (!saved) return "No se pudo guardar la configuración.";
            if(changed)MonitorState.clear();
            final boolean keep = awake;
            runOnUiThread(new Runnable() { public void run() {
                if(keep) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                startMonitor(changed);maybeRequestNotifications();
            }});
            return "";
        }
        @JavascriptInterface public void forgetConfig() {
            prefs.edit().remove("ip").remove("serial").remove("pin").putBoolean("monitorEnabled",false).commit();
            MonitorState.clear();
            runOnUiThread(new Runnable(){public void run(){stopMonitor();}});
        }
        @JavascriptInterface public String getSnapshot(){
            return MonitorState.snapshot(prefs.getBoolean("monitorEnabled",true));
        }
        @JavascriptInterface public String getWorkshop(){return WorkshopStore.get(MainActivity.this,prefs.getString("serial",""));}
        @JavascriptInterface public String saveWorkshop(String data){return WorkshopStore.save(MainActivity.this,prefs.getString("serial",""),data);}
        @JavascriptInterface public double observedSeconds(){return MonitorService.observedSeconds(MainActivity.this,prefs.getString("serial",""));}
        @JavascriptInterface public boolean requestCamera(final int id){
            if(!visible||!configured()||!cameraBusy.compareAndSet(false,true))return false;
            final String ip=prefs.getString("ip","");
            try{camera.execute(new Runnable(){public void run(){
                String data="",error="";
                try{data=CameraClient.snapshot(ip);}catch(Exception e){error="No hay imagen de la cámara. Comprueba que esté instalada y activa.";}
                finally{cameraBusy.set(false);}
                final String result="window.cameraResult && window.cameraResult("+id+","+JSONObject.quote(data)+","+JSONObject.quote(error)+")";
                runOnUiThread(new Runnable(){public void run(){if(visible&&web!=null&&ip.equals(prefs.getString("ip","")))web.evaluateJavascript(result,null);}});
            }});return true;}catch(RuntimeException e){cameraBusy.set(false);return false;}
        }
        @JavascriptInterface public void openCamera(){
            final String ip=prefs.getString("ip","");
            if(!visible||!configured()||!PrinterClient.localIp(ip))return;
            runOnUiThread(new Runnable(){public void run(){try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("http://"+ip+":8080/?action=stream")));}catch(RuntimeException ignored){}}});
        }
        @JavascriptInterface public String getJobHistory(){
            return MonitorService.history(MainActivity.this,prefs.getString("serial",""));
        }
        @JavascriptInterface public String sendControl(String action,String file,double duration,long sampledAt){
            if(!visible)return "El panel debe estar visible para enviar una orden.";
            return MonitorService.submit(action,file,duration,sampledAt,new MonitorService.Permit(){
                public boolean canSend(){return visible&&!isFinishing()&&prefs.getBoolean("monitorEnabled",true);}
            });
        }
        @JavascriptInterface public void setMonitoring(final boolean enabled){
            if(enabled&&!configured())return;
            prefs.edit().putBoolean("monitorEnabled",enabled).commit();
            if(!enabled)MonitorState.stop();
            runOnUiThread(new Runnable(){public void run(){
                if(enabled){startMonitor(false);maybeRequestNotifications();}
                else stopMonitor();
            }});
        }
    }
}
