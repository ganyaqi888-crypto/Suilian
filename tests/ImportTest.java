package app.suilian.mobile;
import java.util.*;
class ImportTest {
 public static void main(String[] args)throws Exception{
  String first="relay.invalid:8001:test:p@ss:word";
  List<Sources.Entry> all=Sources.parse(first+"\nhttps://sub.invalid/test\nsocks5://test:p%40ss%3Aword@relay.invalid:8001\nhttp://sample.invalid:9010\nclash://install-config?url=https%3A%2F%2Fsub.invalid%2Ftest\nvless://example@relay.invalid:443#Demo\ntrojan://demo@relay.invalid:443\nss://abc\nvmess://xyz");
  if(all.size()!=9||!all.get(0).identity().equals(all.get(2).identity())||!all.get(3).http||!all.get(1).value.equals(all.get(4).value))throw new AssertionError();
  if(!Sources.parse("proxies:\n - name: test").get(0).kind.equals("subfile"))throw new AssertionError();
  for(String invalid:new String[]{"","http://test.invalid/path","socks5://x:y@a.invalid:98765","javascript:test","https://","https://x.invalid\nnot a node"}){
   try{Sources.parse(invalid);throw new AssertionError(invalid);}catch(Exception expected){}
  }
  byte[] clear=first.getBytes("UTF-8"), cipher=Vault.crypt(clear,"testing-only",true);
  if(!Arrays.equals(clear,Vault.crypt(cipher,"testing-only",false)))throw new AssertionError();
  try{Vault.crypt(cipher,"wrong",false);throw new AssertionError();}catch(java.security.GeneralSecurityException expected){}
  cipher[35]^=1;
  try{Vault.crypt(cipher,"testing-only",false);throw new AssertionError();}catch(java.security.GeneralSecurityException expected){}
  System.out.println("Import formats, duplicate keys, malformed input, backup round-trip, wrong passphrase and tamper checks passed");
 }
}
