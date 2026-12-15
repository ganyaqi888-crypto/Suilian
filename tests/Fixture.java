package app.suilian.mobile;
import java.nio.file.*;
class Watch {
 static String get(android.content.Context c,String k){return k.equals("routing")?routing:k.equals("domains_Auto")?"always.invalid":k.equals("domains_DIRECT")?"local.invalid":k.equals("area")?area:k.equals("pin")?pin:k.equals("pinnedNode")?node:k.equals("order")?order:k.startsWith("main")?main:k.startsWith("sub")?sub:"";}
 static boolean yes(android.content.Context c,String k){return !(socks&&k.equals("http"))&&!k.startsWith("manual_")&&(!k.equals("fast")||fast);}
 static String routing="";static boolean fast,socks;static String area="";static String pin="",node="";static String order="";
 static String main="",sub="";
}
public class Fixture{
 public static void main(String[] args)throws Exception{
  if(!Config.valid("127.0.0.1:8099:user:pw")||!Config.valid("socks5://user:pw@127.0.0.1:80")||Config.valid("localhost:999999")) throw new AssertionError();
  Watch.main="relay.invalid:1080";Watch.pin="main";Watch.socks=true;
  java.util.List<String> ips=java.util.Arrays.asList("192.0.2.1","192.0.2.2");
  String resolved=Config.make(null,".","relay.invalid",ips);
  if(!resolved.contains("tcp-concurrent: true")||!resolved.contains("192.0.2.1, 192.0.2.2")||Config.make(null,".","other.invalid",ips).contains("tcp-concurrent: true"))throw new AssertionError();
  Files.write(Paths.get("fixture10.yaml"),resolved.getBytes("UTF-8"));
  Watch.routing="smart";
  String smart=Config.make(null,".");
  if(!smart.contains("RULE-SET,geositeCN,DIRECT")||smart.indexOf("always.invalid,Auto")<0||smart.indexOf("local.invalid,DIRECT")>smart.indexOf("RULE-SET,geositeCN,DIRECT")||!smart.endsWith("  - MATCH,Auto\n")||resolved.contains("rule-providers:"))throw new AssertionError();
  Files.write(Paths.get("fixture11.yaml"),smart.getBytes("UTF-8"));
  Watch.order="subfile123";Watch.pin="subfile123";Watch.sub="local:x";Watch.node="Sample";
  String local=Config.make(null,".");
  if(!local.contains("type: file")||local.contains("local:x"))throw new AssertionError();
  Files.write(Paths.get("fixture12.yaml"),local.getBytes("UTF-8"));
  Watch.order="";Watch.node="";Watch.routing="";
  Watch.socks=false;Watch.pin="";
  for(int i=1;i<=9;i++){
   Watch.main=(i&1)==0?"":"127.0.0.1:"+args[0];
   Watch.sub=(i&2)==0?"":"https://example.invalid/sub";
   if(i>=4){Watch.main="127.0.0.1:"+args[0];Watch.sub="https://example.invalid/sub";Watch.order="main,sub,main3,sub4,main5,main6,main7,main8,main9";}
   if(i>=5){Watch.pin=i==5?"main":"sub";Watch.node=i==6?"Standby":"missing.*";}
   if(i>=8){Watch.area="香港";Watch.fast=i==9;}
   Files.write(Paths.get("fixture"+i+".yaml"),Config.make(null,".").getBytes("UTF-8"));
  }
 }
}
