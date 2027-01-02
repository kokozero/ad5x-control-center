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
    private final CameraClient cameraClient=new CameraClient();
    private final java.util.concurrent.atomic.AtomicInteger cameraEpoch=new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicBoolean cameraBusy=new java.util.concurrent.atomic.AtomicBoolean(false);
    private SharedPreferences prefs;
    private SharedPreferences appearance;
    private UpdateChecker updates;
    private volatile boolean visible=false;
    private volatile long selectionGeneration=0;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("local_printer", MODE_PRIVATE);
        PrinterProfiles.secure(prefs);
        VpnRoute.init(this);
        appearance=getSharedPreferences("appearance", MODE_PRIVATE);
        updates=new UpdateChecker(this,getSharedPreferences("release_check", MODE_PRIVATE));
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
        visible=MonitorService.panelVisible=true;
        if(prefs.getBoolean("monitorEnabled",true)&&configured()){
            startMonitor(true);
            maybeRequestNotifications();
        }
        if (web != null) { web.onResume(); web.evaluateJavascript("window.panelVisibility && window.panelVisibility(true)", null); }
    }
    @Override protected void onPause() {
        visible=MonitorService.panelVisible=false;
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
        return PrinterProfiles.find(prefs,prefs.getString("serial",""))!=null;
    }
    private void startMonitor(boolean restart){
        if(!visible||!configured()||!prefs.getBoolean("monitorEnabled",true))return;
        if(!restart&&MonitorService.running())return;
        try{ startForegroundService(new Intent(this,MonitorService.class)); }
        catch(RuntimeException ex){ MonitorService.failed("Android no ha permitido iniciar el monitor. Pulsa Iniciar monitor para reintentarlo."); }
    }
    private void stopMonitor(){

        stopService(new Intent(this,MonitorService.class));
    }
    private void maybeRequestNotifications(){
        if(Build.VERSION.SDK_INT>=33&&visible&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!prefs.getBoolean("notificationPrompted",false)){
            prefs.edit().putBoolean("notificationPrompted",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},12);
        }
    }
        static String defaultUiLanguage(){
            return Languages.detect(java.util.Locale.getDefault());
        }
    private class Bridge {
        @JavascriptInterface public String getUiLanguage(){return prefs.getString("uiLanguage",defaultUiLanguage());}
        @JavascriptInterface public void setUiLanguage(String language){
            prefs.edit().putString("uiLanguage",Languages.valid(language)).apply();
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
        @JavascriptInterface public void setAutoInstall(boolean on){
            if(!visible)return;
            updates.setAutoInstall(on);
            if(on&&!getPackageManager().canRequestPackageInstalls())askInstallPermission();
        }
        @JavascriptInterface public boolean installUpdate(){
            if(!visible)return false;
            Intent ask=UpdateInstaller.confirmation;
            if(UpdateInstaller.state==UpdateInstaller.State.CONFIRM&&ask!=null){try{startActivity(ask);return true;}catch(RuntimeException ignored){}}
            if(!getPackageManager().canRequestPackageInstalls()){UpdateInstaller.state=UpdateInstaller.State.PERMISSION;askInstallPermission();return false;}
            return updates.install(true);
        }
        private void askInstallPermission(){
            try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,android.net.Uri.parse("package:"+getPackageName())));}
            catch(RuntimeException ignored){}
        }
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
                    target=Intent.createChooser(share,Languages.get(getUiLanguage(),0,zh?"分享应用":en?"Share the app":"Compartir la aplicación"));
                }else{
                    String url=project;
                    if("contribute".equals(action))url+="/blob/main/CONTRIBUTING.md";
                    else if("bug".equals(action)||"idea".equals(action)){
                        boolean bug="bug".equals(action);
                        String body=bug?(en?"Steps to reproduce:\n\nExpected:\n\nWhat happened:":"Pasos para reproducirlo:\n\nResultado esperado:\n\nQué ocurrió:")
                            :(en?"What would you like to do?\n\nHow would this help?":"¿Qué te gustaría hacer?\n\n¿En qué te ayudaría?");
                        if(zh)body=bug?"重现步骤：\n\n预期结果：\n\n实际结果：":"希望增加什么功能？\n\n它能解决什么问题？";
                        body=Languages.get(getUiLanguage(),bug?14:15,body).replace(" / ",":\n\n");
                        url+="/issues/new?title="+android.net.Uri.encode(zh?(bug?"[问题] ":"[建议] "):(bug?"[Bug] ":"[Idea] "))
                            +"&body="+android.net.Uri.encode(body);
                    }else if(!"project".equals(action))return;
                    target=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url));
                }
                try{startActivity(target);}
                catch(RuntimeException e){
                    android.widget.Toast.makeText(MainActivity.this,Languages.get(getUiLanguage(),13,zh?"未找到兼容的应用":en?"No compatible app found":"No hay una aplicación compatible"),android.widget.Toast.LENGTH_LONG).show();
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
                PrinterProfiles.Profile p=PrinterProfiles.find(prefs,prefs.getString("serial",""));
                JSONObject data=p==null?new JSONObject().put("name","AD5X"):p.json().put("hasPin",!p.pin.isEmpty()).put("serialLocked",MonitorService.hasData(MainActivity.this,p.sn));
                return data.put("awake",prefs.getBoolean("awake",true)).put("alerts",prefs.getBoolean("alertsEnabled",true)).put("vpnOnly",prefs.getBoolean("vpnOnly",false)).put("tabletIp",prefs.getString("tabletIp","")).toString();
            } catch (Exception ex) { return "{}"; }
        }
        @JavascriptInterface public String getPrinters(){
            org.json.JSONArray items=new org.json.JSONArray();
            for(PrinterProfiles.Profile p:PrinterProfiles.list(prefs))try{
                JSONObject state=new JSONObject(MonitorService.snapshot(MainActivity.this,p.sn));
                state.remove("history"); // list never includes credentials or chart history
                items.put(new JSONObject().put("name",p.name).put("serial",p.sn).put("ip",p.ip).put("state",state));
            }catch(Exception ignored){}
            return items.toString();
        }
        @JavascriptInterface public boolean selectPrinter(String sn){
            if(!visible)return false;
            boolean ok=PrinterProfiles.select(prefs,sn);
            if(ok)selectionGeneration++;
            return ok;
        }
        @JavascriptInterface public String saveConfig(String editing,String name,String ip,String sn,String pin,boolean awake,boolean alerts,boolean vpnOnly,String tabletIp) {
            if(!visible)return "El panel debe estar visible.";
            if(!editing.isEmpty()&&!editing.equals(PrinterProfiles.serial(editing,sn))&&MonitorService.hasData(MainActivity.this,editing))return "Para otro número de serie, añade una impresora nueva.";
            tabletIp=tabletIp.trim();
            if(!tabletIp.isEmpty()&&!WatchLink.address(tabletIp))return "Introduce una IP válida para la tablet, por ejemplo 192.168.1.60 o 100.64.0.10.";
            boolean before=prefs.getBoolean("vpnOnly",false);
            // Tightened before the new address is stored, relaxed only after it was.
            if(vpnOnly&&!prefs.edit().putBoolean("vpnOnly",true).commit())return "No se pudo guardar la configuración.";
            String error=PrinterProfiles.save(prefs,editing,name,ip,sn,pin,awake,alerts);
            if(!error.isEmpty()){prefs.edit().putBoolean("vpnOnly",before).commit();return error;}
            prefs.edit().putBoolean("vpnOnly",vpnOnly).putString("tabletIp",tabletIp).commit();
            selectionGeneration++;
            final boolean keep=awake;
            runOnUiThread(new Runnable(){public void run(){
                if(keep)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                startMonitor(true);maybeRequestNotifications();
            }});
            return "";
        }
        @JavascriptInterface public boolean forgetConfig(String sn) {
            if(!visible||!PrinterProfiles.remove(prefs,sn))return false;
            prefs.edit().remove(MonitorService.watchKey(sn)).apply();
            selectionGeneration++;
            runOnUiThread(new Runnable(){public void run(){
                if(PrinterProfiles.list(prefs).isEmpty())stopMonitor();else startMonitor(true);
            }});
            return true;
        }
        @JavascriptInterface public String getSnapshot(String sn){
            if(!sn.equals(prefs.getString("serial","")))return "{}";
            return MonitorService.snapshot(MainActivity.this,sn);
        }
        @JavascriptInterface public String getWorkshop(){return WorkshopStore.get(MainActivity.this,prefs.getString("serial",""));}
        @JavascriptInterface public String saveWorkshop(String data){return WorkshopStore.save(MainActivity.this,prefs.getString("serial",""),data);}
        @JavascriptInterface public double observedSeconds(){return MonitorService.observedSeconds(MainActivity.this,prefs.getString("serial",""));}
        @JavascriptInterface public boolean requestCamera(final int id){
            if(!visible||!configured()||!cameraBusy.compareAndSet(false,true))return false;
            final String ip=prefs.getString("ip","");
            final long generation=selectionGeneration;
            final int epoch=cameraEpoch.get();
            try{camera.execute(new Runnable(){public void run(){
                String data="",error="";
                try{data=cameraClient.snapshot(ip,new java.util.function.BooleanSupplier(){public boolean getAsBoolean(){return visible&&generation==selectionGeneration&&epoch==cameraEpoch.get()&&!Thread.currentThread().isInterrupted();}});}
                catch(CameraClient.CameraError e){error=e.getMessage();}
                catch(Exception e){error=CameraClient.NO_IMAGE;}
                finally{cameraBusy.set(false);}
                final String result="window.cameraResult && window.cameraResult("+id+","+JSONObject.quote(data)+","+JSONObject.quote(error)+")";
                runOnUiThread(new Runnable(){public void run(){if(visible&&web!=null&&generation==selectionGeneration&&epoch==cameraEpoch.get()&&ip.equals(prefs.getString("ip","")))web.evaluateJavascript(result,null);}});
            }});return true;}catch(RuntimeException e){cameraBusy.set(false);return false;}
        }
        @JavascriptInterface public void stopCamera(){cameraEpoch.incrementAndGet();}
        @JavascriptInterface public void openCamera(){
            final String ip=prefs.getString("ip","");
            if(!visible||!configured()||!PrinterClient.localIp(ip)||VpnRoute.only())return; // the browser is not bound to the VPN
            runOnUiThread(new Runnable(){public void run(){try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(cameraClient.streamUrl(ip))));}catch(RuntimeException ignored){}}});
        }
        @JavascriptInterface public String getJobHistory(){
            return MonitorService.history(MainActivity.this,prefs.getString("serial",""));
        }
        @JavascriptInterface public String getWatch(){return MonitorService.watch(MainActivity.this,prefs.getString("serial",""));}
        @JavascriptInterface public void setWatch(boolean on){
            String sn=prefs.getString("serial","");
            if(visible&&!sn.isEmpty())prefs.edit().putBoolean(MonitorService.watchKey(sn),on).apply();
        }
        @JavascriptInterface public void setShareWatch(boolean on){if(visible)prefs.edit().putBoolean("shareWatch",on).apply();}
        @JavascriptInterface public void ignoreWatch(){if(visible)MonitorService.ignoreWatch(MonitorService.key(prefs.getString("serial","")));}
        @JavascriptInterface public String getPrintJob(){
            return MonitorService.job(MainActivity.this,prefs.getString("serial",""));
        }
        @JavascriptInterface public String sendControl(String sn,String action,String file,double duration,long sampledAt){
            if(!visible)return "El panel debe estar visible para enviar una orden.";
            final long generation=selectionGeneration;
            if(!sn.equals(prefs.getString("serial","")))return "La impresora seleccionada ha cambiado.";
            return MonitorService.submit(sn,action,file,duration,sampledAt,new MonitorService.Permit(){
                public boolean canSend(){return visible&&!isFinishing()&&generation==selectionGeneration&&sn.equals(prefs.getString("serial",""))&&prefs.getBoolean("monitorEnabled",true);}
            });
        }
        @JavascriptInterface public void setMonitoring(final boolean enabled){
            if(enabled&&!configured())return;
            prefs.edit().putBoolean("monitorEnabled",enabled).commit();
            if(!enabled)selectionGeneration++;

            runOnUiThread(new Runnable(){public void run(){
                if(enabled){startMonitor(true);maybeRequestNotifications();}
                else stopMonitor();
            }});
        }
    }
}
