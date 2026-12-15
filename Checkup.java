package app.suilian.mobile;
import android.app.*;
import android.net.*;
import android.widget.*;
import java.net.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import static app.suilian.mobile.Watch.*;

class Checkup {
 final Main a;
 final Probe probe=new Probe();
 final ConnectivityManager cm;
 ConnectivityManager.NetworkCallback callback;
 Network network;
 Process core; File dir;
 volatile Thread worker;
 volatile boolean finished;
 final String key,node;
 final boolean cell,batch;
 final int size;
 final StringBuilder result=new StringBuilder();
 TextView display;AlertDialog dialog;
 Checkup(Main a,String key,String node,boolean cell,boolean batch,int size){
  this.a=a;this.key=key;this.node=node;this.cell=cell;this.batch=batch;this.size=size;
  cm=a.getSystemService(ConnectivityManager.class);
 }
 static void menu(Main a){
  ArrayList<String> keys=Config.keys(a);
  ArrayList<String> labels=new ArrayList<>();labels.add("手机当前网络（不经过随连代理）");
  for(int i=0;i<keys.size();i++)labels.add("线路 "+(i+1)+(keys.get(i).startsWith("sub")?"   订阅节点":"   静态代理"));
  new AlertDialog.Builder(a).setTitle("网络检测 · 选择测试对象").setItems(labels.toArray(new String[0]),(d,i)->choose(a,i==0?"":keys.get(i-1))).setNegativeButton("取消",null).show();
 }
 static void choose(Main a,String k){
  if(!k.startsWith("sub")){options(a,k,"");return;}
  try{
   JSONArray nodes=new JSONArray(get(a,"nodes_"+k));if(nodes.length()==0)throw new IOException();
   String[] items=new String[nodes.length()+1];items[0]="批量测延迟 · "+nodes.length()+" 个节点";
   for(int i=1;i<items.length;i++)items[i]=nodes.getString(i-1);
   new AlertDialog.Builder(a).setTitle("批量检测或选择一个节点").setItems(items,(d,i)->{
    if(i==0)a.confirm("批量检测","每个节点请求一次 Google 204，使用订阅流量。不会改变选线。",()->new Checkup(a,k,"",false,true,0).start());
    else options(a,k,items[i]);
   }).setNegativeButton("取消",null).show();
  }catch(Exception e){a.toast("请先在线路页立即更新订阅");}
 }
 static void options(Main a,String k,String n){
  String[] labels={"快速体检 · 查出口和网站","出门预检 · 用手机流量测试","轻量测速 · 下载 2 / 上传 1 MiB","完整测速 · 下载 16 / 上传 4 MiB"};
  new AlertDialog.Builder(a).setTitle(k.isEmpty()?"手机直连":n.isEmpty()?"静态代理":n).setItems(k.startsWith("sub")?new String[]{labels[0],labels[2],labels[3]}:labels,(d,x)->{
   int i=k.startsWith("sub")&&x>0?x+1:x;
   Runnable go=()->new Checkup(a,k,n,i==1,false,i<2?0:i==2?2:16).start();
   if(i>=2)a.confirm("开始测速？","通过 Cloudflare 上传随机数据并下载测试数据。共约 "+(i==2?3:20)+" MiB，另计协议开销，可能消耗套餐流量。",go);
   else if(i==1)a.confirm("使用少量手机流量？","保持 WiFi 连接，用移动数据检查"+(k.isEmpty()?"基础网络，未测试任何代理。":"所选静态代理和网页。不会启动系统 VPN。"),go);
   else go.run();
  }).setNegativeButton("取消",null).show();
 }
 static void identify(Main a,String k){
  a.confirm("查询并命名这条线路？","通过这条代理请求 IPinfo。对方可见出口 IP，查询结果仅作参考。不会发送订阅链接或密码。",()->new Checkup(a,k,"",false,false,-1).start());
 }
 void start(){
  if(a.checkup!=null&&!a.checkup.finished){a.toast("检测正在结束，请稍候");return;}
  a.checkup=this;
  ScrollView scroll=new ScrollView(a);LinearLayout l=a.box(null,false,a.white,18);scroll.addView(l);
  display=a.txt(l,"准备中…",15,a.navy,false);display.setTextIsSelectable(true);
  dialog=new AlertDialog.Builder(a).setTitle(size<0?"出口信息":batch?"节点延迟排行":size>0?"上传与下载":cell?"出门预检":"网络体检").setView(scroll).setNegativeButton("停止",null).create();
  dialog.setOnDismissListener(d->cancel());dialog.show();
  worker=new Thread(this::run,"suilian-test");worker.start();
  a.h.postDelayed(timeout,batch?300000:90000);
 }
 final Runnable timeout=()->{if(!finished){cancel();show("检测已超时，请稍后重试");}};
 void cancel(){if(!finished){probe.cancel();if(worker!=null)worker.interrupt();}}
 void show(String s){a.runOnUiThread(()->{if(dialog.isShowing())display.setText(s);});}
 void say(String s){result.append(s).append("\n");show(result.toString());}
 Network cellular()throws Exception{
  ArrayBlockingQueue<Network> q=new ArrayBlockingQueue<>(1);
  callback=new ConnectivityManager.NetworkCallback(){public void onAvailable(Network n){q.offer(n);}};
  cm.requestNetwork(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),callback,10000);
  Network n=q.poll(11,TimeUnit.SECONDS);
  if(n==null)throw new Probe.Failure("拿不到移动数据，请检查 SIM 卡和流量开关");
  return n;
 }
 Socket dial(String host,int port)throws Exception{
  if(core!=null){
   if(!core.isAlive())throw new Probe.Failure("临时检测服务已停止");
   Socket s=new Socket(java.net.Proxy.NO_PROXY);s.connect(new InetSocketAddress("127.0.0.1",port),1500);return s;
  }
  IOException last=new UnknownHostException();
  for(InetAddress ip:network.getAllByName(host)){
   probe.check();Socket s=new Socket(java.net.Proxy.NO_PROXY);
   try{network.bindSocket(s);s.connect(new InetSocketAddress(ip,port),3000);return s;}
   catch(IOException e){s.close();last=e;}
  }
  throw last;
 }
 void run(){
  try{
   show(cell?"正在请求移动数据…":"正在获取网络…");
   say((key.isEmpty()?"手机直连":"线路 "+(Config.keys(a).indexOf(key)+1)+(node.isEmpty()?"":" · "+node))+"  /  "+(cell?"出门预检":"当前网络"));
   network=cell?cellular():cm.getActiveNetwork();
   NetworkCapabilities caps=network==null?null:cm.getNetworkCapabilities(network);
   if(caps==null||cell&&!caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))throw new Probe.Failure("所选网络不可用");
   say(caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"移动数据已连接":caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"WiFi 已连接":"其他网络");
   probe.dial=this::dial;
   if(size==0&&!batch){
    try{long start=System.nanoTime();network.getAllByName("www.baidu.com");say("系统 DNS 可用 · "+(System.nanoTime()-start)/1000000+" ms");}
    catch(Exception e){say("系统 DNS 测试未通过");}
   }
   if(cell&&!key.isEmpty()){
    try{probe.request("www.baidu.com","/",0,0);say("流量直连百度 · HTTP "+probe.code);}
    catch(Exception e){say("流量直连 · "+Probe.reason(e));}
   }
   if(key.startsWith("sub")){JSONArray nodes=prepare();if(batch){rank(nodes);return;}}
   else if(!key.isEmpty()){
    String v=get(a,key);if(!Config.valid(v))throw new Probe.Failure("请检查线路配置");
    probe.proxy=Config.parse(v);probe.http=yes(a,Config.protocol(key));
   }
   probe.check();
   if(size<0){
    String saved=get(a,key);
    String body=probe.request("ipinfo.io","/json",0,8192);
    if(probe.code!=200)throw new Probe.Failure("查询服务暂不可用 · "+probe.code);
    JSONObject info=new JSONObject(body);
    String country=info.optString("country"),ip=info.optString("ip");
    if(!country.matches("[A-Z]{2}")||!InetAddresses.isNumericAddress(ip))throw new Probe.Failure("未返回完整出口信息");
    String label=new Locale("",country).getDisplayCountry(Locale.CHINA)+" · "+info.optString("city").replaceAll("[\\p{C}]","");
    if(label.length()>70)label=label.substring(0,70);
    say(label+"\\n出口 IP  "+ip+"\\n"+info.optString("org","未提供运营商"));
    if(!probe.stopped&&saved.equals(get(a,key))){
     p(a).edit().putString("label_"+key,label).apply();say("已更新显示名称，线路未切换");
     a.runOnUiThread(()->{if(!a.isDestroyed())a.draw();});
    }return;
   }
   try{
    String ip=probe.request("api.ipify.org","/",0,128);
    if(probe.code==200&&InetAddresses.isNumericAddress(ip))say("出口 IP  "+ip);
    else say("出口查询未返回有效 IP");
   }catch(Probe.Failure f){throw f;}catch(Exception e){say("出口查询 · "+Probe.reason(e));}
   if(size>0){
    show(result+"正在测 HTTPS 延迟…");
    long[] samples=new long[3];
    try{
     for(int i=0;i<3;i++){
      probe.check();probe.request("speed.cloudflare.com","/__down?bytes=0",0,0);
      if(probe.code/100!=2)throw new IOException();
      samples[i]=probe.elapsed/1000000;
     }
     long change=(Math.abs(samples[1]-samples[0])+Math.abs(samples[2]-samples[1]))/2;
     Arrays.sort(samples);
     say("HTTPS 延迟 "+samples[1]+" ms · 波动 "+change+" ms");
    }catch(Exception e){say("延迟采样不足");}
    for(boolean up:new boolean[]{false,true}){
     probe.check();String title=up?"上传":"下载";show(result+title+"测速中…");
     try{say(title+"    "+probe.speed((up?(size==2?1:4):size)*1048576,up));}
     catch(Exception e){say(title+" · "+Probe.reason(e));}
    }
    say("单连接估算，包含请求往返时间");return;
   }
   int ok=0;
   for(String[] site:new String[][]{{"百度","www.baidu.com","/"},{"Google","www.gstatic.com","/generate_204"},{"GitHub","github.com","/"},{"ChatGPT","chatgpt.com","/"},{"YouTube","www.youtube.com","/"}}){
    probe.check();show(result+"正在检查 "+site[0]+"…");
    try{
     probe.request(site[1],site[2],0,0);
     boolean pass=probe.code>=200&&probe.code<400;
     if(pass)ok++;
     say(site[0]+"   "+(pass?"可达":"受限")+" · "+probe.code+" · "+probe.elapsed/1000000+" ms");
    }catch(Exception e){say(site[0]+" · "+Probe.reason(e));}
   }
   say("\n网站可达 "+ok+" / 5 · 含握手耗时\n仅检查 HTTPS 响应，未验证登录或系统 VPN。");
  }catch(Exception e){if(!probe.stopped)say(Probe.reason(e));}
  finally{
   if(callback!=null)try{cm.unregisterNetworkCallback(callback);}catch(Exception ignored){}
   if(core!=null){core.destroyForcibly();try{core.waitFor(2,TimeUnit.SECONDS);}catch(Exception ignored){}}
   if(dir!=null)Refresh.clean(dir);
   finished=true;a.h.removeCallbacks(timeout);
   a.runOnUiThread(()->{if(dialog.isShowing())dialog.getButton(-2).setText("完成");});
  }
 }
 JSONArray prepare()throws Exception{
  File cache=new File(a.getFilesDir(),Config.cache(key));
  if(!cache.isFile())throw new Probe.Failure("订阅未缓存，请先点立即更新");
  dir=Files.createTempDirectory(a.getCacheDir().toPath(),"test").toFile();
  Files.copy(cache.toPath(),new File(dir,"nodes.yaml").toPath());
  String y="log-level: silent\nexternal-controller-unix: "+Config.q(dir+"/api.sock")+"\n";
  if(!batch){
   int port;try(ServerSocket ss=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){port=ss.getLocalPort();}
   String secret=UUID.randomUUID().toString();
   y+="port: "+port+"\nallow-lan: false\nbind-address: 127.0.0.1\nauthentication: ['probe:"+secret+"']\n";
   probe.proxy=new String[]{"127.0.0.1",""+port,"probe",secret};probe.http=true;
  }
  y+="proxy-providers:\n  Sample:\n    type: file\n    path: ./nodes.yaml\n    override:\n      additional-prefix: 'SL-'\n";
  if(!batch)y+="proxy-groups:\n  - name: Single\n    type: select\n    use: [Sample]\n    filter: "+Config.q(Config.exact("SL-"+node))+"\n    empty-fallback: REJECT\nrules:\n  - MATCH,Single\n";
  else y+="rules:\n  - MATCH,REJECT\n";
  Files.write(new File(dir,"config.yaml").toPath(),y.getBytes("UTF-8"));
  core=new ProcessBuilder(a.getApplicationInfo().nativeLibraryDir+"/libmihomo.so","-d",dir.toString()).redirectErrorStream(true).redirectOutput(new File("/dev/null")).start();
  for(int i=0;i<50&&core.isAlive();i++){
   Thread.sleep(150);
   try{
    JSONArray nodes=Tunnel.request(dir,"GET","/providers/proxies/Sample").getJSONArray("proxies");
    if(nodes.length()==0)continue;
    if(!batch&&!("SL-"+node).equals(Tunnel.request(dir,"GET","/proxies/Single").getString("now")))throw new Probe.Failure("节点已变化，请更新订阅");
    return nodes;
   }catch(Probe.Failure e){throw e;}catch(Exception retry){}
  }
  throw new Probe.Failure("无法读取订阅节点，请更新订阅");
 }
 void rank(JSONArray nodes)throws Exception{
  ExecutorService pool=Executors.newFixedThreadPool(4);
  CompletionService<Map.Entry<Integer,String>> tasks=new ExecutorCompletionService<>(pool);
  TreeMap<Integer,List<String>> sorted=new TreeMap<>();int ok=0,total=0;
  try{
   for(int j=0;j<nodes.length();j++){
    String name=nodes.getJSONObject(j).getString("name");
    if(name.matches("^SL-\\s*(剩余流量|套餐到期|距离下次重置|流量重置|到期时间).*"))continue;
    total++;
    tasks.submit(()->{
     int ms=0;
     try{if(!probe.stopped&&name.startsWith("SL-"))ms=Tunnel.request(dir,"GET","/providers/proxies/Sample/"+Uri.encode(name)+"/healthcheck?timeout=5000&url=https%3A%2F%2Fwww.gstatic.com%2Fgenerate_204").optInt("delay");}catch(Exception ignored){}
     return new AbstractMap.SimpleEntry<>(ms>0?ms:Integer.MAX_VALUE,name.startsWith("SL-")?name.substring(3):name);
    });
   }
   for(int j=1;j<=total;j++){
    probe.check();Map.Entry<Integer,String> r=tasks.take().get();
    sorted.computeIfAbsent(r.getKey(),x->new ArrayList<>()).add(r.getValue());
    if(r.getKey()!=Integer.MAX_VALUE)ok++;
    show("已检测 "+j+" / "+total+"   可用 "+ok);
   }
   if(total==0)throw new Probe.Failure("没有可检测的节点");
   StringBuilder b=new StringBuilder("可用 "+ok+" / "+total+" · 未更改选线\n\n");
   sorted.forEach((ms,list)->{for(String name:list)b.append(ms==Integer.MAX_VALUE?"未通过":ms+" ms").append("   ").append(name).append("\n");});
   show(b.toString());
  }finally{pool.shutdownNow();}
 }
}
