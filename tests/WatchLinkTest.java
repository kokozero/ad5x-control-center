// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.Socket;
import org.json.JSONObject;

public final class WatchLinkTest {
  private static void ck(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  private static String raw(int port,String request)throws Exception{
    try(Socket s=new Socket("127.0.0.1",port)){
      s.setSoTimeout(5000);s.getOutputStream().write(request.getBytes("UTF-8"));s.getOutputStream().flush();
      ByteArrayOutputStream o=new ByteArrayOutputStream();InputStream in=s.getInputStream();int b;
      try{while((b=in.read())!=-1)o.write(b);}catch(java.net.SocketException reset){}
      return o.toString("UTF-8");
    }
  }
  private static JSONObject reply(String status,String alert)throws Exception{return new JSONObject().put("status",status).put("risk",.5).put("alert",alert);}
  public static void main(String[] args)throws Exception{
    for(String ip:new String[]{"192.168.1.60","10.0.0.2","100.64.0.10","100.127.255.1"})ck(WatchLink.address(ip),ip);
    for(String ip:new String[]{"100.63.0.1","100.128.0.1","8.8.8.8","100.64.0","100.64.0.256","100.064.0.1","nexo.local","",null})ck(!WatchLink.address(ip),"rejected "+ip);

    final String[] tamper={""};final String[] seen={""};
    WatchLink.Server server=new WatchLink.Server(0,new WatchLink.Source(){public String[] answer(String nonce,String mac)throws Exception{
      seen[0]=nonce+mac;byte[] key=WatchLink.key("SN1","PIN1");
      if(!WatchLink.signed(key,"q"+nonce,mac))return null;
      String body="{\"status\":\"WATCHING\",\"risk\":0.2,\"alert\":\"a-1\"}",sign=WatchLink.sign(key,"r"+nonce+body);
      return new String[]{body+tamper[0],sign};
    }});
    int port=server.port();
    JSONObject ok=WatchLink.ask("127.0.0.1",port,"SN1","PIN1");
    ck(ok!=null&&"a-1".equals(ok.getString("alert")),"signed question and answer");
    ck(!seen[0].contains("PIN1")&&!seen[0].contains("SN1")&&seen[0].matches("[0-9a-f]{96}"),"credentials do not travel");
    String first=seen[0];WatchLink.ask("127.0.0.1",port,"SN1","PIN1");ck(!first.equals(seen[0]),"every question is different");
    ck(WatchLink.ask("127.0.0.1",port,"SN1","PIN2")==null&&WatchLink.ask("127.0.0.1",port,"SN2","PIN1")==null,"other credentials get nothing");
    tamper[0]=" ";ck(WatchLink.ask("127.0.0.1",port,"SN1","PIN1")==null,"altered answer rejected");tamper[0]="";
    ck(raw(port,"GET / HTTP/1.1\r\n\r\n").startsWith("HTTP/1.1 404"),"nothing else is served");
    ck(raw(port,"POST /control HTTP/1.1\r\nContent-Length: 2\r\n\r\n{}").startsWith("HTTP/1.1 404"),"no orders");
    StringBuilder big=new StringBuilder("GET /");for(int i=0;i<6000;i++)big.append('a');
    ck(raw(port,big.toString()).isEmpty(),"oversized request dropped");
    ck(WatchLink.ask("127.0.0.1",port,"SN1","PIN1")!=null,"still serving afterwards");
    server.close();ck(WatchLink.ask("127.0.0.1",port,"SN1","PIN1")==null,"closed when switched off");

    RemoteWatch.Event none=RemoteWatch.Event.NONE,fail=RemoteWatch.Event.FAILURE,blind=RemoteWatch.Event.BLIND;
    RemoteWatch r=new RemoteWatch();
    ck(r.observe(reply("WATCHING",""))==none&&r.risk()==.5,"all well");
    ck(r.observe(reply("WATCHING","x-1"))==fail&&r.observe(reply("WATCHING","x-1"))==none,"one warning per alert");
    ck(r.observe(reply("WATCHING","x-2"))==fail,"second alert");
    r.reset();ck(r.observe(reply("WATCHING","x-2"))==none,"not repeated after the print");
    int warnings=0;for(int i=0;i<20;i++)if(r.observe(null)==blind){warnings++;ck(i==5,"after six misses");}
    ck(warnings==1&&"UNREACHABLE".equals(r.status()),"silent tablet reported once");
    ck(r.observe(reply("WAITING",""))==none,"back");
    warnings=0;for(int i=0;i<20;i++)if(r.observe(reply("UNPLUGGED",""))==blind)warnings++;ck(warnings==1,"tablet not watching reported once");
    for(int i=0;i<20;i++)ck(r.observe(reply(i%2==0?"WAITING":"IGNORED",""))==none,"paused or ignored is fine");
    ck(r.observe(reply("UNPLUGGED","x-3"))==fail,"an alert is never lost");
    r.ignore();ck(r.observe(reply("WATCHING","x-4"))==none&&r.observe(null)==none,"ignored on the phone");
    r.reset();ck(r.observe(reply("WATCHING","x-4"))==fail,"only for that print");
    ck(r.observe(new JSONObject("{\"status\":7,\"risk\":\"x\"}"))==none&&Double.isNaN(r.risk())&&"OFF".equals(r.status()),"odd answer");

    FailureWatch w=new FailureWatch(),other=new FailureWatch();String[] id=new String[2];
    for(int k=0;k<2;k++){FailureWatch f=k==0?w:other;f.ready("a",400);ck(f.alert().isEmpty(),"no alert yet");for(int i=1;i<=3;i++)f.observe(i,.9,i);id[k]=f.alert();ck(!id[k].isEmpty(),"alert named");}
    ck(!id[0].equals(id[1]),"restarting the tablet does not reuse a name");
    w.ready("b",400);ck(w.alert().isEmpty(),"new job clears it");other.ignore();ck(other.alert().isEmpty(),"ignoring on the tablet clears it");
    System.out.println("WatchLinkTest PASS: signatures, limits, addresses, warnings and lost tablet");
  }
}
