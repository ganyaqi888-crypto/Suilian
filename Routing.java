package app.suilian.mobile;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.widget.*;
import java.util.*;
import static app.suilian.mobile.Watch.*;
class Routing{
 static void panel(Main a){
  boolean smart="smart".equals(get(a,"routing"));
  LinearLayout l=a.card(smart?"智能分流":"全局代理",smart?"国内规则命中后直连，未命中使用所选线路。":"保留原有局域网规则，其余走所选线路。");
  a.btn(l,"分流设置 · "+set(a,"bypassApps").size()+" 个应用直连",false,()->{
   if(!a.imports.ready())return;
   new AlertDialog.Builder(a).setTitle("下次连接生效 · 不改变固定线路").setItems(new String[]{smart?"改为全局代理":"启用智能分流","应用直连名单","指定域名走代理 · 智能模式","指定域名直连 · 智能模式","暂停代理 · 全部直连"},(d,i)->{
    if(i==0)a.confirm(smart?"改用全局代理？":"启用智能分流？",smart?"保留应用直连名单。":"命中国内规则时网站可见本地出口。运行中每天通过代理更新 MetaCubeX 规则。规则未加载时未匹配流量走代理。",()->{p(a).edit().putString("routing",smart?"global":"smart").apply();a.draw();});
    if(i==1)apps(a);
    if(i==2||i==3)domains(a,i==2?"Auto":"DIRECT");
    if(i==4)a.confirm("关闭离家自动连接？","随连将保持断开。需要恢复时到自动化页打开离家自动连接。",()->{a.save("auto",false);vpn(a,false);a.toast("随连已暂停代理");});
   }).setNegativeButton("返回",null).show();
  });
 }
 static void apps(Main a){
  PackageManager pm=a.getPackageManager();Map<String,String> names=new TreeMap<>();Set<String> chosen=set(a,"bypassApps");
  for(ResolveInfo ri:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
   String k=ri.activityInfo.packageName;if(!k.equals(a.getPackageName()))names.put(k,ri.loadLabel(pm).toString());
  }
  for(String k:chosen)if(!names.containsKey(k))names.put(k,k);
  String[] ids=names.keySet().toArray(new String[0]),labels=new String[ids.length];boolean[] checked=new boolean[ids.length];
  for(int i=0;i<ids.length;i++){labels[i]=names.get(ids[i])+"\n"+ids[i];checked[i]=chosen.contains(ids[i]);}
  new AlertDialog.Builder(a).setTitle("勾选的应用绕过随连，所有模式生效").setMultiChoiceItems(labels,checked,(d,i,v)->{if(v)chosen.add(ids[i]);else chosen.remove(ids[i]);}).setNegativeButton("取消",null).setPositiveButton("保存",(d,i)->{p(a).edit().putStringSet("bypassApps",chosen).apply();a.draw();}).show();
 }
 static void domains(Main a,String target){
  EditText t=new EditText(a);String k="domains_"+target;t.setHint("每行一个域名，例如 example.com");t.setMinLines(4);t.setMaxLines(9);t.setText(get(a,k));
  new AlertDialog.Builder(a).setTitle("包含子域名，代理名单优先").setView(t).setNegativeButton("取消",null).setPositiveButton("保存",(d,i)->{
   LinkedHashSet<String> list=new LinkedHashSet<>();
   for(String s:t.getText().toString().trim().toLowerCase(Locale.ROOT).split("\\s+")){
    if(s.isEmpty())continue;
    if(!s.matches("([a-z0-9-]+\\.)+[a-z0-9-]+")||s.length()>253||list.size()>=500){a.toast("请只填域名，最多 500 条");return;}
    list.add(s);
   }
   p(a).edit().putString(k,String.join("\n",list)).apply();a.toast("已保存，下次智能分流生效");
  }).show();
 }
}
