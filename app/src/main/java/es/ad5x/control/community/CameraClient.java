// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;

final class CameraClient {
    static String snapshot(String ip)throws Exception{
        if(!PrinterClient.localIp(ip))throw new IllegalArgumentException();
        HttpURLConnection c=(HttpURLConnection)new URL("http://"+ip+":8080/?action=snapshot").openConnection(Proxy.NO_PROXY);
        try{
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(2500);c.setReadTimeout(2500);
            c.setUseCaches(false);
            if(c.getResponseCode()!=200)throw new IllegalStateException();
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                long deadline=System.nanoTime()+3500000000L;
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){
                    if(out.size()+n>500000||System.nanoTime()>deadline)throw new IllegalStateException();
                    out.write(buf,0,n);
                }
                byte[] b=out.toByteArray();
                if(b.length<4||(b[0]&255)!=255||(b[1]&255)!=216||(b[b.length-2]&255)!=255||(b[b.length-1]&255)!=217)throw new IllegalStateException();
                return "data:image/jpeg;base64,"+Base64.encodeToString(b,Base64.NO_WRAP);
            }
        }finally{c.disconnect();}
    }
}
