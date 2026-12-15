package app.suilian.mobile;
import java.net.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
final class Sources {
 static final int MAX=4*1024*1024;
 static final class Entry {
  String kind,value,title,data;
  boolean http;
  Entry(String k,String v,String label){kind=k;value=v;title=label;}
  String identity(){return (http?"http:":"")+value;}
 }
 static Entry file(String raw,String label)throws Exception{
  byte[] digest=MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
  Entry e=new Entry("subfile","local:"+Base64.getEncoder().encodeToString(digest),label);e.data=raw;return e;
 }
 static List<Entry> parse(String raw)throws Exception{
  if(raw==null||raw.length()>MAX)throw new Exception();
  raw=raw.replaceFirst("^\uFEFF","").trim();
  if(raw.isEmpty()||raw.indexOf(0)>=0)throw new Exception();
  List<Entry> entries=new ArrayList<>();
  if(java.util.regex.Pattern.compile("(?m)^\\s*['\"]?proxies['\"]?\\s*:").matcher(raw).find()||raw.startsWith("{")){
   entries.add(file(raw,"本地 YAML · 仅提取节点"));return entries;
  }
  for(String part:raw.split("\\r?\\n")){
   String s=part.trim();if(s.isEmpty()||s.startsWith("#"))continue;
   if(entries.size()>=64||s.length()>16384||s.matches(".*[\\p{Cntrl}].*"))throw new Exception();
   if(s.startsWith("clash://install-config?")){
    String value=null;
    for(String p:s.substring(s.indexOf('?')+1).split("&"))if(p.startsWith("url="))value=URLDecoder.decode(p.substring(4),"UTF-8");
    if(value==null||!value.startsWith("https://"))throw new Exception();s=value;
   }
   if(s.startsWith("https://")){
    URI u=new URI(s);if(u.getHost()==null||u.getUserInfo()!=null)throw new Exception();
    entries.add(new Entry("sub",s,"订阅 · "+u.getHost()));
   }else if(s.matches("(?i)^(vless|vmess|trojan|ss|hysteria2|hy2)://\\S+$")){
    entries.add(file(s,s.substring(0,s.indexOf(':')).toUpperCase(Locale.ROOT)+" · 本地节点"));
   }else{
    if(!Config.valid(s))throw new Exception();
    String[] a=Config.parse(s);
    for(String v:a)if(v==null||v.matches("(?s).*[\\p{Cntrl}].*"))throw new Exception();
    if(a.length==4&&(a[2].isEmpty()||a[3].isEmpty()||a[2].contains(":")))throw new Exception();
    a[0]=a[0].toLowerCase(Locale.ROOT);a[1]=""+Integer.parseInt(a[1]);
    Entry e=new Entry("main",String.join(":",a),a[0]+" · "+a[1]);
    e.http=s.regionMatches(true,0,"http://",0,7);
    entries.add(e);
   }
  }
  if(entries.isEmpty())throw new Exception();
  return entries;
 }
}
