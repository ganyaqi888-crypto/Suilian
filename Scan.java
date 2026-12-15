package app.suilian.mobile;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.camera2.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
public class Scan extends Activity implements TextureView.SurfaceTextureListener {
 TextureView view;CameraDevice camera;CameraCaptureSession session;
 final ExecutorService decode=Executors.newSingleThreadExecutor();
 boolean busy,opening,visible;long last;
 static String read(Bitmap b)throws Exception{
  int w=b.getWidth(),h=b.getHeight();int[] rgb=new int[w*h];b.getPixels(rgb,0,w,0,0,w,h);
  return CodeReader.decode(w,h,rgb);
 }
 public void onCreate(Bundle state){
  super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(1);layout.setBackgroundColor(0xff10354a);layout.setFitsSystemWindows(true);
  TextView tip=new TextView(this);tip.setText("  扫描线路二维码\n  将完整二维码放入画面，图片只在本机识别");tip.setTextSize(17);tip.setTextColor(Color.WHITE);tip.setPadding(20,45,20,45);layout.addView(tip);
  view=new TextureView(this);view.setSurfaceTextureListener(this);layout.addView(view,new LinearLayout.LayoutParams(-1,0,1));
  Button cancel=new Button(this);cancel.setText("取消扫描");cancel.setOnClickListener(v->finish());layout.addView(cancel);setContentView(layout);
 }
 public void onResume(){super.onResume();visible=true;if(view.isAvailable())open();}
 public void onPause(){visible=false;close();super.onPause();}
 public void onDestroy(){decode.shutdownNow();super.onDestroy();}
 void close(){if(session!=null)session.close();session=null;if(camera!=null)camera.close();camera=null;}
 void fail(){if(visible){Toast.makeText(this,"相机不可用，可以改用相册识别",Toast.LENGTH_LONG).show();finish();}}
 void open(){
  if(opening||camera!=null||!visible)return;
  try{
   CameraManager cm=getSystemService(CameraManager.class);String id=cm.getCameraIdList()[0];
   for(String i:cm.getCameraIdList())if(Integer.valueOf(CameraCharacteristics.LENS_FACING_BACK).equals(cm.getCameraCharacteristics(i).get(CameraCharacteristics.LENS_FACING))){id=i;break;}
   android.util.Size[] sizes=cm.getCameraCharacteristics(id).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputSizes(SurfaceTexture.class);
   float ratio=(float)view.getHeight()/view.getWidth();
   android.util.Size size=Collections.min(Arrays.asList(sizes),Comparator.comparingDouble(v->Math.abs(v.getWidth()-1440)+1500*Math.abs((double)v.getWidth()/v.getHeight()-ratio)));
   view.getSurfaceTexture().setDefaultBufferSize(size.getWidth(),size.getHeight());
   opening=true;
   cm.openCamera(id,new CameraDevice.StateCallback(){
    public void onDisconnected(CameraDevice d){d.close();fail();}
    public void onError(CameraDevice d,int code){d.close();fail();}
    public void onOpened(CameraDevice d){
     opening=false;if(!visible||!view.isAvailable()){d.close();return;}camera=d;
     try{
      Surface output=new Surface(view.getSurfaceTexture());
      CaptureRequest.Builder req=d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);req.addTarget(output);
      d.createCaptureSession(Collections.singletonList(output),new CameraCaptureSession.StateCallback(){
       public void onConfigureFailed(CameraCaptureSession s){fail();}
       public void onConfigured(CameraCaptureSession s){
        if(!visible||camera!=d){s.close();return;}
        try{session=s;s.setRepeatingRequest(req.build(),null,null);}catch(Exception e){fail();}
       }
      },null);
     }catch(Exception e){fail();}
    }
   },null);
  }catch(Exception e){fail();}
 }
 public void onSurfaceTextureAvailable(SurfaceTexture x,int w,int h){open();}
 public void onSurfaceTextureSizeChanged(SurfaceTexture x,int w,int h){}
 public boolean onSurfaceTextureDestroyed(SurfaceTexture x){close();return true;}
 public void onSurfaceTextureUpdated(SurfaceTexture x){
  if(!visible||busy||SystemClock.elapsedRealtime()-last<450)return;
  last=SystemClock.elapsedRealtime();Bitmap b=view.getBitmap(720,1280);if(b==null)return;busy=true;
  decode.execute(()->{
   try{
    String payload=read(b);
    runOnUiThread(()->{if(visible&&!isFinishing()){setResult(RESULT_OK,new Intent().putExtra("qr",payload));finish();}});
   }catch(Exception miss){}finally{b.recycle();runOnUiThread(()->busy=false);}
  });
 }
}
