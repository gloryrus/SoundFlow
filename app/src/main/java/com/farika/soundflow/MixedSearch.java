package com.farika.soundflow;
import org.json.JSONObject;import java.util.*;import java.io.InterruptedIOException;import java.util.function.BooleanSupplier;
/** Three independent, paginated SoundCloud result streams interleaved in one list. */
final class MixedSearch {
 static final int TRACK=0,PERSON=1,PLAYLIST=2;
 static final class Item {final int type;final Library.Track track;final JSONObject object;Item(Library.Track t){type=TRACK;track=t;object=null;}Item(int type,JSONObject j){this.type=type;object=j;track=null;}String key(){return type+":"+(track!=null?track.id():object.optString("id"));}}
 static final class Batch {final ArrayList<Item> items=new ArrayList<>();final String[] next=new String[3];boolean failed;}
 static Batch fetch(ScApi api,String q,String[] cursors,BooleanSupplier cancelled)throws Exception{Batch out=new Batch();ArrayList<ArrayList<Item>> buckets=new ArrayList<>();for(int i=0;i<3;i++)buckets.add(new ArrayList<>());
  for(int i=0;i<3;i++){if(cancelled.getAsBoolean())throw new InterruptedIOException();if(cursors[i]==null)continue;try{ScApi.Page p=i==TRACK?api.search(q,cursors[i]):i==PERSON?api.searchPeople(q,cursors[i]):api.searchPlaylists(q,cursors[i]);String n=p.next;out.next[i]=n==null||n.isEmpty()||n.equals(cursors[i])?null:n;if(i==TRACK){for(Library.Track t:p.tracks)if(!t.id().isEmpty())buckets.get(i).add(new Item(t));}else for(JSONObject j:i==PERSON?p.users:p.playlists)if(j.optString("id").matches("[0-9]{1,20}"))buckets.get(i).add(new Item(i,j));}catch(Exception e){if(cancelled.getAsBoolean())throw new InterruptedIOException();out.failed=true;out.next[i]=null;}}
  int maximum=0;for(ArrayList<Item> b:buckets)maximum=Math.max(maximum,b.size());for(int index=0;index<maximum;index++)for(ArrayList<Item> b:buckets)if(index<b.size())out.items.add(b.get(index));return out;
 }
 static boolean hasNext(String[] cursors){for(String c:cursors)if(c!=null)return true;return false;}
}
