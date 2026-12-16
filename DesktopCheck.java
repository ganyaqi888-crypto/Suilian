package app.suilian.mobile;
import android.content.*;
import java.text.SimpleDateFormat;
import java.util.Locale;

public final class DesktopCheck extends BroadcastReceiver {
 public void onReceive(Context c, Intent i) {
  if (!"app.suilian.mobile.CHECK".equals(i.getAction()) || !Watch.adbOn(c)) return;
  Watch.p(c).edit().putLong("pcCheckTime",System.currentTimeMillis()).apply();
  setResultCode(130);
 }
 static String summary(Context c) {
  long last=Watch.p(c).getLong("pcCheckTime",0);
  String when=last==0?"尚未收到电脑助手验证":"电脑助手上次验证成功  "+
    new SimpleDateFormat("MM-dd HH:mm:ss",Locale.CHINA).format(new java.util.Date(last));
  return "手机开关"+(Watch.adbOn(c)?"已开启":"已关闭")+"  ·  "+(Watch.adbCan(c)?"已授权":"缺少系统权限")+
    "\n"+when+"\n验证时间仅代表当时连通。实时状态请查看电脑托盘。\n信任的接入点 "+Watch.set(c,"trusted").size()+" 个。仅在家庭 WiFi 和接入点同时匹配时打开，离开时关闭。";
 }
}
