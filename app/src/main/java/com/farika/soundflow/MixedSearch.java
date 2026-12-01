package com.farika.soundflow;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;
import java.io.InterruptedIOException;
import java.util.function.BooleanSupplier;
/** Three independent, paginated SoundCloud result streams interleaved in one list. */
final class MixedSearch {
 static final int TRACK=0,PERSON=1,PLAYLIST=2;
 static final class Item {final int type;final Library.Track track;final JSONObject object;Item(Library.Track t){type=TRACK;track=t;object=null;}Item(int type,JSONObject j){this.type=type;object=j;track=null;}String key(){return type+":"+(track!=null?track.id():object.optString("id"));}}
 static final class Batch {final ArrayList<Item> items=new ArrayList<>();final String[] next=new String[3];boolean failed;}
 static Batch fetch(ScApi api,String q,String[] cursors,BooleanSupplier cancelled)throws Exception{
  if(cancelled.getAsBoolean())throw new InterruptedIOException();
  Batch out=new Batch();
  ArrayList<ArrayList<Item>> buckets=new ArrayList<>(3);
  for(int i=0;i<3;i++)buckets.add(new ArrayList<>());
  int active=0;for(int i=0;i<3;i++)if(cursors[i]!=null)active++;
  if(active==0)return out;
  if(active==1){
   for(int i=0;i<3;i++)if(cursors[i]!=null)fetchOne(api,q,cursors[i],i,cancelled,buckets.get(i),out);
  }else{
   ExecutorService pool=Executors.newFixedThreadPool(active);
   try{
    ArrayList<Future<Boolean>> futures=new ArrayList<>(active);
    for(int i=0;i<3;i++){
     final int idx=i;final String cursor=cursors[i];
     if(cursor==null)continue;
     futures.add(pool.submit(()->fetchOne(api,q,cursor,idx,cancelled,buckets.get(idx),out)));
    }
    for(Future<Boolean> f:futures){
     try{f.get();}
     catch(ExecutionException e){if(e.getCause() instanceof InterruptedIOException)throw (InterruptedIOException)e.getCause();}
    }
   }finally{pool.shutdownNow();}
  }
  int maximum=0;for(ArrayList<Item> b:buckets)maximum=Math.max(maximum,b.size());
  for(int index=0;index<maximum;index++)for(ArrayList<Item> b:buckets)if(index<b.size())out.items.add(b.get(index));
  return out;
 }
 private static boolean fetchOne(ScApi api,String q,String cursor,int i,BooleanSupplier cancelled,ArrayList<Item> bucket,Batch out)throws InterruptedIOException{
  if(cancelled.getAsBoolean())throw new InterruptedIOException();
  try{
   ScApi.Page p=i==TRACK?api.search(q,cursor):i==PERSON?api.searchPeople(q,cursor):api.searchPlaylists(q,cursor);
   String n=p.next;
   out.next[i]=n==null||n.isEmpty()||n.equals(cursor)?null:n;
   if(i==TRACK){for(Library.Track t:p.tracks)if(!t.id().isEmpty())bucket.add(new Item(t));}
   else for(JSONObject j:i==PERSON?p.users:p.playlists)if(j.optString("id").matches("[0-9]{1,20}"))bucket.add(new Item(i,j));
   return true;
  }catch(Exception e){
   if(cancelled.getAsBoolean())throw new InterruptedIOException();
   out.failed=true;out.next[i]=null;return false;
  }
 }
 static boolean hasNext(String[] cursors){for(String c:cursors)if(c!=null)return true;return false;}
}
