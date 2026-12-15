package app.suilian.mobile;
import android.util.*;
import java.security.*;
import javax.crypto.*;
import java.nio.charset.StandardCharsets;
class Pair{
 static KeyPair kp;
 static void open()throws Exception{
  KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(3072);kp=g.generateKeyPair();
  Log.i("SLPublic",Base64.encodeToString(kp.getPublic().getEncoded(),Base64.NO_WRAP));
 }
 static String read(String code)throws Exception{
  Cipher c=Cipher.getInstance("RSA/ECB/OAEPWithSHA-1AndMGF1Padding");
  c.init(Cipher.DECRYPT_MODE,kp.getPrivate());
  String s=new String(c.doFinal(Base64.decode(code,Base64.DEFAULT)),StandardCharsets.UTF_8);
  kp=null;return s;
 }
}
