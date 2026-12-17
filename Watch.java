package app.suilian.mobile;
import android.app.*;
import android.content.*;
import android.net.*;
import android.net.wifi.*;
import android.os.*;
import android.provider.Settings;
import java.util.*;
public class Watch extends Service{
 static SharedPreferences p(Context c){return c.getSharedPreferences("s",0);}
 static boolean yes(Context c,String k){return p(c).getBoolean(k,false);}
 static String get(Context c,String k){return p(c).getString(k,"");}
 static Set<String> set(Context c,String k){return new HashSet<>(p(c).getStringSet(k,Collections.emptySet()));}
 static synchronized void log(Context c,String s){
  String history=android.text.format.DateFormat.format("MM-dd HH:mm:ss",System.currentTimeMillis())+"   "+s+"\n"+get(c,"log");
  p(c).edit().putString("log",history.substring(0,Math.min(1500,history.length()))).apply();
  android.util.Log.i("Suilian",s);
 }
 static boolean adbCan(Context c){return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")==0;}
 static boolean adbOn(Context c){return Settings.Global.getInt(c.getContentResolver(),"adb_wifi_enabled",0)==1;}
 static final String HOME="家庭网络",AWAY="外出网络",WAIT="等待网络识别";
 static class Net{
  String ss="",ap="",state=WAIT;
  Net(Context c){
   WifiManager w=c.getApplicationContext().getSystemService(WifiManager.class);
   WifiInfo i=w.getConnectionInfo();
   if(w.isWifiEnabled()&&i!=null&&i.getSupplicantState()==SupplicantState.COMPLETED){
    String n=i.getSSID();
    if(n==null||n.equals(WifiManager.UNKNOWN_SSID)||n.isEmpty())return;
    ss=n.startsWith("\"")&&n.endsWith("\"")?n.substring(1,n.length()-1):n;
    if(i.getBSSID()!=null&&!i.getBSSID().equals("02:00:00:00:00:00")&&i.getCurrentSecurityType()!=WifiInfo.SECURITY_TYPE_OPEN&&i.getCurrentSecurityType()!=WifiInfo.SECURITY_TYPE_UNKNOWN)ap=ss+"\n"+i.getBSSID();
    state=set(c,"homes").contains(ss)?HOME:AWAY;return;
   }
   ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
   boolean cell=false;
   for(Network net:cm.getAllNetworks()){
    NetworkCapabilities cap=cm.getNetworkCapabilities(net);
    if(cap==null||!cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN))continue;
    if(cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))return;
    if(cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))cell=true;
   }
   if(cell)state=AWAY;
  }
 }
 static boolean live;
 static Notification notification(Context c,String id,String line){
  c.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(id,id,NotificationManager.IMPORTANCE_LOW));
  return new Notification.Builder(c,id).setSmallIcon(R.drawable.icon).setContentTitle("随连  ·  "+id).setContentText(line).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(PendingIntent.getActivity(c,1,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE)).build();
 }
 static void vpn(Context c,boolean start){
  if(!start){Tunnel.halt(c);return;}
  if(VpnService.prepare(c)!=null){log(c,"需要先授权 VPN");return;}
  if(Config.keys(c).isEmpty()){log(c,"请添加线路");return;}
  try{c.startForegroundService(new Intent(c,Tunnel.class));}catch(Exception e){log(c,"系统未允许后台启动 VPN");}
 }
 Handler h=new Handler(Looper.getMainLooper());
 String seen="";
 Runnable later=()->check();
  Runnable apply=()->{
   Net n=new Net(this);
   if(!seen.equals(key(n))){check();return;}
   boolean home=n.state.equals(HOME);
   syncDebug(n);
   if(!WAIT.equals(n.state)&&yes(this,"auto")&&!set(this,"homes").isEmpty())vpn(this,!home);
  };
  void syncDebug(Net n){
   if(!yes(this,"debug")||!adbCan(this))return;
   boolean allow;
   if(HOME.equals(n.state)){if(n.ap.isEmpty()||!set(this,"trusted").contains(n.ap))return;allow=true;}
   else if(AWAY.equals(n.state))allow=false;
   else return;
   try{if(allow!=adbOn(this)){Settings.Global.putInt(getContentResolver(),"adb_wifi_enabled",allow?1:0);log(this,"无线调试"+(adbOn(this)?"已开启":"已关闭"));}}catch(Exception e){log(this,"系统拒绝切换调试");}
  }
  final Runnable tick=new Runnable(){public void run(){if(live)syncDebug(new Net(Watch.this));h.postDelayed(this,60000);}};
 String key(Net n){return n.state+"|"+n.ss+"|"+n.ap;}
 void check(){
  Net n=new Net(this);String k=key(n);
  if(k.equals(seen))return;
  seen=k;h.removeCallbacks(apply);log(this,n.state);
  startForeground(11,notification(this,"自动化",n.state+" · 网络变化时检查"));
  h.postDelayed(apply,HOME.equals(n.state)?1300:WAIT.equals(n.state)?5000:1500);
 }
 void edge(){check();h.removeCallbacks(later);for(int d:new int[]{1000,3000,8000,18000})h.postDelayed(later,d);}
 ConnectivityManager cm;
 ConnectivityManager.NetworkCallback cb=new ConnectivityManager.NetworkCallback(){
  public void onAvailable(Network n){edge();}
  public void onLost(Network n){edge();}
  public void onCapabilitiesChanged(Network n,NetworkCapabilities c){check();}
 };
 BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){edge();}};
  public void onCreate(){
   super.onCreate();startForeground(11,notification(this,"自动化","正在识别网络"));live=true;
   cm=getSystemService(ConnectivityManager.class);
   cm.registerNetworkCallback(new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),cb,h);
   IntentFilter f=new IntentFilter(WifiManager.NETWORK_STATE_CHANGED_ACTION);
   for(String a:new String[]{WifiManager.WIFI_STATE_CHANGED_ACTION,Intent.ACTION_USER_PRESENT,Intent.ACTION_SCREEN_ON,android.location.LocationManager.MODE_CHANGED_ACTION})f.addAction(a);
   registerReceiver(receiver,f,Context.RECEIVER_NOT_EXPORTED);
   h.postDelayed(tick,60000);
  }
 public int onStartCommand(Intent i,int flags,int id){if(!yes(this,"on")){stopSelf();return START_NOT_STICKY;}seen="";edge();return START_STICKY;}
 public void onDestroy(){live=false;cm.unregisterNetworkCallback(cb);unregisterReceiver(receiver);h.removeCallbacksAndMessages(null);super.onDestroy();}
 public IBinder onBind(Intent i){return null;}
}
