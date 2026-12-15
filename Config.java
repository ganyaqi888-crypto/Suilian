package app.suilian.mobile;
import android.content.*;
import java.net.*;
import java.util.*;
import org.json.*;
class Config{
 static String q(String s){return JSONObject.quote(s).replace("\\/","/");}
 static String[] parse(String s){
  s=s.trim();
  if(s.contains("@")&&!s.matches("(?i)^(?:(?:socks5|http)://)?[a-zA-Z0-9.-]+:[0-9]+:[^:]+:.*")){
   URI u=URI.create(s.contains("://")?s:"socks5://"+s);
   String[] a=u.getUserInfo()==null?new String[]{"",""}:u.getUserInfo().split(":",2);
   return new String[]{u.getHost(),""+u.getPort(),a[0],a.length==2?a[1]:""};
  }
  return s.replaceFirst("(?i)^(socks5|http)://","").split(":",4);
 }
 static boolean valid(String s){
  try{String[] a=parse(s);return (a.length==2||a.length==4)&&a[0].matches("[a-zA-Z0-9.-]+")&&Integer.parseInt(a[1])>0&&Integer.parseInt(a[1])<65536;}catch(Exception e){return false;}
 }
 static ArrayList<String> keys(Context c){
  ArrayList<String> a=new ArrayList<>();
  String order=Watch.get(c,"order");
  for(String k:(order.isEmpty()?"main,sub":order).split(","))if(!k.isEmpty()&&!Watch.get(c,k).isEmpty())a.add(k);
  return a;
 }
 static String protocol(String k){return k.equals("main")?"http":"http_"+k;}
 static String cache(String k){return "providers/"+(k.equals("sub")?"reserve":k)+".yaml";}
 static String exact(String name){
  StringBuilder b=new StringBuilder("\\A");
  for(char c:name.toCharArray()){
   if(c==96){b.append("\\x60");continue;}
   if("\\.^$|?*+()[]{}".indexOf(c)>=0)b.append('\\');
   b.append(c);
  }
  return b.append("\\z").toString();
 }
 static final String[] regions={"全部地区","香港","台湾","日本","新加坡","美国","英国","德国","韩国","加拿大","澳大利亚"};
 static final String[] patterns={"","香港|港区|港線|港线|🇭🇰|Hong[ -]?Kong|HK","台湾|台灣|台北|臺灣|🇹🇼|Taiwan|Taipei|TW","日本|东京|東京|大阪|🇯🇵|Japan|Tokyo|Osaka|JP","新加坡|狮城|獅城|🇸🇬|Singapore|SG","美国|美國|洛杉矶|西雅图|纽约|🇺🇸|United States|USA|US","英国|英國|伦敦|🇬🇧|London|UK|GB","德国|德國|法兰克福|🇩🇪|Germany|DE","韩国|韓國|首尔|🇰🇷|Korea|Seoul|KR","加拿大|🇨🇦|Canada|CA","澳大利亚|澳洲|悉尼|🇦🇺|Australia|AU"};
 static String filter(String area){
  int n=Arrays.asList(regions).indexOf(area);
  if(n==0)return "";
  if(n<0)throw new IllegalArgumentException();
  return "(?i)(?<![a-z])(?:"+patterns[n]+")(?![a-z])";
 }
 static String make(Context c,String dir){return make(c,dir,null,Collections.emptyList());}
 static String make(Context c,String dir,String host,List<String> ips){
  ArrayList<String> keys=keys(c);
  String pin=Watch.get(c,"pin");
  int num=keys.indexOf(pin)+1;
  if(!pin.isEmpty()&&num==0)throw new IllegalStateException();
  String area=Watch.get(c,"area");
  boolean regional=!area.isEmpty()&&pin.startsWith("sub");
  String test="https://www.gstatic.com/generate_204";
  String y="mode: rule\nlog-level: warning\nipv6: true\nallow-lan: false\nexternal-controller-unix: "+q(dir+"/api.sock")+"\n";
  if(host!=null&&!ips.isEmpty()&&keys.contains(pin)&&!pin.startsWith("sub")&&!Watch.yes(c,protocol(pin))&&host.equals(parse(Watch.get(c,pin))[0])){
   y+="tcp-concurrent: true\nhosts:\n  "+q(host)+": ["+String.join(", ",ips)+"]\n";
  }
  y+="tun:\n  enable: true\n  stack: gvisor\n  file-descriptor: 3\n  auto-route: false\n  auto-detect-interface: false\n  mtu: 1400\n  dns-hijack: ['any:53','tcp://any:53']\n";
  y+="dns:\n  use-hosts: true\n  enable: true\n  ipv6: false\n  enhanced-mode: fake-ip\n  nameserver: ['https://223.5.5.5/dns-query','https://1.1.1.1/dns-query']\n  proxy-server-nameserver: [223.5.5.5, 119.29.29.29]\n";
  y+="proxy-providers:\n";
  ArrayList<String> names=new ArrayList<>();
  for(String k:keys){
   int i=names.size()+1;
   String name="Route"+i,v=Watch.get(c,k);
   names.add(name);
   boolean sub=k.startsWith("sub");
   y+="  "+name+":\n";
   if(sub){
    if(k.startsWith("subfile"))y+="    type: file\n    path: ./"+cache(k)+"\n    override:\n      additional-prefix: '["+i+"] '\n";
    else y+="    type: http\n    url: "+q(v)+"\n    path: ./"+cache(k)+"\n    interval: "+(Watch.yes(c,"manual_"+k)?0:86400)+"\n    header:\n      User-Agent: ['clash.meta']\n    override:\n      additional-prefix: '["+i+"] '\n";
   }else{
    String[] a=parse(v);
    y+="    type: inline\n    payload:\n      - name: Static"+i+"\n        type: "+(Watch.yes(c,protocol(k))?"http":"socks5")+"\n        ip-version: ipv4-prefer\n        server: "+q(a[0])+"\n        port: "+Integer.parseInt(a[1])+"\n";
    if(a.length==4)y+="        username: "+q(a[2])+"\n        password: "+q(a[3])+"\n";
   }
   if(pin.isEmpty()||(!sub&&pin.equals(k)))y+="    health-check:\n      enable: true\n      lazy: "+sub+"\n      url: "+test+"\n      interval: "+(sub?600:120)+"\n      timeout: 5000\n";
  }
  if(regional){
   String policy=Watch.yes(c,"fast")?"url-test":"fallback";
   y+="proxy-groups:\n  - name: Auto\n    type: "+policy+"\n    empty-fallback: REJECT\n    interval: 300\n    timeout: 5000\n    url: "+test+"\n    lazy: false\n    use: [Route"+num+"]\n";
   if(!filter(area).isEmpty())y+="    filter: "+q(filter(area))+"\n";
  }else if(!pin.isEmpty()){
   y+="proxy-groups:\n  - name: Auto\n    type: select\n    empty-fallback: REJECT\n    use: [Route"+num+"]\n";
   if(pin.startsWith("sub"))y+="    filter: "+q(exact("["+num+"] "+Watch.get(c,"pinnedNode")))+"\n";
  }else y+="proxy-groups:\n  - name: Auto\n    type: fallback\n    empty-fallback: REJECT\n    interval: 120\n    url: "+test+"\n    timeout: 5000\n    lazy: false\n    use: ["+String.join(", ",names)+"]\n";
  boolean smart="smart".equals(Watch.get(c,"routing"));
  if(smart){
   y+="rule-providers:\n";
   for(String kind:new String[]{"geosite","geoip"})y+="  "+kind+"CN:\n    type: http\n    behavior: "+(kind.equals("geoip")?"ipcidr":"domain")+"\n    format: mrs\n    path: ./rules/"+kind+".mrs\n    url: https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/meta/geo/"+kind+"/cn.mrs\n    interval: 86400\n    proxy: Auto\n";
  }
  y+="rules:\n  - IP-CIDR,192.168.0.0/16,DIRECT,no-resolve\n  - IP-CIDR,10.0.0.0/8,DIRECT,no-resolve\n  - IP-CIDR,172.16.0.0/12,DIRECT,no-resolve\n  - AND,((NETWORK,UDP),(DST-PORT,443)),REJECT\n";
  if(smart){
   for(String target:new String[]{"Auto","DIRECT"})
    for(String d:Watch.get(c,"domains_"+target).split("\\s+"))
     if(d.matches("[a-zA-Z0-9.-]+"))y+="  - DOMAIN-SUFFIX,"+d+","+target+"\n";
   for(String d:new String[]{"openai.com","chatgpt.com","anthropic.com","claude.ai","github.com","githubusercontent.com","google.com","youtube.com","gstatic.com"})y+="  - DOMAIN-SUFFIX,"+d+",Auto\n";
   y+="  - RULE-SET,geositeCN,DIRECT\n  - RULE-SET,geoipCN,DIRECT,no-resolve\n";
  }
  y+="  - MATCH,Auto\n";
  return y;
 }
}
