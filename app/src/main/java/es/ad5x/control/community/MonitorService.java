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
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** User-visible foreground service; queries the known printer without a WebView. */
public final class MonitorService extends Service {
    private static final String CHANNEL="ad5x_monitor";
    private static final int NOTICE=51;
    private static final String ALERT_CHANNEL="ad5x_job_alerts";
    private static volatile MonitorService instance;
    interface Permit {boolean canSend();}
    static final String ACTION_STOP="es.ad5x.control.community.STOP_MONITOR";
    private final ScheduledExecutorService executor=Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> scheduled;
    private volatile long token=0;
    private volatile String activeIp="",activeSn="",activePin="";
    private volatile JobTracker tracker;
    private volatile String trackerKey="";
    private SharedPreferences jobs;
    private int alertId=100;
    private volatile boolean destroyed=false;
    private SharedPreferences prefs;

    private String language(){return prefs.getString("uiLanguage",MainActivity.defaultUiLanguage());}
    private String tr(String es,String en,String zh){String lang=language();return "zh".equals(lang)?zh:"es".equals(lang)?es:Languages.notification(lang,en);}
    static void refreshLanguage(){
        MonitorService svc=instance;
        if(svc==null||svc.destroyed||!MonitorState.isRunning())return;
        try{
            NotificationManager nm=svc.getSystemService(NotificationManager.class);
            if(nm!=null){svc.createChannels(nm);nm.notify(NOTICE,svc.notification());}
        }catch(RuntimeException ignored){}
    }
    @Override public void onCreate(){
        super.onCreate();
        prefs=getSharedPreferences("local_printer",MODE_PRIVATE);
        jobs=getSharedPreferences("ad5x_jobs",MODE_PRIVATE);
        instance=this;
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
    }
    private Notification notification(){
        Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPending=PendingIntent.getActivity(this,50,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop=new Intent(this,MonitorService.class).setAction(ACTION_STOP);
        PendingIntent stopPending=PendingIntent.getService(this,51,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.ic_monitor)
            .setContentTitle(tr("Nexo · Monitorización activa","Nexo · Monitoring active","Nexo · 正在监控"))
            .setContentText(tr("Registrando temperaturas en segundo plano.","Recording temperatures in the background.","正在后台记录温度。"))
            .setContentIntent(openPending).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(new Notification.Action.Builder(null,tr("Detener monitor","Stop monitor","停止监控"),stopPending).build())
            .build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null && ACTION_STOP.equals(intent.getAction())){
            prefs.edit().putBoolean("monitorEnabled",false).apply();
            MonitorState.stop(token);
            cancel();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        try{
            if(Build.VERSION.SDK_INT>=29)
                startForeground(NOTICE,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            else startForeground(NOTICE,notification());
        }catch(RuntimeException ex){
            MonitorState.startFailed("Android no ha permitido activar el monitor en segundo plano.");
            stopSelf();
            return START_NOT_STICKY;
        }
        String ip=prefs.getString("ip",""),sn=prefs.getString("serial",""),pin=prefs.getString("pin","");
        if(!prefs.getBoolean("monitorEnabled",true)||!PrinterClient.localIp(ip)||!PrinterClient.credentials(sn,pin)){
            MonitorState.stop(token);
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        if(MonitorState.isCurrent(token)&&ip.equals(activeIp)&&sn.equals(activeSn)&&pin.equals(activePin))return START_STICKY;
        cancel();
        activeIp=ip;activeSn=sn;activePin=pin;
        trackerKey=key(sn);
        tracker=new JobTracker(jobs.getString(trackerKey,"{}"));
        token=MonitorState.begin();
        enqueue(token,ip,sn,pin,0);
        return START_STICKY;
    }
    private synchronized void cancel(){
        if(scheduled!=null){scheduled.cancel(true);scheduled=null;}
    }
    private synchronized void enqueue(final long id,final String ip,final String sn,final String pin,long delayMs){
        if(destroyed||!MonitorState.isCurrent(id))return;
        try{
            scheduled=executor.schedule(new Runnable(){public void run(){
                if(!MonitorState.isCurrent(id))return;
                PrinterClient.Result result=PrinterClient.fetch(ip,sn,pin);
                record(id,result);
                if(MonitorState.isCurrent(id))enqueue(id,ip,sn,pin,result.data!=null?3000:5000);
            }},delayMs,TimeUnit.MILLISECONDS);
        }catch(RuntimeException ignored){}
    }
    static String key(String sn){
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(sn.getBytes(StandardCharsets.UTF_8));
            StringBuilder k=new StringBuilder("jobs_");
            for(byte b:digest)k.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            return k.toString();
        }catch(Exception ignored){return "jobs_"+Integer.toHexString(sn.hashCode());}
    }
    static String history(Context ctx,String sn){
        if(sn==null||sn.isEmpty())return "[]";
        String k=key(sn);
        MonitorService svc=instance;
        if(svc!=null&&k.equals(svc.trackerKey)&&svc.tracker!=null)return svc.tracker.history();
        return new JobTracker(ctx.getSharedPreferences("ad5x_jobs",MODE_PRIVATE).getString(k,"{}")).history();
    }
    static double observedSeconds(Context ctx,String sn){
        if(sn==null||sn.isEmpty())return 0;
        String k=key(sn);
        MonitorService svc=instance;
        if(svc!=null&&k.equals(svc.trackerKey)&&svc.tracker!=null)return svc.tracker.observedSeconds();
        return new JobTracker(ctx.getSharedPreferences("ad5x_jobs",MODE_PRIVATE).getString(k,"{}")).observedSeconds();
    }
    private void record(long id,PrinterClient.Result result){
        if(!MonitorState.isCurrent(id))return;
        long now=System.currentTimeMillis();
        MonitorState.record(id,result,now);
        JobTracker t=tracker;String k=trackerKey;
        if(t==null||k.isEmpty()||!MonitorState.isCurrent(id))return;
        List<JobTracker.Alert> alerts=t.observe(result,now);
        if(t.needsSave(now))jobs.edit().putString(k,t.save(now)).apply();
        if(prefs.getBoolean("alertsEnabled",true)&&MonitorState.isCurrent(id)){
            for(JobTracker.Alert alert:alerts)notifyAlert(alert);
            if(WorkshopStore.remind(this,k,t.observedSeconds()))
                notifyAlert(new JobTracker.Alert("Nexo · Mantenimiento","Se ha alcanzado el intervalo configurado. Consulta Taller → Mantenimiento.","Nexo · Maintenance","The configured interval has been reached. See Workshop → Maintenance.","Nexo · 维护","已达到设定的维护间隔。请查看工具箱 → 维护。"));
        }
    }
    private void notifyAlert(JobTracker.Alert alert){
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            if(nm==null||!nm.areNotificationsEnabled())return;
            PendingIntent open=PendingIntent.getActivity(this,50,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n=new Notification.Builder(this,ALERT_CHANNEL)
                .setSmallIcon(R.drawable.ic_monitor).setContentTitle(tr(alert.title,alert.titleEn,alert.titleZh))
                .setContentText(tr(alert.message,alert.messageEn,alert.messageZh)).setStyle(new Notification.BigTextStyle().bigText(tr(alert.message,alert.messageEn,alert.messageZh)))
                .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open).setAutoCancel(true).build();
            nm.notify(alertId++,n);
            if(alertId>=200)alertId=100;
        }catch(RuntimeException ignored){}
    }
    static String submit(String name,String file,double duration,long shownAt,Permit permit){
        MonitorService svc=instance;
        if(svc==null||svc.destroyed||!permit.canSend())return "Abre el panel y activa el monitor antes de controlar la impresora.";
        ControlPolicy.Action action=ControlPolicy.parse(name);
        if(action==null)return "Acción no permitida.";
        return svc.submitInternal(action,file,duration,shownAt,permit);
    }
    private String submitInternal(ControlPolicy.Action a,String file,double duration,long shownAt,final Permit permit){
        final long id=token;
        final String ip=activeIp,sn=activeSn,pin=activePin;
        String reason=MonitorState.requestControl(id,a,file,duration,shownAt);
        if(!reason.isEmpty())return reason;
        final MonitorState.PendingControl p=MonitorState.pending(id);
        if(p==null)return "El monitor se ha detenido.";
        try{executor.execute(new Runnable(){public void run(){
            if(!MonitorState.isPending(p))return;
            if(!permit.canSend()||System.nanoTime()/1000000L-p.requestedAt>15000){
                MonitorState.finish(p,"Orden caducada o panel oculto. No se envió.","error");return;
            }
            PrinterClient.Result before=PrinterClient.fetch(ip,sn,pin);
            record(id,before);
            if(!MonitorState.isPending(p))return;
            String blocked=ControlPolicy.allowed(p.action,before.data,p.file,p.duration);
            if(!blocked.isEmpty()){
                MonitorState.finish(p,blocked+" No se envió la orden.","error");return;
            }
            if(!permit.canSend()||System.nanoTime()/1000000L-p.requestedAt>15000||!MonitorState.isPending(p)){
                MonitorState.finish(p,"El panel dejó de estar visible o la orden caducó. No se envió.","error");return;
            }
            // Only here is a physical command dispatched, exactly once.
            PrinterClient.Result answer=PrinterClient.control(ip,sn,pin,p.action);
            MonitorState.sent(p,answer.data!=null);
            if(MonitorState.isPending(p))record(id,PrinterClient.fetch(ip,sn,pin));
        }});}catch(RuntimeException ex){MonitorState.finish(p,"No se pudo encolar la orden. No se envió.","error");return "No se pudo encolar la orden.";}
        return "";
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onDestroy(){
        destroyed=true;
        if(instance==this)instance=null;
        MonitorState.stop(token);
        cancel();
        executor.shutdownNow();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
