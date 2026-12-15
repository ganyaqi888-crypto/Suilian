package app.suilian.mobile;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import static app.suilian.mobile.Watch.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import org.json.*;
class Backup {
 static void menu(Main a){
  new AlertDialog.Builder(a).setTitle("换机 · 加密文件").setItems(new String[]{"导出线路与家庭 WiFi","在新手机恢复"},(d,i)->{
   Intent pick=new Intent(i==0?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(i==0?"application/octet-stream":"*/*");
   if(i==0)pick.putExtra(Intent.EXTRA_TITLE,"Suilian.slb");a.startActivityForResult(pick,85+i);
  }).setNegativeButton("取消",null).show();
 }
 static void run(Main a,Uri uri,boolean export){
  if(!export&&!Config.keys(a).isEmpty()){a.toast("仅能恢复到无线路的新安装，原有配置已保留");return;}
  LinearLayout l=a.box(null,false,a.white,16);
  a.txt(l,"使用至少 12 位独立口令，丢失无法找回。包含线路密码、订阅和家庭 WiFi 名称。恢复后需重新更新在线订阅、授权 VPN、检查同名 WiFi 并开启监听。不迁移无线调试信任。",14,a.navy,false);
  EditText t=new EditText(a);t.setInputType(129);t.setHint("备份口令");l.addView(t);
  EditText second=new EditText(a);second.setInputType(129);second.setHint("再次输入");if(export)l.addView(second);
  new AlertDialog.Builder(a).setTitle(export?"加密导出":"恢复配置").setView(l).setNegativeButton("取消",null).setPositiveButton(export?"导出":"恢复",(d,i)->{
   String pass=t.getText().toString();
   if(pass.length()<12||export&&!pass.equals(second.getText().toString())){a.toast("口令太短或两次不一致，请重新选择文件");return;}
   if(!a.imports.ready()||!Refresh.busy.compareAndSet(false,true))return;
   new Thread(()->{
    try{
     if(export){
      JSONObject obj=new JSONObject();JSONArray routes=new JSONArray();
      for(String k:Config.keys(a)){
       JSONObject r=new JSONObject().put("id",k).put("value",get(a,k)).put("http",yes(a,Config.protocol(k))).put("manual",yes(a,"manual_"+k));
       if(k.startsWith("subfile"))r.put("data",new String(Files.readAllBytes(new File(a.getFilesDir(),Config.cache(k)).toPath()),"UTF-8"));
       routes.put(r);if(routes.toString().length()>8000000)throw new IOException();
      }
      obj.put("routes",routes).put("homes",new JSONArray(set(a,"homes"))).put("fast",yes(a,"fast"));
      for(String k:new String[]{"pin","pinnedNode","area","routing","domains_Auto","domains_DIRECT"})obj.put(k,get(a,k));
      byte[] data=obj.toString().getBytes("UTF-8");if(data.length>8000000)throw new IOException();
      byte[] sealed=Vault.crypt(data,pass,true);
      try(OutputStream out=a.getContentResolver().openOutputStream(uri,"wt")){out.write(sealed);}
     }else{
      byte[] data=Vault.crypt(Imports.read(a.getContentResolver().openInputStream(uri),8100000),pass,false);
      JSONObject obj=new JSONObject(new String(data,"UTF-8"));
      JSONArray routes=obj.getJSONArray("routes");ArrayList<String> order=new ArrayList<>();
      SharedPreferences.Editor edit=p(a).edit();
      for(int j=0;j<routes.length();j++){
       JSONObject r=routes.getJSONObject(j);String k=r.getString("id"),v=r.getString("value");
       if(!k.matches("(main|sub|subfile)[a-f0-9]{0,32}")||order.contains(k))throw new IOException();
       if(k.startsWith("subfile")){
        String raw=r.getString("data");if(!Sources.file(raw,"").value.equals(v))throw new IOException();
        File dir=Files.createTempDirectory(a.getCacheDir().toPath(),"backup").toFile();
        try{
         File file=new File(dir,"new.yaml");Files.write(file.toPath(),raw.getBytes("UTF-8"));
         edit.putString("nodes_"+k,Refresh.validate(a,dir).toString());
         File dest=new File(a.getFilesDir(),Config.cache(k));dest.getParentFile().mkdirs();
         Files.move(file.toPath(),dest.toPath(),StandardCopyOption.REPLACE_EXISTING);
        }finally{Refresh.clean(dir);}
       }else if(k.startsWith("sub")?!v.startsWith("https://"):!Config.valid(v))throw new IOException();
       edit.putString(k,v).putBoolean(Config.protocol(k),r.optBoolean("http")).putBoolean("manual_"+k,r.optBoolean("manual"));order.add(k);
      }
      Set<String> homes=set(a,"homes");JSONArray wifi=obj.getJSONArray("homes");
      for(int j=0;j<wifi.length();j++)homes.add(wifi.getString(j));
      for(String k:new String[]{"pin","pinnedNode","area","routing","domains_Auto","domains_DIRECT"})edit.putString(k,obj.optString(k));
      if(!obj.optString("pin").isEmpty()&&!order.contains(obj.optString("pin")))throw new IOException();
      if(Tunnel.active!=null||!Config.keys(a).isEmpty()||Watch.live)throw new IOException();
      if(!edit.putStringSet("homes",homes).putString("order",String.join(",",order)).putBoolean("fast",obj.optBoolean("fast")).putBoolean("on",false).putBoolean("auto",false).putBoolean("debug",false).commit())throw new IOException();
     }
     a.runOnUiThread(()->{if(!a.isDestroyed()){a.draw();a.toast(export?"加密备份已保存":"已恢复，请先更新订阅并检查家庭 WiFi");}});
    }catch(Exception err){a.runOnUiThread(()->a.toast(export?"无法写入，请检查空间或文件大小":"请检查口令、备份文件或先暂停监听"));}
    finally{Refresh.busy.set(false);}
   }).start();
  }).show();
 }
}
