package com.farika.soundflow;
import android.content.Context;import android.graphics.*;import java.io.*;import java.security.*;import java.nio.charset.StandardCharsets;import java.util.*;
/** Public artwork thumbnails only. No account tokens, source URLs or audio on disk. */
final class ArtworkDisk {
 interface Fetch {Bitmap read()throws Exception;}
 static Bitmap read(Context context,String url,int edge,Fetch fetch)throws Exception{
  File dir=new File(context.getCacheDir(),"artwork-v1");dir.mkdirs();String name;
  try{byte[] digest=MessageDigest.getInstance("SHA-256").digest((url+"#"+edge).getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte v:digest)b.append(String.format(java.util.Locale.ROOT,"%02x",v&255));name=b.toString();}catch(Exception e){return fetch.read();}
  File target=new File(dir,name+".jpg");if(target.isFile()){Bitmap cached=BitmapFactory.decodeFile(target.getPath());if(cached!=null){target.setLastModified(System.currentTimeMillis());return cached;}target.delete();}
  Bitmap result=fetch.read();if(result==null)return null;
  File temporary=null;try{temporary=File.createTempFile("thumb-",".tmp",dir);boolean ok;try(FileOutputStream out=new FileOutputStream(temporary)){ok=result.compress(Bitmap.CompressFormat.JPEG,88,out);}if(ok){target.delete();temporary.renameTo(target);}trim(dir);}catch(IOException ignored){}finally{if(temporary!=null)temporary.delete();}return result;
 }
 private static void trim(File dir){File[] files=dir.listFiles((d,n)->n.endsWith(".jpg"));if(files==null)return;long bytes=0;for(File file:files)bytes+=file.length();if(bytes<=24*1024*1024&&files.length<=256)return;Arrays.sort(files,Comparator.comparingLong(File::lastModified));int count=files.length;for(File file:files){if(bytes<=20*1024*1024&&count<=220)break;long size=file.length();if(file.delete()){bytes-=size;count--;}}}
}
