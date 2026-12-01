package com.farika.soundflow;
import java.util.*;
/** Sorting is local to the view and never changes the remote playlist. */
final class PlaylistSort {
 static void apply(List<Library.Track> tracks,int mode){
  if(mode==3){tracks.sort((a,b)->String.CASE_INSENSITIVE_ORDER.compare(a.title,b.title));return;}
  if(mode!=1&&mode!=2)return;
  tracks.sort((a,b)->{String x=date(a),y=date(b);if(x.isEmpty()!=y.isEmpty())return x.isEmpty()?1:-1;int n=x.compareTo(y);return mode==1?-n:n;});
 }
 private static String date(Library.Track t){return t.remote==null?"":t.remote.optString("created_at","");}
}
