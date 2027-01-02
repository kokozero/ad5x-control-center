// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

/**
 * Lets a phone ask the watching tablet what the AI sees. Question and answer are signed with a key made from the
 * printer's serial number and PIN, which both devices already have and which never travel. Read-only: no orders, no pictures.
 */
final class WatchLink {
    static final int PORT=18899;
    private static final Pattern QUESTION=Pattern.compile("GET /watch/([0-9a-f]{32})/([0-9a-f]{64}) HTTP/1\\.[01]");
    private static final SecureRandom RANDOM=new SecureRandom();

    /** Private address, or the 100.64.0.0/10 range that Tailscale gives to its devices. */
    static boolean address(String ip){
        if(PrinterClient.localIp(ip))return true;
        if(ip==null||!ip.matches("100\\.[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}"))return false;
        String[] p=ip.split("\\.");
        for(int i=1;i<4;i++)if(Integer.parseInt(p[i])>255||(p[i].length()>1&&p[i].startsWith("0")))return false;
        int second=Integer.parseInt(p[1]);return second>=64&&second<=127;
    }
    static byte[] key(String sn,String pin)throws Exception{
        return MessageDigest.getInstance("SHA-256").digest(("nexo-watch-1\0"+sn+"\0"+pin).getBytes(StandardCharsets.UTF_8));
    }
    static String sign(byte[] key,String text)throws Exception{
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));
        return hex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }
    static boolean signed(byte[] key,String text,String mac)throws Exception{
        return mac!=null&&MessageDigest.isEqual(sign(key,text).getBytes(StandardCharsets.US_ASCII),mac.getBytes(StandardCharsets.US_ASCII));
    }
    private static String hex(byte[] bytes){
        StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return s.toString();
    }
    /** Addresses another device could use to reach this one. */
    static List<String> addresses(){
        List<String> out=new ArrayList<>();
        try{
            for(NetworkInterface n:Collections.list(NetworkInterface.getNetworkInterfaces()))if(n.isUp()&&!n.isLoopback())
                for(InetAddress a:Collections.list(n.getInetAddresses()))if(a instanceof Inet4Address&&address(a.getHostAddress()))out.add(a.getHostAddress());
        }catch(Exception ignored){}
        return out;
    }
    /** The tablet's answer, or null when it cannot be reached or is not signed by a device that knows this printer. */
    static JSONObject ask(String ip,String sn,String pin){return ask(ip,PORT,sn,pin);}
    static JSONObject ask(String ip,int port,String sn,String pin){
        HttpURLConnection c=null;
        try{
            byte[] key=key(sn,pin),random=new byte[16];RANDOM.nextBytes(random);String nonce=hex(random);
            c=VpnRoute.open(new URL("http://"+ip+":"+port+"/watch/"+nonce+"/"+sign(key,"q"+nonce)));
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(4000);c.setReadTimeout(4000);
            c.setRequestProperty("Connection","close");
            if(c.getResponseCode()!=200)return null;
            ByteArrayOutputStream body=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){int b;while((b=in.read())!=-1){if(body.size()>=1024)return null;body.write(b);}}
            String text=new String(body.toByteArray(),StandardCharsets.UTF_8);
            return signed(key,"r"+nonce+text,c.getHeaderField("X-Nexo-Mac"))?new JSONObject(text):null;
        }catch(Exception e){return null;}
        finally{if(c!=null)c.disconnect();}
    }

    interface Source {
        /** {answer, signature} for the printer whose key signed the question, or null. */
        String[] answer(String nonce,String mac)throws Exception;
    }
    /** One question at a time, small and with a deadline: it only has to serve the owner's phones. */
    static final class Server {
        private final ServerSocket socket;
        Server(int port,final Source source)throws IOException{
            socket=new ServerSocket();socket.setReuseAddress(true);
            socket.bind(new java.net.InetSocketAddress(InetAddress.getByName("0.0.0.0"),port),8);
            Thread t=new Thread(new Runnable(){public void run(){
                while(!socket.isClosed())try(Socket peer=socket.accept()){serve(peer,source);}
                catch(Exception e){if(!socket.isClosed())try{Thread.sleep(50);}catch(InterruptedException stop){return;}}
            }},"nexo-link");
            t.setDaemon(true);t.start();
        }
        int port(){return socket.getLocalPort();}
        void close(){try{socket.close();}catch(IOException ignored){}}
        private static void serve(Socket peer,Source source)throws Exception{
            InetAddress from=peer.getInetAddress();
            if(!from.isLoopbackAddress()&&!address(from.getHostAddress()))return;
            long deadline=System.nanoTime()+3_000_000_000L;peer.setSoTimeout(1000);
            InputStream in=peer.getInputStream();StringBuilder head=new StringBuilder();
            while(head.indexOf("\r\n\r\n")<0){
                int b=in.read();if(b<0||head.length()>=4096||System.nanoTime()>deadline)return;
                head.append((char)b);
            }
            Matcher m=QUESTION.matcher(head.substring(0,head.indexOf("\r\n")));
            String[] reply=m.matches()?source.answer(m.group(1),m.group(2)):null;
            byte[] body=reply==null?new byte[0]:reply[0].getBytes(StandardCharsets.UTF_8);
            String top=reply==null?"HTTP/1.1 404 Not Found\r\n":"HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nX-Nexo-Mac: "+reply[1]+"\r\n";
            java.io.OutputStream out=peer.getOutputStream();
            out.write((top+"Content-Length: "+body.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.write(body);out.flush();
        }
    }
}
