// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.Context;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.json.JSONObject;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** User-visible foreground service; queries the known printer without a WebView. */
public final class MonitorService extends Service {
    private static final String CHANNEL="ad5x_monitor";
    private static final int NOTICE=51;
    private static final String ALERT_CHANNEL="ad5x_job_alerts";
    private static volatile MonitorService instance;
    interface Permit {boolean canSend();}
    private static final String WATCH_CHANNEL="ad5x_watch",ACTION_IGNORE="es.ad5x.control.community.IGNORE_WATCH:";
    private final ScheduledExecutorService watcher=Executors.newSingleThreadScheduledExecutor();
    private FailureDetector detector; // only touched by the watcher thread
    private boolean unsupported=false;
    private WatchLink.Server link; // only touched by the watcher thread
    static volatile boolean panelVisible=false;
    private android.os.PowerManager.WakeLock awake;
    static final String ACTION_UPDATED="es.ad5x.control.community.UPDATED";
    static final String ACTION_STOP="es.ad5x.control.community.STOP_MONITOR";
    private final java.util.concurrent.ConcurrentHashMap<String,Session> sessions=new java.util.concurrent.ConcurrentHashMap<>();
    private SharedPreferences jobs;
    private SharedPreferences prefs;
    private int alertId=100;
    private volatile boolean destroyed=false;
    private static volatile String startupError="";
        private String language(){return prefs.getString("uiLanguage",MainActivity.defaultUiLanguage());}
    private String tr(String es,String en,String zh){String lang=language();return "zh".equals(lang)?zh:"es".equals(lang)?es:Languages.notification(lang,en);}
    static void refreshLanguage(){
        MonitorService svc=instance;
        if(svc==null||svc.destroyed||svc.sessions.isEmpty())return;
        try{
            NotificationManager nm=svc.getSystemService(NotificationManager.class);
            if(nm!=null){svc.createChannels(nm);nm.notify(NOTICE,svc.notification());}
        }catch(RuntimeException ignored){}
    }
    @Override public void onCreate(){
        super.onCreate();
        prefs=getSharedPreferences("local_printer",MODE_PRIVATE);
        jobs=getSharedPreferences("ad5x_jobs",MODE_PRIVATE);
        VpnRoute.init(this);
        instance=this;
        awake=getSystemService(android.os.PowerManager.class).newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK,"nexo:watch");
        awake.setReferenceCounted(false);
        watcher.scheduleWithFixedDelay(new Runnable(){public void run(){watchAll();}},10,10,TimeUnit.SECONDS);
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(nm!=null)createChannels(nm);
    }
    private void createChannels(NotificationManager nm){
        NotificationChannel channel=new NotificationChannel(CHANNEL,tr("Monitor Nexo","Nexo monitor","Nexo 监控"),NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(tr("Mantiene visible la supervisión local de la impresora 3D.","Keeps local printer monitoring visible.","显示打印机的本地监控状态。"));
        nm.createNotificationChannel(channel);
        NotificationChannel alerts=new NotificationChannel(ALERT_CHANNEL,tr("Avisos de impresión Nexo","Nexo print alerts","Nexo 打印提醒"),NotificationManager.IMPORTANCE_DEFAULT);
        alerts.setDescription(tr("Finalización, cancelación, errores y desconexión durante una impresión.","Completion, cancellation, errors and lost connection during a print.","打印完成、取消、出错或打印期间连接中断。"));
        nm.createNotificationChannel(alerts);
        NotificationChannel watch=new NotificationChannel(WATCH_CHANNEL,tr("Vigilancia con IA Nexo","Nexo AI watch","Nexo AI 监看"),NotificationManager.IMPORTANCE_HIGH);
        nm.createNotificationChannel(watch);
    }
    private Notification notification(){
        Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPending=PendingIntent.getActivity(this,50,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop=new Intent(this,MonitorService.class).setAction(ACTION_STOP);
        PendingIntent stopPending=PendingIntent.getService(this,51,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.ic_monitor)
            .setContentTitle(tr("Nexo · Monitorización activa","Nexo · Monitoring active","Nexo · 正在监控"))
            .setContentText(tr("Registrando temperaturas de las impresoras.","Recording printer temperatures.","正在后台记录温度。"))
            .setContentIntent(openPending).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(new Notification.Action.Builder(null,tr("Detener monitor","Stop monitor","停止监控"),stopPending).build())
            .build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&ACTION_STOP.equals(intent.getAction())){
            prefs.edit().putBoolean("monitorEnabled",false).commit();
            stopAll();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;
        }
        if(intent!=null&&intent.getAction()!=null&&intent.getAction().startsWith(ACTION_IGNORE))ignoreWatch(intent.getAction().substring(ACTION_IGNORE.length()));
        if(intent!=null&&ACTION_UPDATED.equals(intent.getAction()))notifyAlert("Nexo",new JobTracker.Alert("Actualizado","Nexo se ha actualizado y sigue vigilando la impresora. Pulsa para abrir el panel.","Updated","Nexo was updated and keeps monitoring. Tap to open the dashboard.","已更新","Nexo 已更新并继续监控。点按打开面板。"));
        try{
            if(Build.VERSION.SDK_INT>=29)startForeground(NOTICE,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            else startForeground(NOTICE,notification());
        }catch(RuntimeException ex){startupError="Android no ha permitido activar el monitor en segundo plano.";stopSelf();return START_NOT_STICKY;}
        startupError="";
        List<PrinterProfiles.Profile> profiles=PrinterProfiles.list(prefs);
        if(!prefs.getBoolean("monitorEnabled",true)||profiles.isEmpty()){
            stopAll();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;
        }
        for(Session old:sessions.values()){
            PrinterProfiles.Profile next=PrinterProfiles.find(prefs,old.profile.sn);
            if(!old.profile.same(next)){sessions.remove(old.profile.sn,old);old.close();}
            else old.profile=next;
        }
        for(PrinterProfiles.Profile p:profiles)if(!sessions.containsKey(p.sn)){
            Session session=new Session(p);sessions.put(p.sn,session);session.enqueue(0);
        }
        return START_STICKY;
    }
    private void stopAll(){for(Session s:sessions.values())s.close();sessions.clear();}
    static boolean running(){MonitorService s=instance;return s!=null&&!s.sessions.isEmpty();}
    static void failed(String error){startupError=error;}
    static String snapshot(Context ctx,String sn){
        SharedPreferences prefs=ctx.getSharedPreferences("local_printer",MODE_PRIVATE);
        boolean enabled=prefs.getBoolean("monitorEnabled",true);
        MonitorService svc=instance;Session session=svc==null?null:svc.sessions.get(sn);
        if(session!=null&&session.valid())return session.state.snapshot(enabled);
        MonitorState empty=new MonitorState();
        if(enabled&&!startupError.isEmpty())empty.startFailed(startupError);
        return empty.snapshot(enabled);
    }
    private static JobTracker tracker(Context ctx,String sn){
        MonitorService svc=instance;Session s=svc==null?null:svc.sessions.get(sn);
        if(s!=null&&s.valid())return s.tracker;
        return new JobTracker(ctx.getSharedPreferences("ad5x_jobs",MODE_PRIVATE).getString(key(sn),"{}"));
    }
    static String history(Context ctx,String sn){return sn==null||sn.isEmpty()?"[]":tracker(ctx,sn).history();}
    static String job(Context ctx,String sn){return sn==null||sn.isEmpty()?"{}":tracker(ctx,sn).job();}
    /** History and workshop are stored under the serial number, so it can only be corrected while there are none. */
    static boolean hasData(Context ctx,String sn){
        String k=key(sn);
        return ctx.getSharedPreferences("ad5x_jobs",MODE_PRIVATE).contains(k)||!"{}".equals(WorkshopStore.get(ctx,sn));
    }
    static double observedSeconds(Context ctx,String sn){
        return sn==null||sn.isEmpty()?0:tracker(ctx,sn).observedSeconds();
    }
    static String submit(String sn,String name,String file,double duration,long shownAt,Permit permit){
        MonitorService svc=instance;
        Session s=svc==null?null:svc.sessions.get(sn);
        if(s==null||!s.valid()||!permit.canSend())return "Abre el panel y activa el monitor antes de controlar la impresora.";
        ControlPolicy.Action action=ControlPolicy.parse(name);
        if(action==null)return "Acción no permitida.";
        if(VpnRoute.only()&&!ControlPolicy.remote(action))return VpnRoute.PAUSE_ONLY;
        return s.submitInternal(action,file,duration,shownAt,permit);
    }
    static String key(String sn){
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(sn.getBytes(StandardCharsets.UTF_8));
            StringBuilder k=new StringBuilder("jobs_");
            for(byte b:digest)k.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            return k.toString();
        }catch(Exception ignored){return "jobs_"+Integer.toHexString(sn.hashCode());}
    }
    private synchronized void notifyAlert(String printer,JobTracker.Alert alert){
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            if(nm==null||!nm.areNotificationsEnabled())return;
            PendingIntent open=PendingIntent.getActivity(this,50,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n=new Notification.Builder(this,ALERT_CHANNEL)
                .setSmallIcon(R.drawable.ic_monitor).setContentTitle(printer+" · "+tr(alert.title,alert.titleEn,alert.titleZh))
                .setContentText(tr(alert.message,alert.messageEn,alert.messageZh)).setStyle(new Notification.BigTextStyle().bigText(tr(alert.message,alert.messageEn,alert.messageZh)))
                .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open).setAutoCancel(true).build();
            nm.notify(alertId++,n);
            if(alertId>=200)alertId=100;
        }catch(RuntimeException ignored){}
    }
    /** A job is running, or was when contact was lost: not the moment to close the app for an update. */
    static boolean printing(){
        MonitorService svc=instance;if(svc==null)return false;
        for(Session s:svc.sessions.values())if(ControlPolicy.active(ControlPolicy.state(s.last))||s.tracker.running())return true;
        return false;
    }
    static String watchKey(String sn){return "watch_"+key(sn);}
    static String watch(Context ctx,String sn){
        MonitorService svc=instance;Session s=svc==null?null:svc.sessions.get(sn);
        SharedPreferences p=ctx.getSharedPreferences("local_printer",MODE_PRIVATE);
        boolean on=!sn.isEmpty()&&p.getBoolean(watchKey(sn),false);
        try{
            if(!p.getString("tabletIp","").isEmpty()){
                JSONObject o=new JSONObject().put("on",false).put("remote",true).put("status",s==null?"OFF":s.remote.status()).put("printing",s!=null&&ControlPolicy.active(ControlPolicy.state(s.last)));
                double risk=s==null?Double.NaN:s.remote.risk();
                return (Double.isNaN(risk)?o:o.put("risk",risk)).toString();
            }
            boolean share=p.getBoolean("shareWatch",false);
            JSONObject o=new JSONObject().put("share",share).put("addresses",new org.json.JSONArray(share?WatchLink.addresses():new java.util.ArrayList<String>())).put("on",on).put("status",s==null||!on?"OFF":s.watch.status().name());
            double risk=s==null||!on?Double.NaN:s.watch.risk();
            return (Double.isNaN(risk)?o:o.put("risk",risk)).toString();
        }catch(Exception e){return "{}";}
    }
    static void ignoreWatch(String trackerKey){
        MonitorService svc=instance;if(svc==null)return;
        for(Session s:svc.sessions.values())if(s.trackerKey.equals(trackerKey)){s.watch.ignore();s.remote.ignore();NotificationManager nm=svc.getSystemService(NotificationManager.class);nm.cancel(s.watchNotice(true));nm.cancel(s.watchNotice(false));}
    }
    /** Opens the port for the owner's phones only while that option is on. */
    private void updateLink(){
        boolean wanted=prefs.getBoolean("shareWatch",false)&&prefs.getString("tabletIp","").isEmpty()&&!VpnRoute.only()&&!sessions.isEmpty();
        if(!wanted){if(link!=null){link.close();link=null;}return;}
        if(link!=null)return;
        try{
            link=new WatchLink.Server(WatchLink.PORT,new WatchLink.Source(){public String[] answer(String nonce,String mac)throws Exception{
                for(Session s:sessions.values()){
                    PrinterProfiles.Profile p=s.profile;if(s.closed||p.pin.isEmpty())continue;
                    byte[] key=WatchLink.key(p.sn,p.pin);
                    if(!WatchLink.signed(key,"q"+nonce,mac))continue;
                    JSONObject o=new JSONObject().put("status",s.watch.status().name()).put("alert",s.watch.alert());
                    double risk=s.watch.risk();if(!Double.isNaN(risk))o.put("risk",risk);
                    String body=o.toString();return new String[]{body,WatchLink.sign(key,"r"+nonce+body)};
                }
                return null;
            }});
        }catch(java.io.IOException e){android.util.Log.w("Nexo","link",e);}
    }
    private void watchAll(){
        boolean any=false;
        try{
            updateLink();
            for(Session s:sessions.values())any|=s.watchOnce();
        }catch(Exception e){android.util.Log.w("Nexo","watch",e);} // an exception would silently end the schedule
        if(!any){
            if(detector!=null){detector.close();detector=null;}
            if(awake.isHeld())awake.release();
        }
    }
    /** Why this device cannot watch right now, or null. */
    private FailureWatch.Status obstacle(){
        if(unsupported)return FailureWatch.Status.UNSUPPORTED;
        Intent battery=registerReceiver(null,new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if(battery!=null&&battery.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED,1)==0)return FailureWatch.Status.UNPLUGGED;
        if(Build.VERSION.SDK_INT>=29&&getSystemService(android.os.PowerManager.class).getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_SEVERE)return FailureWatch.Status.HOT;
        return null;
    }
    private double judge(android.graphics.Bitmap picture){
        if(picture==null)return Double.NaN;
        try{
            if(detector==null)try(java.io.InputStream in=getAssets().open(FailureDetector.MODEL)){detector=new FailureDetector(in);}
            return detector.risk(picture);
        }catch(Exception|LinkageError|OutOfMemoryError e){
            android.util.Log.w("Nexo","detector",e);unsupported=true;return Double.NaN;
        }
    }
    private void notifyWatch(Session s,boolean failure,boolean remote,android.graphics.Bitmap picture){
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            if(nm==null||!nm.areNotificationsEnabled())return;
            String text=failure?tr("La IA ve algo parecido a un fallo. Comprueba la impresora: puede ser una falsa alarma.","The AI sees something like a failure. Check the printer: it may be a false alarm.","AI 发现疑似打印失败。请检查打印机，也可能是误报。")
                :remote?tr("La tablet no responde o no está vigilando esta impresión.","The tablet does not answer or is not watching this print.","平板无响应，或未在监看本次打印。")
                :tr("La cámara no da imagen: la IA no está vigilando.","No camera picture: the AI is not watching.","摄像头无画面：AI 未在监看。");
            PendingIntent open=PendingIntent.getActivity(this,50,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            PendingIntent ignore=PendingIntent.getService(this,52,new Intent(this,MonitorService.class).setAction(ACTION_IGNORE+s.trackerKey),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b=new Notification.Builder(this,WATCH_CHANNEL).setSmallIcon(R.drawable.ic_monitor)
                .setContentTitle(s.profile.name+" · "+tr("Vigilancia con IA","AI watch","AI 监看")).setContentText(text)
                .setStyle(failure&&picture!=null?new Notification.BigPictureStyle().bigPicture(picture).setSummaryText(text):new Notification.BigTextStyle().bigText(text))
                .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open).setAutoCancel(true)
                .addAction(new Notification.Action.Builder(null,tr("Ignorar en esta impresión","Ignore for this print","本次打印忽略"),ignore).build());
            nm.notify(s.watchNotice(failure),b.build());
        }catch(RuntimeException ignored){}
    }
    private final class Session {
        volatile PrinterProfiles.Profile profile;
        final MonitorState state=new MonitorState();
        final ScheduledExecutorService executor=Executors.newSingleThreadScheduledExecutor();
        final long token=state.begin();
        final JobTracker tracker;
        final String trackerKey;
        volatile boolean closed=false;
        final FailureWatch watch=new FailureWatch();
        final RemoteWatch remote=new RemoteWatch();
        final CameraClient camera=new CameraClient();
        private volatile JSONObject last;
        /** A lost camera or tablet must not replace a failure warning that is still unread. */
        int watchNotice(boolean failure){return 200+(trackerKey.hashCode()&0xffff)+(failure?0:0x10000);}
        /** Takes and judges one picture if this job is being watched. Only warns; never sends an order. */
        boolean watchOnce(){
            JSONObject d=last;String status=ControlPolicy.state(d),tablet=prefs.getString("tabletIp","");
            if(!tablet.isEmpty()&&valid()){
                watch.reset();
                if(d==null)return awake.isHeld(); // no reading right now: the offline alert covers it
                if(!ControlPolicy.active(status)){remote.reset();return false;}
                awake.acquire(60_000);
                RemoteWatch.Event event=remote.observe(WatchLink.ask(tablet,profile.sn,profile.pin));
                if(valid()&&event!=RemoteWatch.Event.NONE)notifyWatch(this,event==RemoteWatch.Event.FAILURE,true,null);
                return true;
            }
            if(!valid()||!prefs.getBoolean(watchKey(profile.sn),false)||VpnRoute.only()){watch.reset();return false;}
            if(d==null)return false; // connection lost: keep the job, the offline alert covers it
            if(!ControlPolicy.active(status)){watch.reset();return false;}
            if(!"printing".equals(status)){watch.idle(watch.status()==FailureWatch.Status.IGNORED?FailureWatch.Status.IGNORED:FailureWatch.Status.WAITING);return false;}
            if(!watch.ready(ControlPolicy.file(d),ControlPolicy.elapsed(d)))return false;
            FailureWatch.Status stop=obstacle();
            if(stop!=null){watch.idle(stop);return false;}
            awake.acquire(60_000);
            byte[] jpeg=null;android.graphics.Bitmap picture=null;
            try{
                jpeg=camera.frame(profile.ip,new java.util.function.BooleanSupplier(){public boolean getAsBoolean(){return !closed&&!destroyed;} /* asked for every byte: valid() would decrypt the PIN each time */});
                picture=android.graphics.BitmapFactory.decodeByteArray(jpeg,0,jpeg.length);
            }catch(java.io.IOException ignored){}
            double risk=judge(picture);
            if(unsupported){watch.idle(FailureWatch.Status.UNSUPPORTED);return false;}
            if(!valid()||!prefs.getBoolean(watchKey(profile.sn),false))return false;
            FailureWatch.Event event=watch.observe(java.util.Arrays.hashCode(jpeg),risk,android.os.SystemClock.elapsedRealtime());
            if(event!=FailureWatch.Event.NONE)notifyWatch(this,event==FailureWatch.Event.FAILURE,false,picture);
            return true;
        }
        Session(PrinterProfiles.Profile p){profile=p;trackerKey=key(p.sn);tracker=new JobTracker(jobs.getString(trackerKey,"{}"));}
        boolean valid(){return !closed&&!destroyed&&prefs.getBoolean("monitorEnabled",true)&&PrinterProfiles.matches(prefs,profile);}
        void close(){closed=true;state.stop(token);executor.shutdownNow();}
        void enqueue(long delay){
            if(!valid())return;
            try{executor.schedule(new Runnable(){public void run(){
                if(!valid())return;
                PrinterProfiles.Profile p=profile;
                PrinterClient.Result result=PrinterClient.fetch(p.ip,p.sn,p.pin);
                record(token,result);
                String file=result.data==null||!valid()?"":tracker.needsTools();
                if(!file.isEmpty())tracker.setTools(file,PrinterClient.tools(p.ip,p.sn,p.pin,file));
                enqueue(VpnRoute.only()&&!panelVisible?15000:result.data!=null?3000:5000); // spare the phone's battery and data
            }},delay,TimeUnit.MILLISECONDS);}catch(RuntimeException ignored){}
        }
    private void record(long id,PrinterClient.Result result){
        if(!valid()||!state.isCurrent(id))return;
        long now=System.currentTimeMillis();
        state.record(id,result,now);last=result.data;
        JobTracker t=tracker;String k=trackerKey;
        if(t==null||k.isEmpty()||!state.isCurrent(id))return;
        List<JobTracker.Alert> alerts=t.observe(result,now);
        if(t.needsSpools())t.setSpools(WorkshopStore.get(MonitorService.this,profile.sn));
        if(t.needsSave(now))jobs.edit().putString(k,t.save(now)).apply();
        if(prefs.getBoolean("alertsEnabled",true)&&state.isCurrent(id)){
            for(JobTracker.Alert alert:alerts)notifyAlert(profile.name,alert);
            if(WorkshopStore.remind(MonitorService.this,k,t.observedSeconds()))
                notifyAlert(profile.name,new JobTracker.Alert("Nexo · Mantenimiento","Se ha alcanzado el intervalo configurado. Consulta Taller → Mantenimiento.","Nexo · Maintenance","The configured interval has been reached. See Workshop → Maintenance.","Nexo · 维护","已达到设定的维护间隔。请查看工具箱 → 维护。"));
        }
    }
    private String submitInternal(ControlPolicy.Action a,String file,double duration,long shownAt,final Permit permit){
        if(!valid())return "Impresora no disponible.";
        final long id=token;
        final String ip=profile.ip,sn=profile.sn,pin=profile.pin;
        String reason=state.requestControl(id,a,file,duration,shownAt);
        if(!reason.isEmpty())return reason;
        final MonitorState.PendingControl p=state.pending(id);
        if(p==null)return "El monitor se ha detenido.";
        try{executor.execute(new Runnable(){public void run(){
            if(!state.isPending(p))return;
            if(!valid()||!permit.canSend()||System.nanoTime()/1000000L-p.requestedAt>15000){
                state.finish(p,"Orden caducada o panel oculto. No se envió.","error");return;
            }
            PrinterClient.Result before=PrinterClient.fetch(ip,sn,pin);
            record(id,before);
            if(!state.isPending(p))return;
            String blocked=ControlPolicy.allowed(p.action,before.data,p.file,p.duration);
            if(!blocked.isEmpty()){
                state.finish(p,blocked+" No se envió la orden.","error");return;
            }
            if(!valid()||!permit.canSend()||System.nanoTime()/1000000L-p.requestedAt>15000||!state.isPending(p)){
                state.finish(p,"El panel dejó de estar visible o la orden caducó. No se envió.","error");return;
            }
            // Only here is a physical command dispatched, exactly once.
            PrinterClient.Result answer=PrinterClient.control(ip,sn,pin,p.action);
            state.sent(p,answer.data!=null);
            if(state.isPending(p))record(id,PrinterClient.fetch(ip,sn,pin));
        }});}catch(RuntimeException ex){state.finish(p,"No se pudo encolar la orden. No se envió.","error");return "No se pudo encolar la orden.";}
        return "";
    }
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onDestroy(){
        destroyed=true;if(instance==this)instance=null;
        watcher.execute(new Runnable(){public void run(){if(link!=null){link.close();link=null;}if(detector!=null){detector.close();detector=null;}}});watcher.shutdown();
        if(awake.isHeld())awake.release();
        stopAll();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
}