package app.suilian.mobile;
import java.net.*;
import javax.net.ssl.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;

// A new authenticated tunnel per request; no global Authenticator or process binding.
class Probe {
 interface Dial { Socket connect(String host,int port)throws Exception; }
 Dial dial;
 String[] proxy;
 boolean http;
 volatile Socket current;
 volatile boolean stopped;
 static class Failure extends IOException {Failure(String s){super(s);}}
 void cancel(){stopped=true;try{if(current!=null)current.close();}catch(Exception ignored){}}
 void check()throws InterruptedIOException{if(stopped||Thread.currentThread().isInterrupted())throw new InterruptedIOException();}
 static String line(InputStream in)throws IOException{
  StringBuilder b=new StringBuilder();
  while(b.length()<8192){int c=in.read();if(c<0)throw new EOFException();if(c==10)return b.toString();if(c!=13)b.append((char)c);}
  throw new IOException();
 }
 static int status(InputStream in)throws IOException{
  String[] a=line(in).split(" ");
  if(a.length<2||!a[0].startsWith("HTTP/"))throw new IOException();
  return Integer.parseInt(a[1]);
 }
 static Map<String,String> headers(InputStream in)throws IOException{
  Map<String,String> map=new HashMap<>();
  for(int i=0;i<100;i++){String s=line(in);if(s.isEmpty())return map;
   int p=s.indexOf(':');if(p>0)map.put(s.substring(0,p).toLowerCase(Locale.ROOT),s.substring(p+1).trim());}
  throw new IOException();
 }
 static void send(OutputStream out,String s)throws IOException{out.write(s.getBytes("US-ASCII"));out.flush();}
 static void field(OutputStream out,String s)throws IOException{
  byte[] b=s.getBytes(StandardCharsets.UTF_8);if(b.length>255)throw new Failure("代理字段过长");out.write(b.length);out.write(b);
 }
 void negotiate(Socket s,String host)throws Exception{
  DataInputStream in=new DataInputStream(s.getInputStream());OutputStream out=s.getOutputStream();
  boolean auth=proxy.length==4;
  if(http){
   String token=auth?"Proxy-Authorization: Basic "+Base64.getEncoder().encodeToString((proxy[2]+":"+proxy[3]).getBytes("UTF-8"))+"\r\n":"";
   send(out,"CONNECT "+host+":443 HTTP/1.1\r\nHost: "+host+":443\r\n"+token+"\r\n");
   int code=status(in);if(code==407)throw new Failure("代理拒绝认证，请核对账号和密码");
   if(code!=200)throw new Failure("代理拒绝连接 · "+code);headers(in);return;
  }
  out.write(new byte[]{5,1,(byte)(auth?2:0)});out.flush();
  if(in.readUnsignedByte()!=5)throw new Failure("请核对 SOCKS5 协议");
  if(in.readUnsignedByte()!=(auth?2:0))throw new Failure("代理不接受当前认证方式");
  if(auth){out.write(1);field(out,proxy[2]);field(out,proxy[3]);out.flush();
   if(in.readUnsignedByte()!=1||in.readUnsignedByte()!=0)throw new Failure("代理认证失败，请核对账号和密码");}
  out.write(new byte[]{5,1,0,3});field(out,host);out.write(1);out.write(187);out.flush();
  if(in.readUnsignedByte()!=5||in.readUnsignedByte()!=0)throw new Failure("代理未能连接目标网站");
  in.readUnsignedByte();int type=in.readUnsignedByte();
  int n=type==1?4:type==4?16:type==3?in.readUnsignedByte():0;if(n==0)throw new IOException();
  in.readFully(new byte[n+2]);
 }
 int code;long elapsed,bytes;
 String request(String host,String path,int upload,int limit)throws Exception{
  check();long start=System.nanoTime();bytes=0;
  try(Socket raw=dial.connect(proxy==null?host:proxy[0],proxy==null?443:Integer.parseInt(proxy[1]))){
   current=raw;check();raw.setSoTimeout(7500);
   if(proxy!=null)negotiate(raw,host);
   try(SSLSocket s=(SSLSocket)((SSLSocketFactory)SSLSocketFactory.getDefault()).createSocket(raw,host,443,true)){
    SSLParameters p=s.getSSLParameters();p.setEndpointIdentificationAlgorithm("HTTPS");s.setSSLParameters(p);s.startHandshake();
    OutputStream out=s.getOutputStream();InputStream in=new BufferedInputStream(s.getInputStream());
    byte[] buf=new byte[16384];
    if(upload>0)new java.security.SecureRandom().nextBytes(buf);
    long bodyStart=System.nanoTime();
    send(out,(upload>0?"POST ":"GET ")+path+" HTTP/1.1\r\nHost: "+host+"\r\nUser-Agent: Suilian/1.1\r\nAccept-Encoding: identity\r\nCache-Control: no-cache\r\nConnection: close\r\n"+(upload>0?"Content-Type: application/octet-stream\r\nContent-Length: "+upload+"\r\n":"")+"\r\n");
    for(int i=0;i<upload;i+=buf.length){check();out.write(buf,0,Math.min(buf.length,upload-i));}
    out.flush();code=status(in);Map<String,String> h=headers(in);
    if(limit==0||code!=200){elapsed=System.nanoTime()-(upload>0?bodyStart:start);bytes=upload;return "";}
    boolean chunk="chunked".equalsIgnoreCase(h.get("transfer-encoding"));
    long left=chunk?0:Long.parseLong(h.getOrDefault("content-length",""+limit));
    ByteArrayOutputStream small=new ByteArrayOutputStream();
    while(bytes<limit){
     check();if(chunk&&left==0){left=Long.parseLong(line(in).split(";")[0].trim(),16);if(left==0)break;}
     if(left<=0)break;
     int n=in.read(buf,0,(int)Math.min(Math.min(left,limit-bytes),buf.length));if(n<0)break;
     if(limit<=256)small.write(buf,0,n);
     left-=n;bytes+=n;if(chunk&&left==0)line(in);
    }
    elapsed=System.nanoTime()-(limit>256?bodyStart:start);return small.toString("US-ASCII").trim();
   }
  }finally{current=null;}
 }
 String speed(int n,boolean up)throws Exception{
  request("speed.cloudflare.com",up?"/__up":"/__down?bytes="+n,up?n:0,up?0:n);
  if(code/100!=2||bytes!=n)throw new Failure("测速数据不完整 · HTTP "+code);
  return String.format(Locale.CHINA,"%.2f Mbps",8000.0*bytes/Math.max(1,elapsed));
 }
 static String reason(Exception e){
  if(e instanceof Failure)return e.getMessage();
  if(e instanceof UnknownHostException)return "无法解析服务器地址";
  if(e instanceof SocketTimeoutException||e instanceof TimeoutException)return "连接超时，请稍后重试";
  if(e instanceof SSLException)return "网站安全连接失败";
  if(e instanceof ConnectException)return "服务器未接受连接";
  return "连接中断或网络不可用";
 }
}
