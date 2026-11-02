package com.farika.soundflow;
import org.json.*;import java.util.*;
/** Small account-scoped metadata cache. No tokens, audio addresses or complete track lists. */
final class PlaylistDirectory {
 private static final LinkedHashMap<String,Entry> cache=new LinkedHashMap<>();
 private static final class Entry{long at=android.os.SystemClock.elapsedRealtime();ArrayList<JSONObject> lists=new ArrayList<>();}
 static synchronized void clear(String owner){cache.keySet().removeIf(k->k.startsWith(owner+":"));}
 static ScApi.Page load(ScApi api,String owner,boolean liked,LibraryPager.Control control)throws Exception{String key=owner+":"+liked+":"+api.getClass().getName(); synchronized(PlaylistDirectory.class){Entry e=cache.get(key);if(e!=null&&android.os.SystemClock.elapsedRealtime()-e.at<60000){control.check();ScApi.Page out=new ScApi.Page();for(JSONObject p:e.lists)out.playlists.add(new JSONObject(p.toString()));return out;}}ScApi.Page out=LibraryPager.all(next->api.playlists(owner,liked,next),control);Entry entry=new Entry();for(JSONObject p:out.playlists)entry.lists.add(new JSONObject(ScApi.playlistSummary(p).toString()));synchronized(PlaylistDirectory.class){cache.put(key,entry);while(cache.size()>8)cache.remove(cache.keySet().iterator().next());}return out;}
}
