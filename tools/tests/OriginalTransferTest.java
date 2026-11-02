package com.farika.soundflow;
import com.sun.net.httpserver.*;import java.net.*;import java.io.*;import java.nio.file.*;import java.util.*;import java.util.concurrent.atomic.*;
/** Real HTTP against loopback fixtures only; caller permission remains enforced by ScApi. */
public class OriginalTransferTest {
 static int checks;static byte[] data=new byte[512*1024];static File dir;static String key;static String behavior="normal";static boolean cut;static int calls;static List<Long> offsets=new ArrayList<>();static List<String> validators=new ArrayList<>();static String etag="\"v1\"";
 static void ok(boolean b,String label){if(!b)throw new AssertionError(label);checks++;}
 static void reset()throws Exception{if(dir!=null)for(File f:Objects.requireNonNull(dir.listFiles()))f.delete();behavior="normal";etag="\"v1\"";cut=false;calls=0;offsets.clear();validators.clear();}
 static HttpServer server;
 static File fetch(String identity,OriginalTransfer.Progress progress)throws Exception{return OriginalTransfer.fetch(dir,key,identity,(offset,v)->{offsets.add(offset);validators.add(v);HttpURLConnection c=(HttpURLConnection)new URL("http://127.0.0.1:"+server.getAddress().getPort()+"/original").openConnection();c.setConnectTimeout(2000);c.setReadTimeout(3000);if(offset>0){c.setRequestProperty("Range","bytes="+offset+"-");c.setRequestProperty("If-Range",v);}return c;},progress);}
 static void partial()throws Exception{cut=true;boolean failed=false;try{fetch("same",null);}catch(IOException e){failed=true;}cut=false;ok(failed,"truncated body must fail");}
 static void fixture(HttpExchange x)throws IOException{calls++;String range=x.getRequestHeaders().getFirst("Range");long offset=range==null?0:Long.parseLong(range.substring(6,range.length()-1));boolean resumed=offset>0;
  if(behavior.equals("416")&&resumed){x.sendResponseHeaders(416,-1);x.close();return;}
  if(behavior.equals("reject")){x.sendResponseHeaders(403,-1);x.close();return;}
  if(!behavior.equals("weak"))x.getResponseHeaders().set("ETag",etag);else x.getResponseHeaders().set("ETag","W/\"v1\"");
  if(behavior.equals("date")){x.getResponseHeaders().remove("ETag");x.getResponseHeaders().set("Last-Modified","Wed, 21 Oct 2015 07:28:00 GMT");}
  if(behavior.equals("encoded"))x.getResponseHeaders().set("Content-Encoding","gzip");
  boolean ignore=behavior.equals("ignore")||!etag.equals(x.getRequestHeaders().getFirst("If-Range"))&&!behavior.equals("date");
  long start=resumed&&!ignore?offset:0;int status=start>0?206:200;
  if(status==206)x.getResponseHeaders().set("Content-Range","bytes "+(behavior.equals("bad-range")?start-1:start)+"-"+(data.length-1)+"/"+data.length);
  int length=behavior.equals("empty")?0:data.length-(int)start;x.sendResponseHeaders(status,length==0?-1:length);
  try(OutputStream out=x.getResponseBody()){if(length>0)out.write(data,(int)start,cut?65536:length);}catch(IOException ignored){}finally{x.close();}
 }
 public static void main(String[] args)throws Exception{new Random(42).nextBytes(data);dir=Files.createTempDirectory("volna-original-test").toFile();key=OriginalTransfer.key("owner","track");server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/original",OriginalTransferTest::fixture);server.start();try{
  reset();partial();ok(new File(dir,key+".part").length()==65536,"partial retained");ok(new File(dir,key+".meta").exists(),"validator retained");ok(!Files.readString(new File(dir,key+".meta").toPath()).contains("http"),"no source URL in metadata");File f=fetch("same",null);ok(Arrays.equals(Files.readAllBytes(f.toPath()),data),"range resume exact bytes");ok(offsets.equals(Arrays.asList(0L,65536L)),"only remaining bytes requested");ok(validators.get(1).equals("\"v1\""),"If-Range strong validator");ok(!new File(dir,key+".meta").exists(),"completed metadata retired");
  reset();partial();behavior="ignore";f=fetch("same",null);ok(Arrays.equals(Files.readAllBytes(f.toPath()),data),"200 restarts without appending");
  reset();partial();etag="\"v2\"";f=fetch("same",null);ok(Arrays.equals(Files.readAllBytes(f.toPath()),data),"changed entity safely restarts");
  reset();partial();behavior="bad-range";boolean denied=false;try{fetch("same",null);}catch(ProtocolException e){denied=true;}ok(denied,"wrong byte range rejected");ok(!new File(dir,key+".part").exists(),"inconsistent partial discarded");
  reset();behavior="weak";partial();ok(!new File(dir,key+".part").exists(),"weak-only validator cannot resume");f=fetch("same",null);ok(offsets.get(1)==0,"weak validator restart at zero");
  reset();behavior="date";partial();f=fetch("same",null);ok(Arrays.equals(Files.readAllBytes(f.toPath()),data),"last-modified resume exact");ok(validators.get(1).startsWith("Wed,"),"If-Range last-modified");
  reset();partial();f=fetch("new-version",null);ok(offsets.get(1)==0,"fresh metadata identity invalidates old partial");
  reset();behavior="empty";denied=false;try{fetch("same",null);}catch(EOFException e){denied=true;}ok(denied,"empty original rejected");
  reset();AtomicBoolean cancel=new AtomicBoolean();denied=false;try{fetch("same",new OriginalTransfer.Progress(){public boolean cancelled(){return cancel.get();}public void update(int p){cancel.set(true);}});}catch(InterruptedIOException e){denied=true;}ok(denied,"cancellation observed during transfer");long length=new File(dir,key+".part").length();ok(length>0&&length<data.length,"cancelled authorized original retains partial");f=fetch("same",null);ok(offsets.get(1)==length,"cancelled original resumes exact offset");ok(Arrays.equals(Files.readAllBytes(f.toPath()),data),"cancel/resume exact bytes");
  reset();partial();behavior="416";f=fetch("same",null);ok(Arrays.equals(Files.readAllBytes(f.toPath()),data),"416 restarts safely");ok(offsets.equals(Arrays.asList(0L,65536L,0L)),"416 bounded fresh retry");
  reset();behavior="encoded";denied=false;try{fetch("same",null);}catch(IOException e){denied=true;}ok(denied,"encoded range rejected");
  reset();behavior="reject";denied=false;try{fetch("same",null);}catch(IOException e){denied=true;}ok(denied&&calls==1,"403 is never converted into audio");
  ok(!OriginalTransfer.key("ownerA","track").equals(OriginalTransfer.key("ownerB","track")),"partial account isolation");
  reset();denied=false;try{OriginalTransfer.fetch(dir,"../unsafe","same",(o,v)->null,null);}catch(IOException e){denied=true;}ok(denied,"path traversal rejected");
  reset();partial();OriginalTransfer.clear(dir);ok(dir.list().length==0,"explicit logout removes partials");
  System.out.println("OriginalTransfer: "+checks+" checks passed; actual loopback HTTP only, authorized-original transfer contract");
 }finally{server.stop(0);reset();dir.delete();}}
}
