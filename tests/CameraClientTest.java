// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.net.*;
import java.util.*;

public class CameraClientTest {
    static void ck(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static byte[] concat(byte[]... parts)throws IOException{
        ByteArrayOutputStream o=new ByteArrayOutputStream();
        for(byte[] b:parts)o.write(b);
        return o.toByteArray();
    }
    static byte[] bytes(String s)throws Exception{return s.getBytes("US-ASCII");}
    static byte[] jpeg()throws IOException{
        BufferedImage im=new BufferedImage(16,16,BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream o=new ByteArrayOutputStream();ImageIO.write(im,"jpeg",o);
        return o.toByteArray();
    }
    static final class Fake extends HttpURLConnection {
        final int code; final String type; final InputStream data; boolean disconnected;
        Fake(URL url,int code,String type,InputStream data){super(url);this.code=code;this.type=type;this.data=data;}
        public int getResponseCode(){return code;}
        public String getContentType(){return type;}
        public InputStream getInputStream(){return data;}
        public void disconnect(){disconnected=true;}
        public boolean usingProxy(){return false;}
        public void connect(){}
    }
    static byte[] decode(byte[] payload,boolean multi)throws Exception{
        return CameraClient.jpeg(new ByteArrayInputStream(payload),multi,System.nanoTime()+3_000_000_000L,()->true);
    }
    interface Check {void run()throws Exception;}
    static void expect(String error,Check c)throws Exception{
        try{c.run();throw new AssertionError("Expected "+error);}
        catch(CameraClient.CameraError e){ck(error.equals(e.getMessage()),e.getMessage());}
    }
    public static void main(String[] args)throws Exception{
        byte[] image=jpeg();
        ck(Arrays.equals(image,decode(image,false)),"standard JPEG");
        ck(Arrays.equals(image,decode(concat(image,bytes("\r\n")),false)),"trailing newline");
        byte[] multipart=concat(bytes("--frame\r\nContent-Type: image/jpeg\r\n\r\n"),image,bytes("\r\n--frame\r\n"),image);
        ck(Arrays.equals(image,decode(multipart,true)),"first MJPEG frame");
        byte[] withThumb=concat(Arrays.copyOfRange(image,0,2),new byte[]{(byte)255,(byte)225,0,6,(byte)255,(byte)216,(byte)255,(byte)217},Arrays.copyOfRange(image,2,image.length));
        ck(Arrays.equals(withThumb,decode(withThumb,false)),"embedded JPEG markers");
        expect(CameraClient.FORMAT,()->decode(Arrays.copyOf(image,image.length-2),false));
        expect(CameraClient.FORMAT,()->decode(bytes("<html>error</html>"),false));
        expect(CameraClient.FORMAT,()->decode(new byte[17000],true));
        byte[] huge=new byte[1_010_000]; // Long scan without an end marker.
        int start=0;for(int i=0;i<image.length-1;i++)if((image[i]&255)==255&&(image[i+1]&255)==218){start=i;break;}
        int scanStart=start+2+((image[start+2]&255)<<8)+(image[start+3]&255);
        expect(CameraClient.LIMIT,()->decode(concat(Arrays.copyOf(image,scanStart),huge),false));
        expect(CameraClient.TIMEOUT,()->CameraClient.jpeg(new ByteArrayInputStream(image),false,System.nanoTime()-1,()->true));
        expect(CameraClient.NO_IMAGE,()->CameraClient.jpeg(new ByteArrayInputStream(image),false,System.nanoTime()+1_000_000_000L,()->false));

        List<String> routes=new ArrayList<>();List<Fake> connections=new ArrayList<>();
        CameraClient client=new CameraClient(url->{
            routes.add(url.getHost()+url.getFile());
            boolean ok=url.getFile().equals("/webcam/?action=stream");
            Fake f=new Fake(url,ok?200:404,ok?"multipart/x-mixed-replace; boundary=frame":"text/html",new ByteArrayInputStream(multipart));connections.add(f);return f;
        });
        ck(Arrays.equals(image,client.frame("192.168.1.50",()->true)),"fallback to webcam MJPEG");
        ck(routes.size()==4,"four fixed paths");
        for(Fake f:connections){ck(f.disconnected,"disconnect");ck(!f.getInstanceFollowRedirects(),"no redirects");ck("GET".equals(f.getRequestMethod()),"read only");}
        routes.clear();client.frame("192.168.1.50",()->true);
        ck(routes.size()==1&&routes.get(0).endsWith("/webcam/?action=stream"),"reuse successful route");
        ck(client.streamUrl("192.168.1.50").endsWith("/webcam/?action=stream"),"browser uses discovered route");
        routes.clear();client.frame("192.168.1.51",()->true);
        ck(routes.size()==4&&routes.get(0).endsWith("/?action=snapshot"),"different printer rediscovery");
        routes.clear();expect(CameraClient.UNREACHABLE,()->client.frame("8.8.8.8",()->true));ck(routes.isEmpty(),"no public IP");
        routes.clear();expect(CameraClient.NO_IMAGE,()->client.frame("192.168.1.51",()->false));ck(routes.isEmpty(),"no request after cancellation");
        final int[] count={0};
        CameraClient denied=new CameraClient(url->{count[0]++;return new Fake(url,403,"text/plain",new ByteArrayInputStream(new byte[0]));});
        expect(CameraClient.AUTH,()->denied.frame("192.168.1.50",()->true));ck(count[0]==1,"no probing after forbidden");
        CameraClient redirected=new CameraClient(url->new Fake(url,302,"text/plain",new ByteArrayInputStream(new byte[0])));
        expect(CameraClient.UNAVAILABLE,()->redirected.frame("192.168.1.50",()->true));
        System.out.println("CameraClientTest PASS: JPEG, MJPEG, EXIF, limits, cancellation, fallback, cache, LAN-only, authorization and redirect policy");
    }
}
