package com.farika.soundflow;

import android.content.*;
import android.net.Uri;
import android.os.*;
import android.support.v4.media.*;
import android.support.v4.media.session.*;
import androidx.annotation.*;
import androidx.media.MediaBrowserServiceCompat;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;

/** Android Auto and Wear OS MediaBrowserService synced with PlaybackService. */
public class AutoMediaService extends MediaBrowserServiceCompat {
 static final String ROOT_ID="root";
 static final String NODE_WAVE="wave";
 static final String NODE_LIKES="likes";
 static final String NODE_PLAYLISTS="playlists";
 static final String NODE_OFFLINE="offline";
 static final String NODE_OWN="own";
 private static final String STYLE_KEY="android.media.browse.CONTENT_STYLE_SUPPORTED";
 private static final String STYLE_BROWSABLE="android.media.browse.CONTENT_STYLE_BROWSABLE_HINT";
 private static final String STYLE_PLAYABLE="android.media.browse.CONTENT_STYLE_PLAYABLE_HINT";
 private static final int STYLE_LIST=1;

 private MediaSessionCompat session;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private final Handler main=new Handler(Looper.getMainLooper());
 private boolean registered;

 private final BroadcastReceiver stateReceiver=new BroadcastReceiver(){
  @Override public void onReceive(Context c,Intent i){syncSessionState();}
 };

 @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
 @Override public void onCreate(){
  super.onCreate();
  session=new MediaSessionCompat(this,"SoundFlowAuto");
  session.setCallback(new SessionCallback());
  session.setRatingType(RatingCompat.RATING_HEART);
  session.setActive(true);
  setSessionToken(session.getSessionToken());
  IntentFilter filter=new IntentFilter(PlaybackService.EVENT);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(stateReceiver,filter,Context.RECEIVER_NOT_EXPORTED);
  else registerReceiver(stateReceiver,filter,getPackageName()+".INTERNAL",null);
  registered=true;
  syncSessionState();
 }

 @Override public void onDestroy(){
  if(registered){try{unregisterReceiver(stateReceiver);}catch(RuntimeException ignored){}registered=false;}
  worker.shutdownNow();
  if(session!=null){session.setActive(false);session.release();session=null;}
  super.onDestroy();
 }

 @Nullable @Override public BrowserRoot onGetRoot(@NonNull String clientPackageName,int clientUid,@Nullable Bundle rootHints){
  Bundle extras=new Bundle();
  extras.putBoolean(STYLE_KEY,true);
  extras.putInt(STYLE_BROWSABLE,STYLE_LIST);
  extras.putInt(STYLE_PLAYABLE,STYLE_LIST);
  return new BrowserRoot(ROOT_ID,extras);
 }

 List<MediaBrowserCompat.MediaItem> rootItems(){
  ArrayList<MediaBrowserCompat.MediaItem> items=new ArrayList<>(5);
  items.add(folder(NODE_WAVE,L10n.t("Моя волна","My Wave"),L10n.t("Персональный поток","Personal mix")));
  items.add(folder(NODE_LIKES,L10n.t("Любимое","Favorites"),L10n.t("Понравившиеся треки","Liked tracks")));
  items.add(folder(NODE_PLAYLISTS,L10n.t("Плейлисты","Playlists"),L10n.t("Коллекция плейлистов","Your playlists")));
  items.add(folder(NODE_OFFLINE,L10n.t("Офлайн","Offline"),L10n.t("Сохранённые на устройстве","Saved on device")));
  items.add(folder(NODE_OWN,L10n.t("Своё","Local"),L10n.t("Локальные аудиофайлы","On-device audio files")));
  return items;
 }

 @Override public void onLoadChildren(@NonNull String parentId,@NonNull Result<List<MediaBrowserCompat.MediaItem>> result){
  if(ROOT_ID.equals(parentId)){
   result.sendResult(rootItems());
   return;
  }
  result.detach();
  worker.execute(()->{
   try{
    List<MediaBrowserCompat.MediaItem> items=loadNode(parentId);
    result.sendResult(items);
   }catch(Exception e){
    result.sendResult(Collections.emptyList());
   }
  });
 }

 @Override public void onSearch(@NonNull String query,Bundle extras,@NonNull Result<List<MediaBrowserCompat.MediaItem>> result){
  final String q=query==null?"":query.trim();
  if(q.isEmpty()){result.sendResult(Collections.emptyList());return;}
  result.detach();
  worker.execute(()->{
   try{
    ArrayList<Library.Track> found=searchTracks(q);
    result.sendResult(toPlayableItems("search:"+q,found));
   }catch(Exception e){
    result.sendResult(Collections.emptyList());
   }
  });
 }

 private String owner(){return getSharedPreferences("profile",0).getString("id","");}

 private List<MediaBrowserCompat.MediaItem> loadNode(String parentId)throws Exception{
  if(NODE_PLAYLISTS.equals(parentId)){
   ArrayList<MediaBrowserCompat.MediaItem> out=new ArrayList<>();
   PlaylistCache cache=new PlaylistCache(this);
   LinkedHashMap<String,JSONObject> merged=new LinkedHashMap<>();
   for(JSONObject p:cache.list("own"))merged.put(p.optString("id"),p);
   for(JSONObject p:cache.list("liked"))if(!merged.containsKey(p.optString("id")))merged.put(p.optString("id"),p);
   if(merged.isEmpty()&&!owner().isEmpty()&&!Session.get(this).isEmpty()){
    try{
     ScApi api=new ScApi(this);
     for(JSONObject p:api.playlists(owner(),false,"").playlists)merged.put(p.optString("id"),p);
    }catch(Exception ignored){}
   }
   for(JSONObject p:merged.values()){
    String id=p.optString("id");
    if(id.isEmpty())continue;
    String title=p.optString("title",L10n.t("Плейлист","Playlist"));
    String sub=SoundFlowUi.trackCountLabel(p.optInt("track_count",0));
    out.add(folder("pl:"+id,title,sub));
   }
   return out;
  }
  List<Library.Track> list=tracksForBucket(parentId);
  return toPlayableItems(parentId,list);
 }

 private List<Library.Track> tracksForBucket(String bucket)throws Exception{
  if(NODE_WAVE.equals(bucket)){
   String uid=owner();
   String mode=getSharedPreferences("recommendation_settings",0).getString(uid+":mode","mix");
   boolean familiar=getSharedPreferences("recommendation_settings",0).getBoolean(uid+":familiar",true);
   HomeFeed feed=new HomeFeed(this);
   HomeFeed.State st=feed.get(feed.key(uid,mode,familiar));
   if(st!=null&&!st.tracks.isEmpty())return st.tracks;
   if(!uid.isEmpty()&&!Session.get(this).isEmpty()){
    ScApi.Page page=new RecommendationEngine(this).generate(uid,mode,()->false);
    if(!page.tracks.isEmpty())return page.tracks;
   }
   return new OfflineStore(this).list();
  }
  if(NODE_LIKES.equals(bucket)){
   PlaylistCache cache=new PlaylistCache(this);
   if(cache.contains("likes"))return cache.tracks("likes");
   if(!owner().isEmpty()&&!Session.get(this).isEmpty())return new ScApi(this).likes(owner(),"").tracks;
   return Collections.emptyList();
  }
  if(NODE_OFFLINE.equals(bucket)){
   return new OfflineStore(this).list();
  }
  if(NODE_OWN.equals(bucket)){
   LocalAudioStore store=new LocalAudioStore(this);
   ArrayList<Library.Track> out=new ArrayList<>();
   for(LocalAudioStore.Entry e:store.list(LocalAudioStore.Sort.NEWEST))out.add(e.track());
   return out;
  }
  if(bucket.startsWith("pl:")){
   String id=bucket.substring(3);
   PlaylistCache cache=new PlaylistCache(this);
   if(cache.contains(id))return cache.tracks(id);
   if(!id.isEmpty())return new ScApi(this).playlistTracks(id);
  }
  if(bucket.startsWith("search:")){
   return searchTracks(bucket.substring(7));
  }
  return Collections.emptyList();
 }

 private ArrayList<Library.Track> searchTracks(String q){
  ArrayList<Library.Track> out=new ArrayList<>();
  LinkedHashSet<String> seen=new LinkedHashSet<>();
  for(Library.Track t:LibrarySearch.filter(new OfflineStore(this).list(),q))if(seen.add(t.uri))out.add(t);
  try{
   ScApi.Page p=new ScApi(this).search(q,"");
   for(Library.Track t:p.tracks)if(seen.add(t.uri))out.add(t);
  }catch(Exception ignored){}
  return out;
 }

 private static MediaBrowserCompat.MediaItem folder(String id,String title,String subtitle){
  MediaDescriptionCompat desc=new MediaDescriptionCompat.Builder()
   .setMediaId(id)
   .setTitle(title)
   .setSubtitle(subtitle)
   .build();
  return new MediaBrowserCompat.MediaItem(desc,MediaBrowserCompat.MediaItem.FLAG_BROWSABLE);
 }

 private static List<MediaBrowserCompat.MediaItem> toPlayableItems(String bucket,List<Library.Track> tracks){
  ArrayList<MediaBrowserCompat.MediaItem> out=new ArrayList<>(Math.min(100,tracks.size()));
  int limit=Math.min(100,tracks.size());
  for(int i=0;i<limit;i++){
   Library.Track t=tracks.get(i);
   MediaDescriptionCompat.Builder b=new MediaDescriptionCompat.Builder()
    .setMediaId("play|"+bucket+"|"+t.uri)
    .setTitle(t.title)
    .setSubtitle(t.artist);
   String art=t.artwork();
   if(!art.isEmpty())b.setIconUri(Uri.parse(art));
   out.add(new MediaBrowserCompat.MediaItem(b.build(),MediaBrowserCompat.MediaItem.FLAG_PLAYABLE));
  }
  return out;
 }

 private void startQueue(List<Library.Track> tracks,String startUri,boolean wave,String modeContext){
  if(tracks==null||tracks.isEmpty())return;
  Library lib=new Library(this);
  ArrayList<String> q=new ArrayList<>(tracks.size());
  String chosen=startUri;
  for(Library.Track t:tracks){
   if(!OfflineStore.isOffline(t.uri)&&!wave)lib.upsert(t);
   q.add(t.uri);
  }
  if(wave)new WaveCatalog(this).put(tracks);
  lib.save();
  if(chosen==null||!q.contains(chosen))chosen=q.get(0);
  Intent play=new Intent(this,PlaybackService.class)
   .setAction("PLAY")
   .putExtra("uri",chosen)
   .putStringArrayListExtra("queue",q)
   .putExtra("modeContext",modeContext)
   .putExtra("playlistContext",!wave)
   .putExtra("wave",wave);
  main.post(()->startForegroundService(play));
 }

 private void syncSessionState(){
  if(session==null)return;
  PlaybackService s=PlaybackService.instance;
  Library.Track t=s!=null?s.activeTrack():null;
  if(t==null){
   PlaybackCheckpoint.Snapshot snap=PlaybackCheckpoint.read(this);
   if(snap!=null)t=new Library(this).find(snap.current());
  }
  if(t!=null){
   MediaMetadataCompat.Builder mb=new MediaMetadataCompat.Builder()
    .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID,t.uri)
    .putString(MediaMetadataCompat.METADATA_KEY_TITLE,t.title)
    .putString(MediaMetadataCompat.METADATA_KEY_ARTIST,t.artist)
    .putLong(MediaMetadataCompat.METADATA_KEY_DURATION,s!=null?s.duration():t.duration);
   if(s!=null&&s.noticeArtwork()!=null){
    mb.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART,s.noticeArtwork());
    mb.putBitmap(MediaMetadataCompat.METADATA_KEY_ART,s.noticeArtwork());
   }
   String art=t.artwork();
   if(!art.isEmpty())mb.putString(MediaMetadataCompat.METADATA_KEY_ALBUM_ART_URI,art);
   session.setMetadata(mb.build());
  }
  boolean playing=s!=null&&s.isPlaying();
  boolean loading=s!=null&&s.isLoading();
  long pos=s!=null?s.position():0;
  float speed=playing?s.speed():0f;
  int st=s==null?PlaybackStateCompat.STATE_PAUSED:loading&&!playing?PlaybackStateCompat.STATE_BUFFERING:playing?PlaybackStateCompat.STATE_PLAYING:PlaybackStateCompat.STATE_PAUSED;
  PlaybackStateCompat.Builder pb=new PlaybackStateCompat.Builder()
   .setActions(PlaybackStateCompat.ACTION_PLAY|PlaybackStateCompat.ACTION_PAUSE|PlaybackStateCompat.ACTION_PLAY_PAUSE|PlaybackStateCompat.ACTION_SKIP_TO_NEXT|PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS|PlaybackStateCompat.ACTION_SEEK_TO|PlaybackStateCompat.ACTION_STOP|PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID|PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH)
   .setState(st,pos,speed);
  if(t!=null&&!t.id().isEmpty()){
   pb.addCustomAction(new PlaybackStateCompat.CustomAction.Builder(PlaybackNotice.LIKE_ACTION,t.liked?L10n.t("Убрать лайк","Unlike"):L10n.t("В любимое","Like"),t.liked?R.drawable.ic_heart_filled:R.drawable.ic_heart_outline).build());
  }
  if(s!=null&&!s.error.isEmpty()){
   pb.setErrorMessage(PlaybackStateCompat.ERROR_CODE_APP_ERROR,s.error);
  }
  session.setPlaybackState(pb.build());
 }

 private final class SessionCallback extends MediaSessionCompat.Callback {
  @Override public void onPlay(){
   PlaybackService s=PlaybackService.instance;
   if(s!=null){s.resume();return;}
   if(PlaybackCheckpoint.read(AutoMediaService.this)!=null){
    startForegroundService(new Intent(AutoMediaService.this,PlaybackService.class).setAction("RESTORE"));
    return;
   }
   worker.execute(()->{
    try{startQueue(tracksForBucket(NODE_WAVE),null,true,"wave");}catch(Exception ignored){}
   });
  }
  @Override public void onPause(){
   PlaybackService s=PlaybackService.instance;
   if(s!=null)s.pause();
  }
  @Override public void onStop(){onPause();}
  @Override public void onSkipToNext(){
   PlaybackService s=PlaybackService.instance;
   if(s!=null)s.next();
   else if(PlaybackCheckpoint.read(AutoMediaService.this)!=null)startForegroundService(new Intent(AutoMediaService.this,PlaybackService.class).setAction("NEXT"));
  }
  @Override public void onSkipToPrevious(){
   PlaybackService s=PlaybackService.instance;
   if(s!=null)s.previous();
   else if(PlaybackCheckpoint.read(AutoMediaService.this)!=null)startForegroundService(new Intent(AutoMediaService.this,PlaybackService.class).setAction("PREV"));
  }
  @Override public void onSeekTo(long pos){
   PlaybackService s=PlaybackService.instance;
   if(s!=null)s.seek((int)pos);
  }
  @Override public void onPlayFromMediaId(String mediaId,Bundle extras){
   if(mediaId==null||mediaId.isEmpty())return;
   worker.execute(()->{
    try{
     if(mediaId.startsWith("play|")){
      int first=mediaId.indexOf('|');
      int second=mediaId.indexOf('|',first+1);
      if(second>first){
       String bucket=mediaId.substring(first+1,second);
       String uri=mediaId.substring(second+1);
       List<Library.Track> tracks=tracksForBucket(bucket);
       if(!tracks.isEmpty()){
        startQueue(tracks,uri,NODE_WAVE.equals(bucket),"auto:"+bucket);
        return;
       }
      }
     }
     Library.Track t=new Library(AutoMediaService.this).find(mediaId);
     if(t!=null)startQueue(Collections.singletonList(t),t.uri,false,"auto");
    }catch(Exception ignored){}
   });
  }
  @Override public void onPlayFromSearch(String query,Bundle extras){
   final String q=query==null?"":query.trim();
   if(q.isEmpty()){onPlay();return;}
   worker.execute(()->{
    try{
     ArrayList<Library.Track> found=searchTracks(q);
     if(!found.isEmpty())startQueue(found,found.get(0).uri,false,"auto:search");
    }catch(Exception ignored){}
   });
  }
  @Override public void onCustomAction(String action,Bundle extras){
   if(!PlaybackNotice.LIKE_ACTION.equals(action))return;
   PlaybackService s=PlaybackService.instance;
   Library.Track t=s==null?null:s.activeTrack();
   if(t==null||t.id().isEmpty())return;
   Intent i=NotificationLikeService.command(AutoMediaService.this,t,!t.liked).setClass(AutoMediaService.this,PlaybackService.class).setAction("NOTICE_LIKE");
   startForegroundService(i);
  }
 }
}
