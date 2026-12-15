package app.suilian.mobile;
import android.content.*;
public class Boot extends BroadcastReceiver{
 public void onReceive(Context c,Intent i){if(Watch.p(c).getBoolean("on",false))c.startForegroundService(new Intent(c,Watch.class));}
}
