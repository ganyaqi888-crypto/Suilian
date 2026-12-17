package app.suilian.mobile;
import android.net.*;
import android.os.*;
import android.content.*;
import android.system.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import org.json.*;
public class Tunnel extends VpnService{
 static{System.loadLibrary("runner");}
 static native int spawn(String bin,String dir,int fd,int logfd);
 static native int reap(int pid);
 static volatile boolean live;
 static volatile Tunnel active;
 static void halt(Context c){Tunnel a=active;if(a!=null){a.shutdown();a.stopSelf();}else c.stopService(new Intent(c,Tunnel.class));}
 static volatile String line="";
 static volatile int count;
 volatile int pid;
 File config;
 Handler h=new Handler(Looper.getMainLooper());
 boolean pending;
 static volatile String health="";
 static volatile boolean lineOk=true;
 static volatile long rebuiltAt;
 volatile boolean kicked;
 final Object wakeLock=new Object();
 final Runnable kickRunnable=()->{kicked=true;synchronized(wakeLock){wakeLock.notifyAll();}};
 void kick(long delay){h.removeCallbacks(kickRunnable);h.postDelayed(kickRunnable,delay);}
 ConnectivityManager.NetworkCallback netCb=new ConnectivityManager.NetworkCallback(){
  public void onAvailable(Network n){kick(4000);}
  public void onCapabilitiesChanged(Network n,NetworkCapabilities c){kick(4000);}
 };
 public void onCreate(){
  super.onCreate();
  try{getSystemService(ConnectivityManager.class).registerNetworkCallback(new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),netCb,h);}catch(Exception ignored){}
 }
 public int onStartCommand(Intent i,int flags,int id){
  active=this;if(pending||pid>0)return START_NOT_STICKY;
  startForeground(12,Watch.notification(this,"VPN","正在建立隧道"));
  pending=true;
  String key=Watch.get(this,"pin");
  String value=Watch.get(this,key);
  if(!key.isEmpty()&&!key.startsWith("sub")&&!Watch.yes(this,Config.protocol(key))&&Config.valid(value)&&!Config.parse(value)[0].matches("[0-9.]+")){
   String host=Config.parse(value)[0];
   h.postDelayed(()->launch(null,java.util.Collections.emptyList()),2200);
   new Thread(()->{
    java.util.List<String> ips=new java.util.ArrayList<>();
    try{
     Network n=getSystemService(ConnectivityManager.class).getActiveNetwork();
     if(n!=null)for(java.net.InetAddress a:n.getAllByName(host))
      if(a instanceof java.net.Inet4Address)ips.add(a.getHostAddress());
    }catch(Exception ignored){}
    h.post(()->launch(host,ips));
   }).start();
  }else launch(null,java.util.Collections.emptyList());
  return START_NOT_STICKY;
 }
 void launch(String host,java.util.List<String> ips){
  if(active!=this||!pending)return;
  pending=false;
  if(host!=null||!ips.isEmpty())Watch.log(this,"系统解析 · "+ips.size()+" 个入口");
  try{
   File dir=getFilesDir();
   config=new File(dir,"config.yaml");
   Files.write(config.toPath(),Config.make(this,dir.toString(),host,ips).getBytes(StandardCharsets.UTF_8));
   new File(dir,"api.sock").delete();
   Builder b=new Builder().setSession("随连").setMtu(1400).addAddress("172.19.0.1",30).addAddress("fdfe:dcba:9876::1",126).addDnsServer("172.19.0.2").addRoute("0.0.0.0",0).addRoute("::",0).addDisallowedApplication(getPackageName()).setMetered(false);
   for(String pkg:Watch.set(this,"bypassApps")){
    try{b.addDisallowedApplication(pkg);}catch(android.content.pm.PackageManager.NameNotFoundException missing){}
   }
   ParcelFileDescriptor[] pipes=ParcelFileDescriptor.createPipe();
   try(ParcelFileDescriptor out=pipes[1];ParcelFileDescriptor tun=b.establish()){
    if(tun==null)throw new IOException();
    pid=spawn(getApplicationInfo().nativeLibraryDir+"/libmihomo.so",dir.toString(),tun.getFd(),out.getFd());
    if(pid<1)throw new IOException();
   }
   final int child=pid;
   new Thread(()->{
    try(BufferedReader rd=new BufferedReader(new InputStreamReader(new ParcelFileDescriptor.AutoCloseInputStream(pipes[0])))){
     String raw;java.util.HashSet<String> printed=new java.util.HashSet<>();
     while((raw=rd.readLine())!=null){
      if(raw.toLowerCase().contains("error")&&raw.toLowerCase().contains("tun")&&raw.toLowerCase().contains("start")){h.post(()->halt(this));}
      if(printed.size()>=10||!(raw.contains("level=error")||raw.contains("level=warning")&&raw.contains("dial")))continue;
      StringBuilder tags=new StringBuilder();
      for(String k:new String[]{"deadline exceeded","timed out","no acceptable","bad credentials","socks5","login","reset by peer","unreachable","no such host","i/o timeout","handshake","rejected","authentication","resolve","unknown escape character","control characters","mapping values","cannot start","invalid leading","unexpected end","fatal","error","permission denied","invalid","Parse config","yaml","unmarshal","provider","directory","no such file","timeout","initialize","unsupported","address","controller","tun","socket","bind","interface","route","dns","rule","proxy","SOCKS","executable","linker","library","cannot","not found","permission","database","geoip","panic","protocol","network","udp","config","bad file descriptor","failed","already","not permitted","locked","refused","EOF","parse","IPCIDR","empty","path","outside","port","encoding","character","api","cache","start","Android","unable","lookup","missing","key","not exist","not support","duplicate","type","geo","operation","connection","load","limit","process","file","expected","not allowed","go runtime","package","system"}){
       if(raw.toLowerCase(java.util.Locale.ROOT).contains(k.toLowerCase(java.util.Locale.ROOT)))tags.append(k).append(" ");
      }
      if(tags.length()>0&&printed.add(tags.toString()))Watch.log(this,"内核诊断 · "+tags);
     }
    }catch(Exception ignored){}
   }).start();
   line="正在检查内核";count=0;
   new Thread(()->{
    int status=-1;
    status=reap(child);
    if(pid==child){pid=0;Watch.log(this,"内核退出 · 状态 "+status);h.post(()->stopSelf());}
   }).start();
   new Thread(()->{
    for(int j=0;j<40&&pid==child;j++){
     try{Thread.sleep(600);String s=inspect(this);if(pid!=child)return;
      if(j<4)continue;
      live=true;line=s;health="";lineOk=true;new Thread(()->report(child,false)).start();Watch.log(this,"内核运行中，待测 · "+s);
      show(child);
      for(int wait:new int[]{5500,10000,15000,25000}){
       Thread.sleep(wait); if(pid!=child)return;
       try{if(wait<=15000)report(child,wait==5500);String selected=inspect(this);if(!line.equals(selected))line=selected;show(child);
        Watch.log(this,"线路复查 · "+(line.startsWith("订阅")?"订阅":line)+" · "+count+" 条");
       }catch(Exception skip){}
      }
      int fails=0;long next=20000;
      while(pid==child){
       synchronized(wakeLock){if(!kicked)try{wakeLock.wait(next);}catch(InterruptedException stop){return;}kicked=false;}
       if(pid!=child)return;
       boolean was=lineOk;
       try{report(child,false);String selected=inspect(this);if(!line.equals(selected))line=selected;show(child);}catch(Exception skip){}
       if(pid!=child)return;
       if(lineOk){if(!was)Watch.log(this,"线路恢复 · "+health);fails=0;next=20000;}
       else{
        fails++;if(was)Watch.log(this,"线路不可用 · "+health);next=Math.min(60000,20000L*fails);
        if(fails>=4&&System.currentTimeMillis()-rebuiltAt>=180000){rebuiltAt=System.currentTimeMillis();Watch.log(this,"线路长时间不可用 · 重建隧道");h.post(()->relaunch());return;}
       }
      }
      return;
     }catch(Exception ignored){}
    }
    if(pid==child){Watch.log(this,"内核未就绪，已断开");h.post(()->stopSelf());}
   }).start();
  }catch(Exception e){Watch.log(this,"启动失败 · "+e.getClass().getSimpleName());stopSelf();}
 }
 static JSONObject api(String path)throws Exception{
  return request(active.getFilesDir(),"GET",path);
 }
 static JSONObject request(File dir,String method,String path)throws Exception{
  try(LocalSocket sock=new LocalSocket()){
   sock.connect(new LocalSocketAddress(dir+"/api.sock",LocalSocketAddress.Namespace.FILESYSTEM));
   sock.setSoTimeout(method.equals("PUT")?24000:(path.contains("delay?")||path.contains("healthcheck?"))?6500:2500);
   sock.getOutputStream().write((method+" "+path+" HTTP/1.0\r\nHost: localhost\r\nConnection: close\r\n\r\n").getBytes("US-ASCII"));
   BufferedReader r=new BufferedReader(new InputStreamReader(sock.getInputStream(),StandardCharsets.UTF_8));
   String status=r.readLine();if(status==null||!status.startsWith("HTTP/1.0 2")&&!status.startsWith("HTTP/1.1 2"))throw new IOException();if(method.equals("PUT"))return new JSONObject();
   String s;while((s=r.readLine())!=null&&!s.isEmpty()){}
   return new JSONObject(r.readLine());
  }
 }
 void report(int child,boolean retry){
  try{
   java.util.ArrayList<String> keys=Config.keys(this);
   boolean any=false;
   String pin=Watch.get(this,"pin");
   for(int i=0;i<keys.size()&&pid==child;i++){
    JSONObject provider=api("/providers/proxies/Route"+(i+1));JSONArray list=provider.getJSONArray("proxies");
    String key=keys.get(i);
    if(key.startsWith("sub")&&list.length()>0){
     JSONObject info=provider.optJSONObject("subscriptionInfo");
     long modified=new File(getFilesDir(),Config.cache(key)).lastModified();
     if(info!=null&&modified>Watch.p(this).getLong("updated_"+key,0))Watch.p(this).edit().putString("quota_"+key,Refresh.stats(info)).putLong("updated_"+key,modified).apply();
     JSONArray choices=new JSONArray();
     String prefix="["+(i+1)+"] ";
     for(int j=0;j<list.length();j++){
      String name=list.getJSONObject(j).optString("name");
      if(name.startsWith(prefix))choices.put(name.substring(prefix.length()));
     }
     if(pid==child&&choices.length()>0)Watch.p(this).edit().putString("nodes_"+key,choices.toString()).apply();
    }
    if(!pin.isEmpty()&&!pin.equals(key))continue;
    int ok=0,done=0;
    for(int j=0;j<list.length();j++){
     JSONObject node=list.getJSONObject(j);
     JSONArray hist=node.optJSONArray("history");
     if(hist!=null&&hist.length()>0){
      done++;
      if(hist.getJSONObject(hist.length()-1).optInt("delay")>0)ok++;
     }
    }
    if(pid!=child)return;
    if(!pin.isEmpty()&&key.startsWith("sub"))continue;
    boolean bad=!pin.isEmpty()&&done>0&&ok==0;
    if(bad){
     Watch.log(this,"固定线路检测失败，未切换");
     startForeground(12,Watch.notification(this,"VPN","固定线路检测失败，未切换"));
    }
    Watch.log(this,"线路 "+(i+1)+" · 可用 "+ok+" / 已测 "+done+" / 共 "+list.length());
    if(ok>0)any=true;
    if(!pin.isEmpty()){lineOk=ok>0;health=ok>0?"线路可用 "+ok+"/"+done:"线路不可用 · 自动重试中";}
    if(i==0&&retry&&!keys.get(i).startsWith("sub")&&ok==0){
     new Thread(()->{
      try{if(pid!=child)return;
       int d=api("/providers/proxies/Route1/Static1/healthcheck?timeout=5000&url=https%3A%2F%2Fwww.gstatic.com%2Fgenerate_204").optInt("delay");
       if(pid==child)Watch.log(this,"主线重试 · "+(d>0?d+" ms":"未通过"));
      }catch(Exception ignored){if(pid==child)Watch.log(this,"主线网页重试失败");}
     }).start();
    }
   }
   if(pid==child&&pin.isEmpty()){lineOk=any;health=any?"线路可用":"线路不可用 · 自动重试中";}
  }catch(Exception ignored){}
 }
 void show(int child){if(pid!=child)return;try{startForeground(12,Watch.notification(this,"VPN",line+(health.isEmpty()?"":" · "+health)));}catch(Exception ignored){}}
 void relaunch(){
  if(active!=this)return;
  int child=pid;pid=0;live=false;line="";health="";count=0;
  if(child>0)try{Os.kill(child,OsConstants.SIGKILL);}catch(Exception ignored){}
  if(config!=null)config.delete();
  pending=false;kicked=false;
  try{onStartCommand(new Intent(this,Tunnel.class),0,1);}catch(Exception e){Watch.log(this,"重建失败 · "+e.getClass().getSimpleName());stopSelf();}
 }
 static String inspect(Context c)throws Exception{
   JSONObject o=api("/proxies/Auto");String now=o.getString("now");
   count=o.getJSONArray("all").length();
   return now.equals("REJECT")?"无匹配节点，已拒绝连接":now.matches("Static[0-9]+")?"静态线路 "+now.substring(6):("订阅 · "+now);
 }
 public void onRevoke(){stopSelf();}
 public void shutdown(){
  if(active!=this)return; active=null;
  int child=pid;pid=0;live=false;line="";health="";lineOk=true;count=0;
  kicked=true;synchronized(wakeLock){wakeLock.notifyAll();}
  if(child>0)try{Os.kill(child,OsConstants.SIGKILL);}catch(Exception ignored){}
  if(config!=null)config.delete();
  Watch.log(this,"随连 VPN 已停止");
 }
 public void onDestroy(){try{getSystemService(ConnectivityManager.class).unregisterNetworkCallback(netCb);}catch(Exception ignored){}shutdown();super.onDestroy();
 }
}
