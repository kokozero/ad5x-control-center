// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.security.MessageDigest;
import javax.net.ssl.HttpsURLConnection;

/**
 * Downloads one official release straight into an Android install session and commits it only if its SHA-256 is the one
 * GitHub publishes. Android itself rejects another application ID, an older version or a different signing certificate.
 */
final class UpdateInstaller {
    enum State {IDLE,DOWNLOADING,INSTALLING,CONFIRM,PRINTING,PERMISSION,FAILED,INVALID}
    static final int RESULT_REQUEST=60;
    private static final long MAX_BYTES=150_000_000L,MAX_NS=10*60*1_000_000_000L;
    static volatile State state=State.IDLE;
    /** Android's own confirmation screen, kept in case the panel was not visible when it was needed. */
    static volatile Intent confirmation;

    static void run(Context c,String tag,String sha256,long size){
        if(MonitorService.printing()){state=State.PRINTING;return;}
        if(!c.getPackageManager().canRequestPackageInstalls()){state=State.PERMISSION;return;}
        if(ReleaseVersion.parse(tag)==null||!sha256.matches("[0-9a-f]{64}")||size<=0||size>MAX_BYTES){state=State.FAILED;return;}
        PackageInstaller installer=c.getPackageManager().getPackageInstaller();
        int id=-1;boolean committed=false;
        state=State.DOWNLOADING;confirmation=null;
        try{
            PackageInstaller.SessionParams p=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            p.setAppPackageName(c.getPackageName());p.setSize(size);
            if(Build.VERSION.SDK_INT>=31)p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            id=installer.createSession(p);
            try(PackageInstaller.Session session=installer.openSession(id)){
                if(!sha256.equals(copy(tag,size,session))){state=State.INVALID;return;}
                if(MonitorService.printing()){state=State.PRINTING;return;} // a print may have started meanwhile
                state=State.INSTALLING;
                int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0); // Android adds the result
                session.commit(PendingIntent.getBroadcast(c,RESULT_REQUEST,new Intent(c,UpdateReceiver.class).setAction(UpdateReceiver.RESULT),flags).getIntentSender());
                committed=true;
            }
        }catch(Exception e){android.util.Log.w("Nexo","update",e);state=State.FAILED;}
        finally{if(!committed&&id>=0)try{installer.abandonSession(id);}catch(RuntimeException ignored){}}
    }
    private static String copy(String tag,long size,PackageInstaller.Session session)throws Exception{
        HttpsURLConnection c=open(new URL(UpdateChecker.RELEASES+"/download/"+tag+"/"+ReleaseVersion.PREFIX+tag+".apk"));
        try(InputStream in=c.getInputStream();OutputStream out=session.openWrite("base.apk",0,size)){
            MessageDigest sha=MessageDigest.getInstance("SHA-256");
            long until=System.nanoTime()+MAX_NS,total=0;byte[] chunk=new byte[65536];int n;
            while((n=in.read(chunk))!=-1){
                total+=n;if(total>size||System.nanoTime()>until||Thread.currentThread().isInterrupted())throw new IOException("Download limit");
                sha.update(chunk,0,n);out.write(chunk,0,n);
            }
            session.fsync(out);
            StringBuilder hex=new StringBuilder();for(byte b:sha.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            return hex.toString();
        }finally{c.disconnect();}
    }
    /** GitHub answers with one redirect to its own file server; nothing else is followed. */
    private static HttpsURLConnection open(URL url)throws IOException{
        for(int hop=0;hop<3;hop++){
            if(!trusted(url))throw new IOException("Untrusted download address");
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setUseCaches(false);
            c.setRequestProperty("User-Agent","AD5X-Control-Center-Community");
            int code=c.getResponseCode();
            if(code==200)return c;
            String next=code==301||code==302||code==307||code==308?c.getHeaderField("Location"):null;
            c.disconnect();
            if(next==null)throw new IOException("Download unavailable "+code);
            url=new URL(url,next);
        }
        throw new IOException("Too many redirects");
    }
    static boolean trusted(URL url){
        String host=url.getHost().toLowerCase(java.util.Locale.ROOT);
        return "https".equals(url.getProtocol())&&url.getUserInfo()==null&&(url.getPort()==-1||url.getPort()==443)
            &&("github.com".equals(host)||host.endsWith(".githubusercontent.com"));
    }
}
