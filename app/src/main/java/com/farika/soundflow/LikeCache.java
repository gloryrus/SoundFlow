package com.farika.soundflow;
import android.content.Context;import java.util.*;import org.json.JSONObject;
/** Keep the cached favourites list consistent only after a confirmed server mutation. */
final class LikeCache {
 static void confirmed(Context c,String owner,String id,boolean liked,Library.Track track){if(owner==null||!owner.equals(DownloadSync.owner(c))||id==null||id.isEmpty())return;try{PlaylistCache cache=new PlaylistCache(c);JSONObject old=cache.get("likes");if(old==null)return;ArrayList<Library.Track> rows=cache.tracks("likes");if(liked&&track==null){for(Library.Track t:rows)if(id.equals(t.id())){track=t;break;}}rows.removeIf(t->id.equals(t.id()));if(liked&&track!=null&&id.equals(track.id())){track.liked=true;rows.add(0,track);}cache.put("likes",old.optString("title",L10n.t("Любимое","Favorites")),"favorites",rows,old.optBoolean("requested"),owner);}catch(Exception ignored){/* A cache failure never turns an unconfirmed write into success. */}}
}
