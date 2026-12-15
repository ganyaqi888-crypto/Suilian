package app.suilian.mobile;
import java.nio.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
class Vault{
 static byte[] crypt(byte[] input,String password,boolean encrypt)throws Exception{
  byte[] header=new byte[32];
  if(encrypt){new SecureRandom().nextBytes(header);ByteBuffer.wrap(header).putInt(0x534c4201);}
  else{if(input.length<48||ByteBuffer.wrap(input).getInt()!=0x534c4201)throw new GeneralSecurityException();System.arraycopy(input,0,header,0,32);}
  PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),java.util.Arrays.copyOfRange(header,4,20),600000,256);
  SecretKeySpec key=new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES");spec.clearPassword();
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(encrypt?Cipher.ENCRYPT_MODE:Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,header,20,12));c.updateAAD(header);
  if(!encrypt)return c.doFinal(input,32,input.length-32);
  return ByteBuffer.allocate(32+c.getOutputSize(input.length)).put(header).put(c.doFinal(input)).array();
 }
}
