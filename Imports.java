package app.suilian.mobile;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.graphics.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import static app.suilian.mobile.Watch.*;
class Imports {
 final Main a;
 Imports(Main a){this.a=a;}
 boolean ready(){
  if(Tunnel.active!=null||Tunnel.live||!Tunnel.line.isEmpty()){a.toast("先断开随连 VPN 再导入");return false;}
  if(Refresh.busy.get()){a.toast("正在处理其他线路，请稍候");return false;}return true;
 }
 void menu(){
  if(!ready())return;
  new AlertDialog.Builder(a).setTitle("智能导入").setItems(new String[]{"读取剪贴板 · 仅本次","扫描二维码","从相册识别二维码","粘贴多行 · 每行一条","导入 YAML 或文本","换机 · 加密备份与恢复"},(d,i)->{
   if(i==0)clipboard();
   if(i==1){
    if(a.checkSelfPermission("android.permission.CAMERA")!=0)a.requestPermissions(new String[]{"android.permission.CAMERA"},81);
    else camera();
   }
   if(i==2||i==4)a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(i==2?"image/*":"*/*"),i==2?82:83);
   if(i==3){
    EditText t=new EditText(a);t.setHint("订阅链接、完整代理或节点链接");t.setMinLines(3);t.setMaxLines(7);t.setImportantForAutofill(2);
    t.setInputType(0x20081);
    new AlertDialog.Builder(a).setTitle("批量导入").setView(t).setPositiveButton("识别",(b,z)->preview(t.getText().toString())).setNegativeButton("取消",null).show();
   }
   if(i==5)Backup.menu(a);
  }).setNegativeButton("取消",null).show();
 }
 void camera(){a.startActivityForResult(new Intent(a,Scan.class),81);}
 void clipboard(){
  a.h.postDelayed(()->{
   if(a.isDestroyed()||!a.hasWindowFocus())return;
   ClipData data=a.getSystemService(ClipboardManager.class).getPrimaryClip();
   CharSequence t=data!=null&&data.getItemCount()>0?data.getItemAt(0).getText():null;
   if(t==null)a.toast("剪贴板没有文字，请重新复制");else preview(t.toString());
  },300);
 }
 static byte[] read(InputStream in,int max)throws Exception{
  try(InputStream f=in){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
   while((n=f.read(buf))!=-1){if(n+b.size()>max)throw new IOException();b.write(buf,0,n);}return b.toByteArray();}
 }
 void result(int req,Intent i){
  if(i==null)return;
  if(req==81){preview(i.getStringExtra("qr"));return;}
  Uri u=i.getData();if(u==null||!"content".equals(u.getScheme()))return;
  if(req==85||req==86){Backup.run(a,u,req==85);return;}
  new Thread(()->{
   try{
    String raw;
    if(req==82){
     Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(a.getContentResolver(),u),(decoder,info,src)->{
      decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
      int w=info.getSize().getWidth(),h=info.getSize().getHeight();decoder.setTargetSampleSize(Math.max(1,(Math.max(w,h)+2047)/2048));
     });
     try{raw=Scan.read(b);}finally{b.recycle();}
    }else raw=new String(read(a.getContentResolver().openInputStream(u),Sources.MAX),StandardCharsets.UTF_8);
    a.runOnUiThread(()->preview(raw));
   }catch(Exception e){a.runOnUiThread(()->a.toast(req==82?"没找到二维码，请裁剪后再试":"文件读取失败或超过 4 MiB"));}
  }).start();
 }
 void preview(String raw){
  if(a.isDestroyed()||!ready())return;
  try{
   List<Sources.Entry> entries=Sources.parse(raw);
   ScrollView sc=new ScrollView(a);LinearLayout l=a.box(null,false,a.white,16);sc.addView(l);
   a.txt(l,"仅导入信任的来源。订阅会联网获取节点；本地文件仅提取节点。不会自动改动固定线路。",14,a.mute,false);
   for(Sources.Entry e:entries){
    a.txt(l,e.title,16,a.navy,true);
    if(e.kind.equals("main")){
     CheckBox cb=new CheckBox(a);cb.setText("使用 HTTP（不勾选为 SOCKS5）");cb.setChecked(e.http);cb.setOnCheckedChangeListener((b,v)->e.http=v);l.addView(cb);
    }
   }
   CheckBox identify=new CheckBox(a);
   if(entries.stream().anyMatch(e->e.kind.equals("main"))){
    identify.setText("导入后用 IPinfo 查询并命名新静态线路（服务可见出口 IP，仅单条）");
    if(entries.size()==1)l.addView(identify);
   }
   new AlertDialog.Builder(a).setTitle("确认导入 · "+entries.size()+" 条").setView(sc).setNegativeButton("取消",null).setPositiveButton("校验并保存",(d,i)->save(entries,identify.isChecked())).show();
  }catch(Exception failure){a.toast("未识别，请检查每行格式。订阅需要 HTTPS，批量最多 64 条");}
 }
 void save(List<Sources.Entry> entries,boolean identify){
  if(!ready()||!Refresh.busy.compareAndSet(false,true))return;
  a.toast("正在校验，重复线路会自动跳过");
  new Thread(()->{
   int saved=0,duplicates=0,failed=0;
   try{
    for(Sources.Entry e:entries){
     File dir=null;
     try{
      String key=e.kind+UUID.randomUUID().toString().replace("-","");
      if(exists(e)){duplicates++;continue;}
      String quota="";JSONArray names=null;File temp=null;
      if(!e.kind.equals("main")){
       dir=Files.createTempDirectory(a.getCacheDir().toPath(),"import").toFile();temp=new File(dir,"new.yaml");
       if(e.data!=null)Files.write(temp.toPath(),e.data.getBytes(StandardCharsets.UTF_8));
       else quota=Refresh.stats(Refresh.download(e.value,temp));
       names=Refresh.validate(a,dir);
      }
      final File file=temp;final String info=quota;final JSONArray nodes=names;
      java.util.concurrent.FutureTask<Boolean> job=new java.util.concurrent.FutureTask<>(()->{
       if(Tunnel.active!=null||exists(e))return false;
       ArrayList<String> order=Config.keys(a);order.add(key);
       SharedPreferences.Editor edit=p(a).edit().putString(key,e.value).putBoolean(Config.protocol(key),e.http).putString("order",String.join(",",order));
       if(file!=null){
        File dest=new File(a.getFilesDir(),Config.cache(key));dest.getParentFile().mkdirs();
        Files.move(file.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);
        edit.putString("nodes_"+key,nodes.toString()).putString("quota_"+key,info).putLong("updated_"+key,System.currentTimeMillis());
       }
       edit.apply();if(identify&&e.kind.equals("main")&&!a.isDestroyed())new Checkup(a,key,"",false,false,-1).start();return true;
      });
      a.runOnUiThread(job);if(job.get())saved++;else failed++;
     }catch(Exception error){failed++;}finally{if(dir!=null)Refresh.clean(dir);}
    }
   }finally{Refresh.busy.set(false);}
   String msg="已导入 "+saved+" 条，跳过重复 "+duplicates+" 条，失败 "+failed+" 条";
   log(a,msg);a.runOnUiThread(()->{if(!a.isDestroyed()){a.draw();a.toast(msg);}});
  }).start();
 }
 boolean exists(Sources.Entry e){
  for(String k:Config.keys(a)){
   String value=get(a,k);
   if(k.startsWith("sub")){if(value.equals(e.value))return true;}
   else if(e.kind.equals("main")&&yes(a,Config.protocol(k))==e.http&&Arrays.equals(Config.parse(value),Config.parse(e.value)))return true;
  }return false;
 }
}
