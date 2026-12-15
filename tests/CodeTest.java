package app.suilian.mobile;
import com.google.zxing.*;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;
class CodeTest{
 public static void main(String[] args)throws Exception{
  for(String s:new String[]{"https://sub.invalid/demo","relay.invalid:8080:test:sample","ss://example#Demo"}){
   BitMatrix code=new QRCodeWriter().encode(s,BarcodeFormat.QR_CODE,512,512);
   int[] rgb=new int[512*512];
   for(int i=0;i<rgb.length;i++)rgb[i]=code.get(i%512,i/512)?0xff000000:0xffffffff;
   for(int j=0;j<2;j++){
    if(!s.equals(CodeReader.decode(512,512,rgb)))throw new AssertionError();
    for(int i=0;i<rgb.length;i++)rgb[i]^=0xffffff;
   }
  }
  System.out.println("QR round-trip checks passed: 6");
 }
}
