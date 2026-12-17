package app.suilian.mobile;
import android.app.*;
import android.os.*;
import android.net.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.provider.Settings;
import java.util.*;
import java.io.*;
import static app.suilian.mobile.Watch.*;
public class Main extends Activity{
 int navy=0xff10354a,teal=0xff007b70,mute=0xff567081,bg=0xfff1f6f7,white=-1;
 final Imports imports=new Imports(this);
 public void onRequestPermissionsResult(int req,String[] perms,int[] grants){
  super.onRequestPermissionsResult(req,perms,grants);
  if(req==81){if(grants.length>0&&grants[0]==0)imports.camera();else toast("相机未授权，可从相册识别");}
 }
 Checkup checkup;
 public void onDestroy(){if(checkup!=null)checkup.cancel();super.onDestroy();}
 int tab;
 LinearLayout page;
 TextView status,detail,desktopCheck;
 Handler h=new Handler(Looper.getMainLooper());
 int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 GradientDrawable shape(int color,int rad){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(rad));return g;}
 LinearLayout box(LinearLayout parent,boolean row,int color,int pad){
  LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);l.setBackground(shape(color,19));int n=dp(pad);l.setPadding(n,n,n,n);
  if(parent!=null){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(11);parent.addView(l,lp);}return l;
 }
 TextView txt(LinearLayout l,String s,int size,int color,boolean bold){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(4),0,dp(5));t.setLineSpacing(dp(2),1);if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);l.addView(t);return t;
 }
 void btn(LinearLayout l,String s,boolean primary,Runnable run){
  TextView t=txt(l,s,15,primary?white:teal,true);t.setGravity(17);t.setBackground(shape(primary?teal:0xffe3f5f0,13));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(l.getOrientation()==0?0:-1,dp(48),l.getOrientation()==0?1:0);
  lp.setMargins(dp(2),dp(6),dp(2),0);t.setLayoutParams(lp);t.setOnClickListener(v->run.run());
 }
 LinearLayout card(String title,String sub){LinearLayout l=box(page,false,white,16);txt(l,title,18,navy,true);if(!sub.isEmpty())txt(l,sub,14,mute,false);return l;}
 void confirm(String title,String msg,Runnable r){new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setNegativeButton("取消",null).setPositiveButton("确定",(d,i)->r.run()).show();}
 void save(String k,boolean v){p(this).edit().putBoolean(k,v).apply();}
 void sync(){if(yes(this,"on"))startForegroundService(new Intent(this,Watch.class));else stopService(new Intent(this,Watch.class));draw();}
 void consent(){
  Intent i=VpnService.prepare(this);
  if(i==null){toast("VPN 已授权");return;}startActivityForResult(i,7);
 }
 public void onActivityResult(int req,int result,Intent i){super.onActivityResult(req,result,i);if(req>=81&&req<=86){if(result==RESULT_OK)imports.result(req,i);return;}if(result==RESULT_OK){toast("VPN 已授权");draw();}}
 void settings(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
 void home(String name){
  if(name.isEmpty()){toast("请先连接 WiFi 并允许精确位置");return;}
  Set<String> a=set(this,"homes");a.add(name);p(this).edit().putStringSet("homes",a).apply();sync();
 }
 String fresh(boolean sub){return (sub?"sub":"main")+UUID.randomUUID().toString().replace("-","");}
 String mode(){
  String k=get(this,"pin");
  if(!get(this,"area").isEmpty())return "线路 "+(Config.keys(this).indexOf(k)+1)+" · "+get(this,"area")+(yes(this,"fast")?" · 低延迟优先":" · 顺序优先");
  return k.isEmpty()?"自动 · 按顺序切换":"固定 · 线路 "+(Config.keys(this).indexOf(k)+1)+(k.startsWith("sub")?" · "+get(this,"pinnedNode"):"");
 }
 void refresh(String k){
  if(!Refresh.busy.compareAndSet(false,true)){toast("正在更新，请稍候");return;}
  toast("正在更新订阅…");
  new Thread(()->{
   String text;
   try{int count=Refresh.fetch(this,k);text="订阅已更新 · "+count+" 个节点";}
   catch(Exception e){text="更新失败 · "+e.getClass().getSimpleName();android.util.Log.i("Suilian","刷新失败 "+e.getClass().getSimpleName());}
   Refresh.busy.set(false);
   String note=text;Watch.log(this,note);
   runOnUiThread(()->{if(!isDestroyed()){draw();toast(note);}});
  }).start();
 }
 void region(String k){
  String[] labels=Config.regions.clone();
  try{
   org.json.JSONArray nodes=new org.json.JSONArray(get(this,"nodes_"+k));
   for(int i=0;i<labels.length;i++){
    int matches=0;
    java.util.regex.Pattern pat=java.util.regex.Pattern.compile(Config.filter(labels[i]));
    for(int j=0;j<nodes.length();j++)if(pat.matcher(nodes.getString(j)).find())matches++;
    labels[i]+="   ·   "+matches+" 个";
   }
  }catch(Exception ignored){}
  new AlertDialog.Builder(this).setTitle("只用哪个地区？按节点名称识别").setItems(labels,(d,i)->{
   if(labels[i].endsWith("   ·   0 个")){toast("暂无匹配节点，请更新订阅");return;}
   new AlertDialog.Builder(this).setTitle(Config.regions[i]+" · 选择策略").setItems(new String[]{"顺序优先 · 失效才换","速度优先 · 选低延迟节点"},(a,j)->pin(k,"",Config.regions[i],j==1)).setNegativeButton("取消",null).show();
  }).setNegativeButton("取消",null).show();
 }
 void pin(String k,String node){pin(k,node,"",false);}
 void pin(String k,String node,String area,boolean fast){
  boolean restart=Tunnel.live||!Tunnel.line.isEmpty();
  String msg=k.isEmpty()?"线路不可用时按顺序更换，出口 IP 可能变化。":"仅用线路 "+(Config.keys(this).indexOf(k)+1)+" "+node+"。故障时不切换，可能无法联网。";
  if(!area.isEmpty())msg="只在这份订阅的「"+area+"」内"+(fast?"优先选低延迟节点":"按顺序选可用节点")+"。出口 IP 可能变化。无匹配节点时拒绝连接。";
  confirm(k.isEmpty()?"开启自动换线？":"固定这条线路？",msg+(restart?"\n需要重连 VPN，期间可能短暂直连。":""),()->{
   p(this).edit().putString("area",area).putBoolean("fast",fast).putString("pin",k).putString("pinnedNode",node).apply();
   if(restart){vpn(this,false);h.postDelayed(()->vpn(this,true),1200);}
   draw();
  });
 }
 void pick(String key){
  if(!key.startsWith("sub")){pin(key,"");return;}
  try{
   org.json.JSONArray a=new org.json.JSONArray(get(this,"nodes_"+key));
   if(a.length()==0)throw new Exception();
   String[] list=new String[a.length()];
   for(int j=0;j<list.length;j++)list[j]=a.getString(j);
   new AlertDialog.Builder(this).setTitle("指定订阅里的一个节点").setItems(list,(d,i)->pin(key,list[i])).setNegativeButton("取消",null).show();
  }catch(Exception e){toast("请先连接随连约 10 秒，加载订阅节点");}
 }
 void move(String k,int offset){
  if(Tunnel.live||!Tunnel.line.isEmpty()){toast("请先停止随连 VPN");return;}
  ArrayList<String> keys=Config.keys(this);int i=keys.indexOf(k);
  if(i<0||i+offset<0||i+offset>=keys.size())return;
  Collections.swap(keys,i,i+offset);
  p(this).edit().putString("order",String.join(",",keys)).apply();draw();
 }
 void saveLine(String k,String val,boolean http){
  if(Tunnel.live||!Tunnel.line.isEmpty()){toast("请先停止随连 VPN");return;}
  if(k.equals(get(this,"pin"))){toast("请先解除固定或固定其他线路");return;}
  if(k.startsWith("sub")){
   if(!val.isEmpty()&&(!val.startsWith("https://")||Uri.parse(val).getHost()==null)){toast("需要 HTTPS 订阅链接");return;}
   new File(getFilesDir(),Config.cache(k)).delete();
  }else{
   if(!val.isEmpty()&&!Config.valid(val)){toast("请检查代理格式");return;}

  }
  ArrayList<String> keys=Config.keys(this);
  if(val.isEmpty())keys.remove(k);else if(!keys.contains(k))keys.add(k);
  p(this).edit().remove("label_"+k).remove("quota_"+k).remove("updated_"+k).remove("nodes_"+k).putString(k,val).putBoolean(Config.protocol(k),http).putString("order",String.join(",",keys)).apply();draw();toast(val.isEmpty()?"已移除":"已保存到本机");if(k.startsWith("sub")&&!val.isEmpty())refresh(k);
 }
 void input(String k){
  boolean sub=k.startsWith("sub"),wifi=k.equals("wifi");
  EditText t=new EditText(this);t.setSingleLine();t.setHint(wifi?"输入 WiFi 名称":sub?"https://…":"主机:端口:用户名:密码");
  if(!wifi)t.setInputType(129);
  LinearLayout l=box(null,false,white,18);l.addView(t);
  CheckBox http=new CheckBox(this);http.setText("使用 HTTP 代理（默认 SOCKS5）");http.setChecked(yes(this,Config.protocol(k)));
  if(!wifi&&!sub)l.addView(http);
  new AlertDialog.Builder(this).setTitle(wifi?"添加家庭网络":sub?"Clash 订阅":"静态代理").setView(l).setNegativeButton("取消",null).setPositiveButton("保存",(d,i)->{
   String v=t.getText().toString().trim();if(v.isEmpty())return;
   if(wifi)home(v);else saveLine(k,v,http.isChecked()||v.startsWith("http://"));
  }).show();
 }
 void incoming(Intent i){
  if(i==null||!i.hasExtra("paste")||Pair.kp==null)return;
  try{
   String v=Pair.read(i.getStringExtra("paste")).trim();
   boolean sub=v.startsWith("https://");
   if(!sub&&!Config.valid(v)){toast("未识别代理格式");return;}
   String label=sub?Uri.parse(v).getHost():Config.parse(v)[0];
   confirm("保存到本机？",(sub?"新增订阅 · ":"新增静态代理 · ")+label,()->saveLine(fresh(sub),v,v.startsWith("http://")));
  }catch(Exception e){toast("接收已过期");}
 }
 public void onNewIntent(Intent i){super.onNewIntent(i);incoming(i);}
 public void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  if(yes(this,"on")&&!live)startForegroundService(new Intent(this,Watch.class));
  draw();incoming(getIntent());
 }
 Runnable tick=new Runnable(){public void run(){
   if(status!=null){Net n=new Net(Main.this);status.setText(n.ss.isEmpty()?n.state:n.ss);detail.setText(n.state+"   ·   "+(live?"监听中":"自动化暂停")+"\n"+(Tunnel.live?"内核运行中 · "+Tunnel.line+" · "+Tunnel.count+" 条"+(Tunnel.health.isEmpty()?"":" · "+Tunnel.health):Tunnel.line.isEmpty()?"随连 VPN 未运行":Tunnel.line));}
  if(desktopCheck!=null)desktopCheck.setText(DesktopCheck.summary(Main.this)); h.postDelayed(this,2500);
 }};
 public void onResume(){super.onResume();draw();h.post(tick);}
 public void onPause(){h.removeCallbacks(tick);super.onPause();}
 void draw(){
  desktopCheck=status=detail=null;
  LinearLayout root=box(null,false,bg,0);root.setFitsSystemWindows(true);
  LinearLayout bar=box(root,true,bg,14);
  txt(bar,"随连   /   "+new String[]{"网络概览","我的线路","场景规则","运行记录"}[tab],21,navy,true);
  ScrollView sc=new ScrollView(this);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  page=box(null,false,bg,14);page.setPadding(dp(14),0,dp(14),dp(12));sc.addView(page);
  LinearLayout nav=box(root,true,white,7);
  for(int j=0;j<4;j++){int k=j;btn(nav,new String[]{"首页","线路","自动化","诊断"}[k],tab==j,()->{tab=k;draw();});}
  Net n=new Net(this);
  if(tab==0){
   LinearLayout head=box(page,false,navy,20);txt(head,"●   当前连接",13,0xff76eed1,true);
   status=txt(head,n.ss.isEmpty()?n.state:n.ss,27,white,true);
   detail=txt(head,n.state+"   ·   "+(live?"监听中":"自动化暂停")+"\n"+(Tunnel.live?"内核运行中 · "+Tunnel.line+(Tunnel.health.isEmpty()?"":" · "+Tunnel.health):"随连 VPN 未运行"),15,0xffcbe4ef,false);
   LinearLayout row=box(head,true,navy,0);
   btn(row,"连接",true,()->{if(VpnService.prepare(this)!=null)consent();else vpn(this,true);});
   btn(row,"断开",false,()->vpn(this,false));
   btn(card("网络检测","查出口 IP、测网速，或保持 WiFi 做移动数据预检。"),"一键体检 / 出门预检",true,()->Checkup.menu(this));
   LinearLayout a=card("家庭网络  ·  "+set(this,"homes").size()+" 个","回家停用随连 VPN，离开后按线路设置连接。\n首次使用请依次授权、添加家庭网络和线路。");
   btn(a,"添加当前 WiFi",false,()->home(n.ss));
   btn(a,"管理自动化",true,()->{tab=2;draw();});
   LinearLayout b=card("线路优先级","已添加 "+Config.keys(this).size()+" 条线路 · "+mode());
   btn(b,"管理线路",false,()->{tab=1;draw();});
   btn(card("VPN 授权",VpnService.prepare(this)==null?"已授权":"会取代本机其他 VPN 应用的授权"),"检查并授权",false,this::consent);
  }else if(tab==1){
   btn(card("智能导入","完整中转代理、订阅、二维码、文件与换机备份"),"＋  粘贴或扫码导入",true,imports::menu);
   Routing.panel(this);
   ArrayList<String> keys=Config.keys(this);
   String pin=get(this,"pin");
   LinearLayout policy=card(mode(),!get(this,"area").isEmpty()?"只在所选范围内自动选节点，不切换到其他线路。":pin.isEmpty()?"故障时按顺序换线。订阅按原顺序选可用节点。":"只用指定节点。断线不换节点，离家自动连接规则不受影响。");
   Switch toggle=new Switch(this);toggle.setText("跨线路自动切换");toggle.setTextColor(navy);toggle.setChecked(pin.isEmpty());policy.addView(toggle,new LinearLayout.LayoutParams(-1,dp(48)));
   toggle.setOnClickListener(v->{
    toggle.setChecked(pin.isEmpty());
    if(!pin.isEmpty()){pin("","");return;}
    if(keys.isEmpty()){toast("请先添加线路");return;}
    String[] titles=new String[keys.size()];
    for(int j=0;j<titles.length;j++)titles[j]="线路 "+(j+1)+(keys.get(j).startsWith("sub")?" · 订阅（选节点）":" · 静态代理");
    new AlertDialog.Builder(this).setTitle("关闭自动换线，固定哪一条？").setItems(titles,(d,i)->pick(keys.get(i))).setNegativeButton("取消",null).show();
   });
   LinearLayout l=card("管理线路","添加和排序前请断开随连 VPN。");
   LinearLayout add=box(l,true,white,0);
   btn(add,"＋ 静态代理",true,()->input(fresh(false)));
   btn(add,"＋ 订阅",true,()->input(fresh(true)));
   for(String k:keys){
    int i=keys.indexOf(k)+1;
    boolean sub=k.startsWith("sub");String v=get(this,k);
    boolean local=k.startsWith("subfile");
    LinearLayout a=card("线路 "+i+(local?"   本地节点":sub?"   订阅":"   静态代理"),local?"本地导入 · 不联网更新":sub?Uri.parse(v).getHost():(yes(this,Config.protocol(k))?"HTTP":"SOCKS5")+"  ·  "+Config.parse(v)[0]+":"+Config.parse(v)[1]);
    if(local)btn(a,"限定地区 / 速度优先",false,()->region(k));
    if(sub&&!local){
     long updated=p(this).getLong("updated_"+k,0);
     String q=get(this,"quota_"+k);
     txt(a,q.isEmpty()?"点立即更新获取流量和有效期":q,15,teal,true);
     if(updated>0)txt(a,"上次同步 "+android.text.format.DateFormat.format("MM-dd HH:mm",updated),13,mute,false);
     btn(a,"限定地区 / 速度优先",false,()->region(k));
     LinearLayout up=box(a,true,white,0);
     btn(up,"立即更新",false,()->refresh(k));
     boolean manual=yes(this,"manual_"+k);
     btn(up,manual?"自动更新 · 关":"自动更新 · 开",false,()->{save("manual_"+k,!manual);draw();toast((manual?"运行时每 24 小时更新":"仅手动更新")+"，下次连接生效");});
    }
    if(!sub){
     if(!get(this,"label_"+k).isEmpty())txt(a,get(this,"label_"+k),16,teal,true);
     btn(a,"查出口地区并命名",false,()->Checkup.identify(this,k));
    }
    btn(a,sub?"批量检测 / 单节点测速":"测试线路 / 测速",false,()->Checkup.choose(this,k));
    btn(a,sub?"选择并固定节点":k.equals(pin)?"已固定":"固定这条线路",!k.equals(pin),()->pick(k));
    LinearLayout row=box(a,true,white,0);
    if(i>1)btn(row,"上移",false,()->move(k,-1));
    if(i<keys.size())btn(row,"下移",false,()->move(k,1));
    if(!local)btn(row,"替换",false,()->input(k));
    btn(row,"移除",false,()->confirm("移除线路 "+i+"？","只删除手机里的配置。",()->saveLine(k,"",false)));
   }
   btn(l,"电脑加密传入",false,()->{try{Pair.open();toast("已就绪，等待本次传入");}catch(Exception e){toast("生成密钥失败");}});
   btn(l,"查询当前线路",false,()->new Thread(()->{try{String x=Tunnel.inspect(this);Tunnel.line=x;runOnUiThread(()->toast(x+" · 共 "+Tunnel.count+" 条"));}catch(Exception e){runOnUiThread(()->toast("请先连接随连 VPN"));}}).start());
  }else if(tab==2){
   LinearLayout a=card("自动化总开关",live?"网络监听中，暂停不会断开 VPN":"暂停中");
   btn(a,live?"暂停监听":"启用监听",true,()->{save("on",!live);sync();});
   btn(a,yes(this,"auto")?"离家自动连接 · 已开":"离家自动连接 · 已关",false,()->{save("auto",!yes(this,"auto"));sync();});
   LinearLayout l=card("家庭 WiFi","按名称匹配代理规则，同名热点也会停用代理。");
   for(String ss:set(this,"homes"))btn(l,ss+"   ×",false,()->confirm("移除网络？",ss,()->{Set<String> s=set(this,"homes");s.remove(ss);Set<String> tr=set(this,"trusted");tr.removeIf(x->x.startsWith(ss+"\n"));p(this).edit().putStringSet("homes",s).putStringSet("trusted",tr).apply();sync();}));
   btn(l,"添加当前 WiFi",true,()->home(n.ss));btn(l,"手动输入名称",false,()->input("wifi"));
   LinearLayout d=card("无线调试",""); desktopCheck=txt(d,DesktopCheck.summary(this),14,mute,false);
   btn(d,"信任当前接入点",false,()->{if(n.ap.isEmpty()||!n.state.equals(HOME)){toast("请先添加当前加密家庭 WiFi");return;}confirm("信任当前接入点？",n.ap,()->{Set<String>s=set(this,"trusted");s.add(n.ap);p(this).edit().putStringSet("trusted",s).apply();sync();});});
   btn(d,yes(this,"debug")?"停用调试规则":"启用调试规则",true,()->{if(!yes(this,"debug")&&(!adbCan(this)||!set(this,"trusted").contains(n.ap))){toast("请检查系统授权和信任列表");return;}save("debug",!yes(this,"debug"));sync();});
   btn(d,"清空信任并停用规则",false,()->{p(this).edit().remove("trusted").putBoolean("debug",false).apply();sync();});
  }else{
   LinearLayout d=card("系统权限","定位用于识别 WiFi。请在系统设置里选始终允许精确位置，并允许后台运行。\nVPN   "+(VpnService.prepare(this)==null?"已授权":"待授权")+"     定位   "+(checkSelfPermission("android.permission.ACCESS_BACKGROUND_LOCATION")==0?"已授权":"待授权"));
   btn(d,"申请定位和通知",false,()->requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION","android.permission.POST_NOTIFICATIONS"},5));
   btn(d,"打开系统设置",false,this::settings);btn(d,"授权 VPN",false,this::consent);
   card("最近活动",get(this,"log").isEmpty()?"暂无记录":get(this,"log"));
   card("随连  1.3.1   ·   ARM64","ZXing 3.5.3 · Apache 2.0\nMihomo  v1.19.35  ·  GPL-3.0\ngithub.com/MetaCubeX/mihomo\n配置保存在本机应用私有目录。");
  }
  setContentView(root);
 }
}
