package app.suilian.mobile;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicBoolean;
import android.content.*;
import org.json.*;
class Refresh {
 static final AtomicBoolean busy=new AtomicBoolean();
 static void clean(File d){
  File[] entries=d.listFiles();
  if(entries!=null)for(File f:entries){if(f.isDirectory()&&!Files.isSymbolicLink(f.toPath()))clean(f);else f.delete();}
  d.delete();
 }
 static String download(String url,File file)throws Exception{
  javax.net.ssl.HttpsURLConnection conn=(javax.net.ssl.HttpsURLConnection)new java.net.URL(url).openConnection();
  conn.setConnectTimeout(9000);conn.setReadTimeout(13000);conn.setRequestProperty("User-Agent","clash.meta");
  try{
   if(conn.getResponseCode()!=200)throw new IOException();
   try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(file)){
    byte[] buf=new byte[16384];int total=0,r;
    while((r=in.read(buf))!=-1){if((total+=r)>16777216)throw new IOException();out.write(buf,0,r);}
   }
   return conn.getHeaderField("subscription-userinfo");
  }finally{conn.disconnect();}
 }
 static String stats(long total,long up,long down,long exp){
  String s=total>0?String.format(java.util.Locale.CHINA,"剩余 %.2f GB / %.2f GB",Math.max(0,total-up-down)/1073741824d,total/1073741824d):"未提供流量上限";
  return s+"\n"+(exp>0?"到期 "+android.text.format.DateFormat.format("yyyy-MM-dd HH:mm",exp*1000):"未提供到期时间");
 }
 static String stats(JSONObject info){
  return info==null?"商家未提供套餐信息":stats(info.optLong("Total"),info.optLong("Upload"),info.optLong("Download"),info.optLong("Expire"));
 }
 static String stats(String raw){
  if(raw==null)return "商家未提供套餐信息";
  java.util.HashMap<String,Long> a=new java.util.HashMap<>();
  for(String pair:raw.split(";")){
   String[] f=pair.split("=",2);
   if(f.length==2)try{a.put(f[0].trim().toLowerCase(java.util.Locale.ROOT),(long)Double.parseDouble(f[1].trim()));}catch(Exception ignored){}
  }
  return stats(a.getOrDefault("total",0L),a.getOrDefault("upload",0L),a.getOrDefault("download",0L),a.getOrDefault("expire",0L));
 }
 static JSONArray validate(Context c,File tmp)throws Exception{
  String y="log-level: silent\nexternal-controller-unix: "+Config.q(tmp+"/api.sock")+"\nproxy-providers:\n  Check:\n    type: file\n    path: ./new.yaml\nrules:\n  - MATCH,REJECT\n";
  Files.write(new File(tmp,"config.yaml").toPath(),y.getBytes("UTF-8"));
  Process process=new ProcessBuilder(c.getApplicationInfo().nativeLibraryDir+"/libmihomo.so","-d",tmp.toString()).redirectErrorStream(true).redirectOutput(new File("/dev/null")).start();
  try{
   for(int i=0;i<60&&process.isAlive();i++){
    Thread.sleep(120);
    try{
     JSONArray list=Tunnel.request(tmp,"GET","/providers/proxies/Check").getJSONArray("proxies");
     if(list.length()>0){JSONArray names=new JSONArray();for(int j=0;j<list.length();j++)names.put(list.getJSONObject(j).getString("name"));return names;}
    }catch(Exception wait){}
   }
   throw new IOException();
  }finally{process.destroyForcibly();process.waitFor();}
 }
 static int fetch(Context c,String k)throws Exception{
  File tmp=null;Process proc=null;
  String url=Watch.get(c,k);
  int n=Config.keys(c).indexOf(k)+1;
  String path="/providers/proxies/Route"+n;
  JSONArray list;String quota="";
  boolean online=Tunnel.live;
  try{
   if(online){
    Tunnel.request(c.getFilesDir(),"PUT",path);
    JSONObject pd=Tunnel.api(path);list=pd.getJSONArray("proxies");quota=stats(pd.optJSONObject("subscriptionInfo"));
   }else{
    if(!Tunnel.line.isEmpty())throw new IOException();
    tmp=Files.createTempDirectory(c.getCacheDir().toPath(),"sl").toFile();
    if(k.startsWith("subfile"))Files.copy(new File(c.getFilesDir(),Config.cache(k)).toPath(),new File(tmp,"new.yaml").toPath());
    else quota=stats(download(url,new File(tmp,"new.yaml")));
    String y="log-level: silent\nexternal-controller-unix: "+Config.q(tmp+"/api.sock")+"\nproxy-providers:\n  Route"+n+":\n    type: file\n    path: ./new.yaml\nrules:\n  - MATCH,REJECT\n";
    Files.write(new File(tmp,"config.yaml").toPath(),y.getBytes("UTF-8"));
    proc=new ProcessBuilder(c.getApplicationInfo().nativeLibraryDir+"/libmihomo.so","-d",tmp.toString()).redirectErrorStream(true).redirectOutput(new File("/dev/null")).start();
    list=null;
    for(int i=0;i<100&&proc.isAlive();i++){
     Thread.sleep(220);
     if(new File(tmp,"new.yaml").length()==0)continue;
     try{list=Tunnel.request(tmp,"GET",path).getJSONArray("proxies");if(list.length()>0)break;}catch(Exception ignored){}
    }
   }
   if(list==null||list.length()==0||!Watch.get(c,k).equals(url))throw new IllegalStateException();
   JSONArray names=new JSONArray();
   for(int j=0;j<list.length();j++){
    String name=list.getJSONObject(j).getString("name");
    names.put(online?name.substring(("["+n+"] ").length()):name);
   }
   if(!online){
    if(Tunnel.active!=null)throw new IOException();
    File dest=new File(c.getFilesDir(),Config.cache(k));dest.getParentFile().mkdirs();
    Files.move(new File(tmp,"new.yaml").toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
   }
   Watch.p(c).edit().putString("nodes_"+k,names.toString()).putString("quota_"+k,quota).putLong("updated_"+k,System.currentTimeMillis()).apply();
   return names.length();
  }finally{
   if(proc!=null){proc.destroyForcibly();proc.waitFor();}
   if(tmp!=null)clean(tmp);
  }
 }
}
