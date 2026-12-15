package app.suilian.mobile;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.util.*;
class CodeReader{
 static String decode(int w,int h,int[] pixels)throws Exception{
  LuminanceSource src=new RGBLuminanceSource(w,h,pixels);
  QRCodeReader reader=new QRCodeReader();
  Map<DecodeHintType,Object> hints=new EnumMap<>(DecodeHintType.class);hints.put(DecodeHintType.TRY_HARDER,true);
  try{return reader.decode(new BinaryBitmap(new HybridBinarizer(src)),hints).getText();}
  catch(ReaderException e){return reader.decode(new BinaryBitmap(new HybridBinarizer(src.invert())),hints).getText();}
 }
}
