// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import android.util.Base64;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.util.function.BooleanSupplier;
import java.util.Locale;

final class CameraClient {
    static final String NO_IMAGE="No hay imagen de la cámara. Comprueba que esté instalada y activa.";
    static final String UNREACHABLE="No se pudo conectar con la cámara. Comprueba que esté activa y en la red local.";
    static final String TIMEOUT="La cámara no responde a tiempo. Cierra otros visores de cámara y vuelve a intentar.";
    static final String UNAVAILABLE="La cámara no ofrece una ruta de vídeo compatible.";
    static final String AUTH="La cámara requiere autorización o ha denegado el acceso.";
    static final String FORMAT="La cámara respondió, pero no entregó una imagen JPEG válida.";
    static final String LIMIT="La imagen de la cámara supera el límite de tamaño.";
    private static final String[] PATHS={"/?action=snapshot","/webcam/?action=snapshot","/?action=stream","/webcam/?action=stream"};
    private static final int MAX_FRAME=1_000_000, MAX_PREFIX=16_384;
    private static final long TOTAL_NS=7_000_000_000L, ATTEMPT_NS=1_750_000_000L;
    private static final int TIMEOUT_MS=1000;
    private String previousIp="";
    private int previous=-1;

    // Some cameras accept one connection at a time: the view and the watch take turns.
    private static final java.util.concurrent.ConcurrentHashMap<String,Object> TURNS=new java.util.concurrent.ConcurrentHashMap<>();

    interface ConnectionFactory { HttpURLConnection open(URL url)throws IOException; }
    static final class CameraError extends IOException {
        private static final long serialVersionUID=1L;
        final int priority;
        CameraError(String text,int priority){super(text);this.priority=priority;}
    }
    private final ConnectionFactory factory;
    CameraClient(){this(new ConnectionFactory(){public HttpURLConnection open(URL url)throws IOException{
        try{return VpnRoute.open(url);}catch(VpnRoute.Blocked e){throw new CameraError(VpnRoute.BLOCKED,6);}
    }});}
    CameraClient(ConnectionFactory factory){this.factory=factory;}

    String snapshot(String ip,BooleanSupplier active)throws IOException {
        return "data:image/jpeg;base64,"+Base64.encodeToString(frame(ip,active),Base64.NO_WRAP);
    }
    synchronized String streamUrl(String ip) {
        if(!PrinterClient.localIp(ip))throw new IllegalArgumentException();
        return "http://"+ip+":8080"+(ip.equals(previousIp)&&(previous==1||previous==3)?PATHS[3]:PATHS[2]);
    }
    byte[] frame(String ip,BooleanSupplier active)throws IOException {
        if(!PrinterClient.localIp(ip))throw new CameraError(UNREACHABLE,1);
        TURNS.putIfAbsent(ip,new Object());
        synchronized(TURNS.get(ip)){return take(ip,active);}
    }
    private byte[] take(String ip,BooleanSupplier active)throws IOException {
        final long deadline=System.nanoTime()+TOTAL_NS;
        int preferred;
        synchronized(this){preferred=ip.equals(previousIp)?previous:-1;}
        int[] order=new int[PATHS.length];
        int n=0;if(preferred>=0)order[n++]=preferred;
        for(int i=0;i<PATHS.length;i++)if(i!=preferred)order[n++]=i;
        CameraError best=new CameraError(NO_IMAGE,0);
        for(int i:order){
            if(!active.getAsBoolean())throw new CameraError(NO_IMAGE,0);
            if(System.nanoTime()>=deadline)break;
            try{
                byte[] image=read(ip,i,Math.min(deadline,System.nanoTime()+ATTEMPT_NS),active);
                synchronized(this){previousIp=ip;previous=i;}
                return image;
            }catch(CameraError e){
                if(e.priority>=best.priority)best=e;
                if(e.priority==6)throw e; // Never attempt alternate routes after an authorization denial.
            }catch(SocketTimeoutException e){
                if(best.priority<2)best=new CameraError(TIMEOUT,2);
            }catch(IOException e){
                if(best.priority<1)best=new CameraError(UNREACHABLE,1);
            }
        }
        throw best;
    }
    private byte[] read(String ip,int path,long deadline,BooleanSupplier active)throws IOException{
        HttpURLConnection c=factory.open(new URL("http://"+ip+":8080"+PATHS[path]));
        try{
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(TIMEOUT_MS);c.setReadTimeout(TIMEOUT_MS);
            c.setUseCaches(false);c.setRequestMethod("GET");
            c.setRequestProperty("Accept","image/jpeg, multipart/x-mixed-replace");
            c.setRequestProperty("Connection","close");
            int status=c.getResponseCode();
            if(status==401||status==403)throw new CameraError(AUTH,6);
            if(status==404||status==405||status==501||(status>=300&&status<400))throw new CameraError(UNAVAILABLE,3);
            if(status!=200)throw new CameraError(UNAVAILABLE,3);
            String type=c.getContentType();
            type=type==null?"":type.toLowerCase(Locale.ROOT);
            boolean multipart=type.startsWith("multipart/x-mixed-replace");
            if(type.startsWith("text/")||type.startsWith("application/json")||type.startsWith("video/"))
                throw new CameraError(FORMAT,4);
            try(InputStream in=new BufferedInputStream(c.getInputStream())){
                return jpeg(in,multipart,deadline,active);
            }
        }finally{c.disconnect();}
    }
    // Parse JPEG marker lengths, so an embedded EXIF thumbnail cannot be mistaken for the end of the image.
    static byte[] jpeg(InputStream in,boolean multipart,long deadline,BooleanSupplier active)throws IOException {
        Reader r=new Reader(in,deadline,active);
        int a=r.next(), b=r.next(), scanned=2;
        if(multipart){
            while(a!=255||b!=216){
                if(scanned++>=MAX_PREFIX)throw new CameraError(FORMAT,4);
                a=b;b=r.next();
            }
        }else if(a!=255||b!=216)throw new CameraError(FORMAT,4);
        r.write(a);r.write(b);
        boolean entropy=false, scanSeen=false;
        while(true){
            int marker;
            if(entropy){
                int x=r.copy();
                if(x!=255)continue;
                do{marker=r.copy();}while(marker==255);
                if(marker==0||(marker>=208&&marker<=215))continue;
                entropy=false;
            }else{
                if(r.copy()!=255)throw new CameraError(FORMAT,4);
                do{marker=r.copy();}while(marker==255);
            }
            if(marker==217){
                if(!scanSeen)throw new CameraError(FORMAT,4);
                return r.out.toByteArray();
            }
            if(marker==216||marker==0||(marker>=208&&marker<=215))throw new CameraError(FORMAT,4);
            if(marker==1)continue;
            int length=(r.copy()<<8)|r.copy();
            if(length<2)throw new CameraError(FORMAT,4);
            for(int i=2;i<length;i++)r.copy();
            if(marker==218){entropy=true;scanSeen=true;}
        }
    }
    private static final class Reader{
        final InputStream in;final long deadline;final BooleanSupplier active;
        final ByteArrayOutputStream out=new ByteArrayOutputStream(8192);
        Reader(InputStream in,long deadline,BooleanSupplier active){this.in=in;this.deadline=deadline;this.active=active;}
        int next()throws IOException{
            if(!active.getAsBoolean())throw new CameraError(NO_IMAGE,0);
            if(System.nanoTime()>=deadline)throw new CameraError(TIMEOUT,2);
            int b=in.read();if(b==-1)throw new CameraError(FORMAT,4);
            return b;
        }
        void write(int b)throws IOException{
            if(out.size()>=MAX_FRAME)throw new CameraError(LIMIT,5);
            out.write(b);
        }
        int copy()throws IOException{int b=next();write(b);return b;}
    }
}
