package com.farika.soundflow;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.Rating;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.*;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import java.util.*;
import java.util.concurrent.*;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public class PlaybackService extends Service {
 private float speed=1f;
 private final java.util.concurrent.ExecutorService noticeArtworkWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
 private android.graphics.Bitmap noticeArt;private String noticeArtKey="";private boolean noticeArtPending;
 private PowerManager.WakeLock loadWakeLock;
 private final ArrayList<Integer> shuffleOrder=new ArrayList<>();
 private int shufflePos=0;

 private void requestNoticeArtwork(Library.Track track){String url=track==null?"":track.artwork();if(url.equals(noticeArtKey))return;noticeArtKey=url;noticeArt=null;noticeArtPending=!url.isEmpty();if(url.isEmpty())return;noticeArtworkWorker.execute(()->{android.graphics.Bitmap image=OfflineArt.read(this,url,384);if(image==null)try{ScApi artApi=new ScApi(this);image=ArtworkDisk.read(this,url,384,()->artApi.artwork(url,384));}catch(Exception ignored){}final android.graphics.Bitmap loaded=image;handler.post(()->{if(!stopped&&url.equals(noticeArtKey)){noticeArt=loaded;noticeArtPending=false;if(loaded!=null)publish();}});});}

 public float speed(){return speed;}
 public void setSpeed(float value){if(value!=0.5f&&value!=1f&&value!=1.5f&&value!=2f)return;speed=value;getSharedPreferences("playback_settings",0).edit().putFloat("speed",value).apply();if(player!=null)player.setPlaybackSpeed(value);publish();}

 public static int crossfadeSeconds(Context c){int v=c.getSharedPreferences("playback_settings",0).getInt("crossfade_sec",0);return (v==2||v==4||v==6)?v:0;}
 public static void setCrossfadeSeconds(Context c,int sec){int clean=(sec==2||sec==4||sec==6)?sec:0;c.getSharedPreferences("playback_settings",0).edit().putInt("crossfade_sec",clean).apply();}

 static final String ACTION_SLEEP_ALARM="com.farika.soundflow.SLEEP_ALARM";
 private long sleepUntilElapsed=0;private boolean sleepEndTrack=false;
 private final BroadcastReceiver sleepAlarmReceiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){checkSleepTimer();}};
 private PendingIntent sleepAlarmIntent(){
  return PendingIntent.getBroadcast(this,77,new Intent(ACTION_SLEEP_ALARM).setPackage(getPackageName()),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 private void scheduleSleepAlarm(long triggerAtElapsed){
  try{
   AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE);
   if(am!=null)am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,triggerAtElapsed,sleepAlarmIntent());
  }catch(RuntimeException ignored){}
 }
 private void cancelSleepAlarm(){
  try{
   AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE);
   if(am!=null)am.cancel(sleepAlarmIntent());
  }catch(RuntimeException ignored){}
 }
 private void fireSleepTimer(){
  sleepUntilElapsed=0;
  cancelSleepAlarm();
  handler.removeCallbacks(sleepTick);
  pause();
  if(player!=null)player.setVolume(1f);
  publish();
 }
 private float sleepVolume(){
  if(sleepUntilElapsed<=0)return 1f;
  long rem=sleepUntilElapsed-SystemClock.elapsedRealtime();
  return rem<=0?0.02f:rem<=8000?Math.max(0.02f,rem/8000f):1f;
 }
 void checkSleepTimer(){
  if(stopped||sleepUntilElapsed<=0)return;
  long rem=sleepUntilElapsed-SystemClock.elapsedRealtime();
  if(rem<=0){fireSleepTimer();return;}
  if(rem<=8000&&player!=null&&player.isPlaying())player.setVolume(Math.max(0.02f,rem/8000f));
 }
 private final Runnable sleepTick=new Runnable(){public void run(){
  if(stopped||sleepUntilElapsed<=0)return;
  long rem=sleepUntilElapsed-SystemClock.elapsedRealtime();
  if(rem<=0){fireSleepTimer();return;}
  if(rem<=8000&&player!=null&&player.isPlaying())player.setVolume(Math.max(0.02f,rem/8000f));
  handler.postDelayed(this,rem<=8500?150:1000);
 }};
 public void setSleepMinutes(int minutes){
  if(minutes<=0){cancelSleepTimer();return;}
  setSleepDelayMs(minutes*60000L);
 }
 void setSleepDelayMs(long delayMs){
  if(delayMs<=0){cancelSleepTimer();return;}
  stopped=false;
  sleepEndTrack=false;
  sleepUntilElapsed=SystemClock.elapsedRealtime()+delayMs;
  if(player!=null)player.setVolume(1f);
  scheduleSleepAlarm(sleepUntilElapsed);
  handler.removeCallbacks(sleepTick);
  handler.post(sleepTick);
  publish();
 }
 public void setSleepEndOfTrack(){
  stopped=false;
  sleepUntilElapsed=0;
  cancelSleepAlarm();
  handler.removeCallbacks(sleepTick);
  if(player!=null)player.setVolume(1f);
  sleepEndTrack=true;
  publish();
 }
 public void cancelSleepTimer(){
  sleepUntilElapsed=0;
  sleepEndTrack=false;
  cancelSleepAlarm();
  handler.removeCallbacks(sleepTick);
  if(player!=null)player.setVolume(1f);
  publish();
 }
 public long sleepRemainingMs(){return sleepUntilElapsed<=0?0:Math.max(0,sleepUntilElapsed-SystemClock.elapsedRealtime());}
 public boolean sleepEndOfTrack(){return sleepEndTrack;}
 public boolean sleepActive(){return sleepEndTrack||sleepRemainingMs()>0;}

 private ExoPlayer fadingPlayer;private OfflineStore.Open fadingOffline;
 private long fadeOutStart=0,fadeOutDur=0,fadeInStart=0,fadeInDur=0;
 private boolean crossfadeTriggered=false;
 private final Runnable fadeTick=new Runnable(){public void run(){
  if(stopped){releaseFading();return;}
  long now=SystemClock.elapsedRealtime();
  boolean more=false;
  if(fadingPlayer!=null&&fadeOutDur>0){
   float p=(now-fadeOutStart)/(float)fadeOutDur;
   if(p>=1f){releaseFading();}
   else{fadingPlayer.setVolume(Math.max(0f,1f-p));more=true;}
  }
  if(player!=null&&fadeInDur>0&&fadeInStart>0){
   float p=(now-fadeInStart)/(float)fadeInDur;
   if(p>=1f){player.setVolume(1f);fadeInDur=0;fadeInStart=0;}
   else{player.setVolume(Math.max(0.02f,p));more=true;}
  }
  if(more)handler.postDelayed(this,40);
 }};
 private void releaseFading(){
  fadeOutDur=0;fadeOutStart=0;
  if(fadingPlayer!=null){try{fadingPlayer.release();}catch(RuntimeException ignored){}fadingPlayer=null;}
  if(fadingOffline!=null){try{fadingOffline.close();}catch(RuntimeException ignored){}fadingOffline=null;}
 }
 private void handoffForFadeOut(long durMs){
  releaseFading();
  if(player==null||durMs<=120)return;
  fadingPlayer=player;player=null;
  fadingOffline=offlineOpen;offlineOpen=null;
  fadeOutStart=SystemClock.elapsedRealtime();
  fadeOutDur=durMs;
  handler.removeCallbacks(fadeTick);
  handler.post(fadeTick);
 }
 Library.Track activeTrack(){return activeTrack;}
 android.graphics.Bitmap noticeArtwork(){return noticeArt;}

 public static final String EVENT="com.farika.soundflow.STATE";public static PlaybackService instance;
 public void resetTaste(){audibleMs=0;lastTick=SystemClock.elapsedRealtime();}
 private long audibleMs=0,lastTick=0;private boolean tasteEligible=false;private TasteStore listeningTaste;private String tasteId="";private long tasteDuration=0;
 private final Runnable listenTick=new Runnable(){public void run(){long now=SystemClock.elapsedRealtime();if(lastTick>0&&tasteEligible&&player!=null&&player.isPlaying())audibleMs+=Math.min(2000,now-lastTick);lastTick=now;checkSleepTimer();checkCrossfade();if((intent.wanted||intent.suspended||loading)&&now-lastCheckpoint>=10000)checkpoint();if(intent.wanted||intent.suspended||loading)handler.postDelayed(this,500);}};
 private void checkCrossfade(){
  int cfSec=crossfadeSeconds(this);
  if(cfSec<=0||crossfadeTriggered||!prepared||player==null||!player.isPlaying()||repeat||sleepEndTrack||(sleepUntilElapsed>0&&sleepRemainingMs()<=15000)||!canNext())return;
  long dur=player.getDuration(),pos=player.getCurrentPosition(),cfMs=cfSec*1000L;
  if(dur!=C.TIME_UNSET&&dur>cfMs+4000L&&pos>0&&dur-pos<=cfMs){
   crossfadeTriggered=true;
   handoffForFadeOut(Math.max(400L,dur-pos));
   fadeInDur=cfMs;
   advance(false);
  }
 }
 private void finishListening(boolean skipped){if(tasteEligible&&listeningTaste!=null&&!tasteId.isEmpty())listeningTaste.record(tasteId,audibleMs,tasteDuration,skipped);audibleMs=0;tasteEligible=false;}
 private AudioEqualizer equalizer;public AudioEqualizer equalizer(){return equalizer;}
 private String offlineUri="";private long offlineExpected;private boolean offlineChecked;private OfflineStore.Open offlineOpen;public String notice="";private long sourceDuration=0;private ExoPlayer player;private MediaSession session;private AudioManager audio;private AudioFocusRequest focus;
 private final FocusIntent intent=new FocusIntent();private boolean focusHeld=false;private long pendingPosition=0,lastCheckpoint=0;private String playbackOwner="";private boolean stopped=false,prepared=false,loading=false,localEnded=false;private ArrayList<String> queue=new ArrayList<>();private int index=0,generation=0;
 private String modeContext="";private AccountWriter noticeWriter;private boolean noticeBusy;
 public boolean shuffle=false,repeat=false,repeatPlaylist=false,playlistContext=false;private int networkAttempts=0;private boolean waitingForNetwork=false;public String current="",error="";private Library.Track activeTrack;
 private final Handler handler=new Handler(Looper.getMainLooper());private final ExecutorService resolver=Executors.newSingleThreadExecutor();
 private boolean wave=false,waveBusy=false,waveWaiting=false;private volatile int waveEpoch=0;private long waveRetryAfter=0;private final LinkedHashSet<String> waveRecent=new LinkedHashSet<>();private final ExecutorService waveWorker=Executors.newSingleThreadExecutor();
 private final Runnable waveRetry=()->{if(wave&&!stopped&&intent.wanted)refillWave();};
 private final BroadcastReceiver noisy=new BroadcastReceiver(){public void onReceive(Context c,Intent i){pause();}};

 private void acquireLoadWakeLock(){
  try{
   if(loadWakeLock==null){
    PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);
    if(pm!=null){
     loadWakeLock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"SoundFlow:PlaybackLoad");
     loadWakeLock.setReferenceCounted(false);
    }
   }
   if(loadWakeLock!=null&&!loadWakeLock.isHeld())loadWakeLock.acquire(60000L);
  }catch(RuntimeException ignored){}
 }
 private void releaseLoadWakeLock(){
  try{if(loadWakeLock!=null&&loadWakeLock.isHeld())loadWakeLock.release();}catch(RuntimeException ignored){}
 }
 private void promoteForeground(){
  try{
   Notification n=notification();
   if(Build.VERSION.SDK_INT>=29)startForeground(7,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
   else startForeground(7,n);
  }catch(RuntimeException ignored){}
 }

 private void resetShuffleOrder(){shuffleOrder.clear();shufflePos=0;}
 private void ensureShuffleOrder(){
  if(!shuffle||wave||queue.size()<=1){resetShuffleOrder();return;}
  if(shuffleOrder.size()==queue.size()&&shufflePos>=0&&shufflePos<shuffleOrder.size()&&shuffleOrder.get(shufflePos)==index)return;
  ArrayList<Integer> rest=new ArrayList<>(queue.size()-1);
  for(int i=0;i<queue.size();i++)if(i!=index)rest.add(i);
  Collections.shuffle(rest);
  shuffleOrder.clear();
  shuffleOrder.add(index);
  shuffleOrder.addAll(rest);
  shufflePos=0;
 }
 public void setShuffle(boolean value){
  shuffle=value;
  resetShuffleOrder();
  if(value)ensureShuffleOrder();
  checkpoint();
  publish();
 }

 @SuppressWarnings("deprecation")
 private static void configureMediaSessionFlags(MediaSession session){session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);}
 @Override public void onCreate(){super.onCreate();speed=getSharedPreferences("playback_settings",0).getFloat("speed",1f);if(speed!=0.5f&&speed!=1f&&speed!=1.5f&&speed!=2f)speed=1f;equalizer=new AudioEqualizer(this);handler.postDelayed(listenTick,1000);androidx.media3.common.util.Log.setLogLevel(androidx.media3.common.util.Log.LOG_LEVEL_OFF);instance=this;playbackOwner=PlaybackCheckpoint.owner(this);audio=(AudioManager)getSystemService(AUDIO_SERVICE);
  focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setAcceptsDelayedFocusGain(true).setOnAudioFocusChangeListener(this::focusChanged,handler).build();
  getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("playback",L10n.t("Воспроизведение","Playback"),NotificationManager.IMPORTANCE_LOW));
  session=new MediaSession(this,"SoundFlow");configureMediaSessionFlags(session);session.setCallback(new MediaSession.Callback(){public void onPlay(){resume();}public void onPause(){pause();}public void onSkipToNext(){next();}public void onSkipToPrevious(){previous();}public void onSeekTo(long p){seek((int)p);}public void onStop(){pause();}public void onCustomAction(String action,Bundle extras){if(PlaybackNotice.LIKE_ACTION.equals(action)&&activeTrack!=null)likeFromNotice(activeTrack.id(),PlaybackCheckpoint.owner(PlaybackService.this),!activeTrack.liked);}public void onSetRating(Rating rating){if(rating!=null&&rating.isRated()&&rating.getRatingStyle()==Rating.RATING_HEART&&activeTrack!=null)likeFromNotice(activeTrack.id(),PlaybackCheckpoint.owner(PlaybackService.this),rating.hasHeart());}});session.setRatingType(Rating.RATING_HEART);session.setActive(true);
  if(Build.VERSION.SDK_INT>=33){registerReceiver(noisy,new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),Context.RECEIVER_NOT_EXPORTED);registerReceiver(sleepAlarmReceiver,new IntentFilter(ACTION_SLEEP_ALARM),Context.RECEIVER_NOT_EXPORTED);}
  else{registerReceiver(noisy,new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));registerReceiver(sleepAlarmReceiver,new IntentFilter(ACTION_SLEEP_ALARM));}
 }
 void focusChanged(int change){
  if(stopped)return;
  if(change==AudioManager.AUDIOFOCUS_GAIN){focusHeld=intent.wanted;boolean again=intent.gain();if(player!=null)player.setVolume(sleepVolume());if(again&&prepared&&player!=null){player.play();}checkpoint();publish();}
  else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK){if(player!=null)player.setVolume(.2f);}
  else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT){focusHeld=false;intent.transientLoss();if(player!=null)player.pause();checkpoint();publish();}
  else if(change==AudioManager.AUDIOFOCUS_LOSS){focusHeld=false;pause();}
 }
 public void checkpoint(){if(!stopped&&!modeContext.isEmpty()&&playbackOwner.equals(PlaybackCheckpoint.owner(this)))new PlaybackModes(this).save(modeContext,shuffle,repeat?1:repeatPlaylist?2:0);if(!stopped&&LocalAudioStore.isLocal(current))localAudioStore().position(current,localEnded?0:position(),duration());if(playbackOwner.equals(PlaybackCheckpoint.owner(this))&&!stopped&&!current.isEmpty()&&!queue.isEmpty()){PlaybackCheckpoint.save(this,queue,index,position(),shuffle,repeat,intent.wanted,intent.suspended,playlistContext,repeatPlaylist,wave);lastCheckpoint=SystemClock.elapsedRealtime();}}
 private boolean restore(boolean play){PlaybackCheckpoint.Snapshot s=PlaybackCheckpoint.read(this);if(s==null)return false;modeContext=new PlaybackModes(this).last();wave=s.wave;waveRecent.clear();waveEpoch++;waveBusy=false;waveWaiting=false;queue=s.queue;index=s.index;shuffle=s.shuffle;repeat=s.repeat;playlistContext=s.playlistContext;repeatPlaylist=s.repeatPlaylist;pendingPosition=s.position;resetShuffleOrder();if(shuffle)ensureShuffleOrder();load(play);return true;}
 @Override public int onStartCommand(Intent i,int flags,int id){
  if(i!=null&&"DISMISS".equals(i.getAction())){stopForLocalChange();return START_NOT_STICKY;}
  stopped=false;
  promoteForeground();String a=i==null?"SYSTEM_RESTORE":i.getAction();
  if("PLAY".equals(a)){stopped=false;checkpoint();waveEpoch++;waveBusy=false;waveWaiting=false;waveRetryAfter=0;waveRecent.clear();handler.removeCallbacks(waveRetry);wave=i.getBooleanExtra("wave",false);networkAttempts=0;waitingForNetwork=false;playlistContext=i.getBooleanExtra("playlistContext",false);modeContext=i.getStringExtra("modeContext");if(modeContext==null)modeContext="";PlaybackModes.Value modes=new PlaybackModes(this).read(modeContext);shuffle=i.hasExtra("forceShuffle")?i.getBooleanExtra("forceShuffle",modes.shuffle):modes.shuffle;repeat=modes.repeat==1;repeatPlaylist=playlistContext&&modes.repeat==2;ArrayList<String> q=i.getStringArrayListExtra("queue");if(q!=null)queue=q;index=Math.max(0,queue.indexOf(i.getStringExtra("uri")));if(shuffle&&!wave&&queue.size()>1&&i.getBooleanExtra("randomStart",false))index=new Random().nextInt(queue.size());resetShuffleOrder();if(shuffle)ensureShuffleOrder();pendingPosition=0;load();}
  else if("NOTICE_LIKE".equals(a)){if(queue.isEmpty()&&!restore(false)){stopSelf();return START_NOT_STICKY;}likeFromNotice(i.getStringExtra("track"),i.getStringExtra("owner"),i.getBooleanExtra("liked",false));}
  else if("SYSTEM_RESTORE".equals(a)||"RESTORE".equals(a)||"RESTORE_PAUSED".equals(a)){PlaybackCheckpoint.Snapshot saved=PlaybackCheckpoint.read(this);boolean restart="SYSTEM_RESTORE".equals(a)&&saved!=null&&RestartPolicy.resume(saved.wanted,saved.suspended,getSharedPreferences("playback_settings",0).getBoolean("system_resume",true),saved.savedAt,System.currentTimeMillis());if(!restore("RESTORE".equals(a)||restart)){stopSelf();return START_NOT_STICKY;}}
  else{if(queue.isEmpty()&&!restore(false)){stopSelf();return START_NOT_STICKY;}if("STOP".equals(a))pause();else if("TOGGLE".equals(a))toggle();else if("NEXT".equals(a))next();else if("PREV".equals(a))previous();}
  return START_STICKY;
 }
 @Override public void onTaskRemoved(Intent rootIntent){checkpoint();super.onTaskRemoved(rootIntent);}
 private void releasePlayer(){if(equalizer!=null)equalizer.release();if(player!=null){player.release();player=null;}if(offlineOpen!=null){offlineOpen.close();offlineOpen=null;}}
 public void stopForLocalChange(){cancelSleepTimer();releaseFading();fadeInDur=0;fadeInStart=0;wave=false;waveEpoch++;waveBusy=false;waveWaiting=false;handler.removeCallbacks(waveRetry);intent.pause();checkpoint();stopped=true;finishListening(false);++generation;intent.wanted=false;loading=false;prepared=false;releaseLoadWakeLock();releasePlayer();current="";queue.clear();resetShuffleOrder();PlaybackCheckpoint.clear(this);if(session!=null){session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_STOPPED,0,0).build());session.setActive(false);}stopForeground(STOP_FOREGROUND_REMOVE);getSystemService(NotificationManager.class).cancel(7);sendBroadcast(new Intent(EVENT).setPackage(getPackageName()));stopSelf();}
 private void load(){load(true);}
 private void load(boolean play){
  if(queue.isEmpty())return;
  handler.removeCallbacks(listenTick);handler.post(listenTick);
  playbackOwner=PlaybackCheckpoint.owner(this);finishListening(false);
  current=queue.get(index);activeTrack=new Library(this).find(current);
  localEnded=false;if(LocalAudioStore.isLocal(current)&&activeTrack!=null)pendingPosition=activeTrack.savedPosition;
  error="";notice="";sourceDuration=0;prepared=false;loading=true;offlineUri="";offlineChecked=false;crossfadeTriggered=false;intent.wanted=play;
  int ticket=++generation;
  if(play)acquireLoadWakeLock();else releaseLoadWakeLock();
  int cfSec=crossfadeSeconds(this);
  if(play&&cfSec>0&&player!=null&&player.isPlaying()){
   handoffForFadeOut(Math.min(1100L,cfSec*1000L));
   fadeInDur=Math.min(1200L,cfSec*1000L);fadeInStart=0;
  }else if(fadingPlayer==null){fadeInDur=0;fadeInStart=0;}
  releasePlayer();checkpoint();publish();
  if(wave){waveRecent.add(current);while(waveRecent.size()>240)waveRecent.remove(waveRecent.iterator().next());refillWave();}
  final Library.Track track=activeTrack;
  if(track==null){error=L10n.t("Трек отсутствует в очереди","Track is missing from queue");fail();return;}
  listeningTaste=new TasteStore(this);tasteId=track.id();tasteDuration=track.duration;tasteEligible=!track.preview();lastTick=SystemClock.elapsedRealtime();

  if(OfflineStore.isOffline(current)){
   final String uri=current;offlineUri=uri;offlineExpected=OfflineQuality.expected(track);
   resolver.execute(()->openOfflineCopy(uri,ticket));
   return;
  }
  if(LocalAudioStore.isLocal(current)){
   final String selected=current;
   resolver.execute(()->{
    LocalAudioStore store=localAudioStore();LocalAudioStore.Entry entry=store.get(selected);
    LocalAudioStore.Access access=entry==null?LocalAudioStore.Access.MISSING:store.probe(entry);
    if(entry!=null&&access==LocalAudioStore.Access.MISSING)store.remove(selected);
    handler.post(()->{
     if(ticket!=generation)return;
     if(entry==null||access==LocalAudioStore.Access.MISSING){forgetLocal(selected);return;}
     if(access!=LocalAudioStore.Access.AVAILABLE){error=L10n.t("Файл временно недоступен или доступ отозван.","File is temporarily unavailable or access was revoked.");fail();return;}
     notice=L10n.t("На устройстве · Своё","On device · Local");
     try{prepare(entry.document,ticket,false,new DefaultDataSource.Factory(this),null);}catch(Exception e){localError(ticket);}
    });
   });
   return;
  }
  if(!track.cloud()){prepare(current,ticket,false,new DefaultDataSource.Factory(this),null);return;}

  resolver.execute(()->{
   try{
    Library.Track saved=new OfflineStore(this).bySource(track.id());
    if(saved!=null){
     final String uri=saved.uri;
     final long expected=Math.max(OfflineQuality.expected(track),OfflineQuality.expected(saved));
     OfflineStore.Open open=new OfflineStore(this).open(uri);
     handler.post(()->{
      if(ticket!=generation){open.close();return;}
      offlineUri=uri;offlineExpected=expected;offlineOpen=open;
      notice=open.drm?L10n.t("Офлайн · лицензия Widevine","Offline · Widevine license"):open.url.startsWith("file:")?L10n.t("На устройстве · оригинал","On device · original"):L10n.t("Офлайн · кэш потока SoundCloud","Offline · cached SoundCloud stream");
      try{prepare(open.url,ticket,open.hls,open.data,open.drm?DrmBridge.offline(open.keySetId):null);}catch(Exception e){error=DrmBridge.publicError(e);fail();}
     });
     return;
    }
   }catch(Exception ignored){}
   try{
    ScApi.Stream stream=playable(track);
    handler.post(()->{
     if(ticket!=generation)return;
     sourceDuration=stream.duration;tasteDuration=stream.duration;tasteEligible=!stream.preview;
     notice=stream.preview?stream.note:stream.drm()?L10n.t("Widevine · лицензия SoundCloud","Widevine · SoundCloud license"):L10n.t("Прямой поток SoundCloud","Direct SoundCloud stream");
     try{prepare(stream.url,ticket,stream.hls,OfflineStore.network(this),stream.drm()?DrmBridge.streaming(stream.licenseToken):null);}
     catch(Exception e){error=DrmBridge.publicError(e);fail();}
    });
   }catch(Exception e){
    handler.post(()->{
     if(ticket==generation){
      error=friendlyStreamError(e);
      if(!retryNetwork(e,ticket))fail();
     }
    });
   }
  });
 }
 private void openOfflineCopy(String uri,int ticket){
  try{
   OfflineStore.Open open=new OfflineStore(this).open(uri);
   handler.post(()->{
    if(ticket!=generation){open.close();return;}
    offlineOpen=open;
    notice=open.drm?L10n.t("Офлайн · лицензия Widevine","Offline · Widevine license"):open.url.startsWith("file:")?L10n.t("На устройстве · оригинал","On device · original"):L10n.t("Офлайн · кэш потока SoundCloud","Offline · cached SoundCloud stream");
    try{prepare(open.url,ticket,open.hls,open.data,open.drm?DrmBridge.offline(open.keySetId):null);}catch(Exception e){error=DrmBridge.publicError(e);fail();}
   });
  }catch(Exception e){
   handler.post(()->{if(ticket==generation){error=L10n.t("Офлайн-запись недоступна. Загрузите трек заново.","Offline copy unavailable. Download the track again.");fail();}});
  }
 }
 protected ScApi.Stream playable(Library.Track track)throws Exception{return new ScApi(this).playable(track);}
 protected LocalAudioStore localAudioStore(){return new LocalAudioStore(this);}
 protected void prepare(String uri,int ticket,boolean hls,androidx.media3.datasource.DataSource.Factory data,androidx.media3.exoplayer.drm.DefaultDrmSessionManager drm){if(ticket!=generation)return;
  DefaultMediaSourceFactory source=new DefaultMediaSourceFactory(data);if(drm!=null)source.setDrmSessionManagerProvider(item->drm);
  final AudioEqualizer.Processor eqProcessor=equalizer.createProcessor();androidx.media3.exoplayer.DefaultRenderersFactory renderers=new androidx.media3.exoplayer.DefaultRenderersFactory(this){@Override protected androidx.media3.exoplayer.audio.AudioSink buildAudioSink(Context c,boolean floating,boolean params){return new androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(c).setEnableFloatOutput(false).setAudioProcessors(new androidx.media3.common.audio.AudioProcessor[]{eqProcessor}).build();}};player=new ExoPlayer.Builder(this,renderers).setMediaSourceFactory(source).setLoadControl(PlaybackMemory.control()).build();player.setWakeMode(C.WAKE_MODE_NETWORK);player.setPlaybackSpeed(speed);
  player.setAudioAttributes(new androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),false);
  player.addListener(new Player.Listener(){
   @Override public void onPlaybackStateChanged(int state){if(ticket!=generation)return;
    if(state==Player.STATE_READY){if(!offlineChecked&&!offlineUri.isEmpty()&&player.getDuration()>0){offlineChecked=true;final long actual=player.getDuration(),expected=offlineExpected;final String copyUri=offlineUri;if(OfflineQuality.shortCopy(actual,expected))resolver.execute(()->{try{OfflineStore store=new OfflineStore(PlaybackService.this);store.observedDuration(copyUri,actual,expected);AutoDownloads.kick(PlaybackService.this);AutoDownloads.retry(PlaybackService.this);}catch(Exception ignored){}});}networkAttempts=0;waitingForNetwork=false;boolean initial=!prepared;prepared=true;loading=false;releaseLoadWakeLock();if(initial&&intent.canPlay())startIfFocused();else publish();checkpoint();}
    else if(state==Player.STATE_BUFFERING){loading=true;publish();}
    else if(state==Player.STATE_ENDED){handleTrackEnded();}
   }
   @Override public void onPlayerError(PlaybackException e){if(ticket!=generation)return;if(LocalAudioStore.isLocal(current)){localError(ticket);return;}error=friendlyPlayerError(e,drm!=null);handler.post(()->{if(ticket==generation&&!retryNetwork(e,ticket))fail();});}
   @Override public void onIsPlayingChanged(boolean value){if(ticket==generation)publish();}
  });
  player.setMediaItem(DrmBridge.item(uri,hls,drm!=null),pendingPosition);player.prepare();publish();
 }
 private boolean retryNetwork(Throwable error,int ticket){
  if(ticket!=generation||!intent.wanted||OfflineStore.isOffline(current))return false;Library.Track selected=activeTrack;if(selected==null||!selected.cloud())return false;
  boolean transientError=DownloadFault.of(error).retry;
  if(error instanceof PlaybackException){int code=((PlaybackException)error).errorCode;transientError=code==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED||code==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT||code==PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS||code==PlaybackException.ERROR_CODE_IO_UNSPECIFIED;}
  if(!transientError)return false;
  ScApi.clearStreamCache();
  if(networkAttempts>=6){pendingPosition=position();waitingForNetwork=true;prepared=false;loading=false;releaseLoadWakeLock();releasePlayer();this.error=L10n.t("Нет соединения. Ожидаем восстановления сети.","No connection. Waiting for network recovery.");publish();return true;}
  pendingPosition=position();networkAttempts++;waitingForNetwork=true;prepared=false;loading=true;acquireLoadWakeLock();releasePlayer();this.error="";notice=L10n.t("Восстанавливаем соединение · ","Reconnecting · ")+networkAttempts;publish();
  long delay=Math.min(32000,500L*(1L<<Math.min(6,networkAttempts-1)));
  handler.postDelayed(()->{if(ticket==generation&&waitingForNetwork&&intent.wanted){waitingForNetwork=false;load(true);}},delay);return true;
 }
 static String friendlyStreamError(Throwable e){
  if(e==null)return L10n.t("Не удалось получить поток. Проверьте сеть или доступ.","Could not fetch stream. Check network or access.");
  if(e instanceof ScApi.ApiError){
   int s=((ScApi.ApiError)e).status;
   if(s==401)return L10n.t("Сессия истекла (401). Обновите вход.","Session expired (401). Refresh sign-in.");
   if(s==403)return L10n.t("SoundCloud ограничил доступ к потоку (403).","SoundCloud denied stream access (403).");
   if(s==404||s==410)return L10n.t("Трек удалён или недоступен.","Track was removed or is unavailable.");
   if(s==429)return L10n.t("Слишком много запросов (429). Повторите позже.","Too many requests (429). Try again later.");
   if(s>=500)return L10n.t("Сервер SoundCloud недоступен (HTTP "+s+").","SoundCloud server unavailable (HTTP "+s+").");
   return "SoundCloud: HTTP "+s;
  }
  String code=DownloadFault.of(e).code;
  if("ACCESS".equals(code))return L10n.t("Недоступен в текущем регионе или аккаунте.","Unavailable in your current region or account.");
  if("DEVICE_DRM".equals(code))return L10n.t("Для полного трека нужен Widevine.","Full track requires Widevine.");
  if("NETWORK".equals(code))return L10n.t("Нет связи с SoundCloud. Проверьте сеть или VPN.","Cannot reach SoundCloud. Check network or VPN.");
  if("TLS".equals(code))return L10n.t("Ошибка защищённого соединения (TLS).","Secure connection (TLS) error.");
  String m=e==null||e.getMessage()==null?"":e.getMessage();
  if(m.contains("Widevine"))return L10n.t("Защищённый поток: нет совместимой лицензии Widevine.","Protected stream: no compatible Widevine license.");
  if("FORMAT".equals(code)||m.contains("неподдерживаемый адрес аудио")||m.contains("unsupported audio URL"))return L10n.t("Нет совместимого аудиопотока для этого трека.","No compatible audio stream for this track.");
  return L10n.t("Не удалось получить поток. Проверьте сеть или доступ.","Could not fetch stream. Check network or access.");
 }
 private static String friendlyPlayerError(PlaybackException e,boolean drm){
  if(drm)return DrmBridge.publicError(e);
  int code=e.errorCode;
  if(code==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED||code==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)return L10n.t("Нет соединения с сервером","Cannot connect to server");
  if(code==PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS||code==PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND)return L10n.t("Поток временно недоступен","Stream temporarily unavailable");
  return L10n.t("Не удалось воспроизвести трек","Could not play track");
 }
 public void networkAvailable(){ScApi.clearStreamCache();if(wave&&waveWaiting&&intent.wanted){waveRetryAfter=0;refillWave();}if(waitingForNetwork&&intent.wanted){waitingForNetwork=false;networkAttempts=0;load(true);}if(noticeArt==null&&!noticeArtPending){noticeArtKey="";requestNoticeArtwork(activeTrack);}}
 void forgetLocal(String uri){if(current.equals(uri)){stopForLocalChange();return;}int old=queue.indexOf(uri);if(old>=0){while(queue.remove(uri)){}index=Math.max(0,queue.indexOf(current));resetShuffleOrder();if(shuffle)ensureShuffleOrder();checkpoint();}}
 private void localError(int ticket){String selected=current;resolver.execute(()->{LocalAudioStore store=localAudioStore();LocalAudioStore.Entry entry=store.get(selected);LocalAudioStore.Access access=entry==null?LocalAudioStore.Access.MISSING:store.probe(entry);if(entry!=null&&access==LocalAudioStore.Access.MISSING)store.remove(selected);handler.post(()->{if(ticket!=generation)return;if(access==LocalAudioStore.Access.MISSING){forgetLocal(selected);return;}error=L10n.t("Не удалось прочитать локальный файл.","Could not read local file.");fail();});});}
 private void fail(){pendingPosition=position();tasteEligible=false;prepared=false;loading=false;intent.wanted=false;releaseLoadWakeLock();checkpoint();releasePlayer();if(error==null||error.isEmpty())error=L10n.t("Поток недоступен","Stream unavailable");publish();}
 public boolean isPlaying(){return intent.canPlay()&&(loading||prepared&&player!=null&&player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_ENDED);}
 public boolean isLoading(){return loading;}
 public int position(){return player==null?(int)Math.max(0,Math.min(Integer.MAX_VALUE,pendingPosition)):(int)Math.max(0,Math.min(Integer.MAX_VALUE,player.getCurrentPosition()));}
 public int duration(){long d=player==null?C.TIME_UNSET:player.getDuration();if(d==C.TIME_UNSET||d<=0){Library.Track t=activeTrack;d=sourceDuration>0?sourceDuration:t==null?0:t.duration;}return (int)Math.max(0,Math.min(Integer.MAX_VALUE,d));}
 public void toggle(){if(isPlaying())pause();else resume();}
 private void startIfFocused(){
  if(!intent.canPlay())return;promoteForeground();
  if(!focusHeld){int result=audio.requestAudioFocus(focus);focusHeld=result==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
   if(result==AudioManager.AUDIOFOCUS_REQUEST_DELAYED){intent.transientLoss();notice=L10n.t("Продолжим после освобождения аудио","Will resume when audio becomes available");checkpoint();publish();return;}
   if(!focusHeld){intent.pause();error=L10n.t("Аудио занято другим приложением. Нажмите ▶, чтобы продолжить.","Audio is used by another app. Tap ▶ to resume.");checkpoint();publish();return;}}
  if(prepared&&player!=null){error="";if(fadeInDur>0){player.setVolume(0.02f);fadeInStart=SystemClock.elapsedRealtime();handler.removeCallbacks(fadeTick);handler.post(fadeTick);}else player.setVolume(sleepVolume());player.play();}publish();
 }
 void handleTrackEnded(){
  loading=false;localEnded=LocalAudioStore.isLocal(current);
  if(localEnded)localAudioStore().position(current,0,duration());
  checkSleepTimer();
  if(stopped||!intent.wanted&&sleepUntilElapsed<=0&&!sleepEndTrack)return;
  if(sleepEndTrack){sleepEndTrack=false;pause();seek(0);publish();}
  else if(repeat){seek(0);resume();}
  else if(wave||index+1<queue.size()||shuffle||RepeatPolicy.wraps(playlistContext,repeatPlaylist))advance(false);
  else{pause();seek(0);}
 }
 public void resume(){if(waveWaiting){intent.play();waveRetryAfter=0;if(index+1<queue.size()){waveWaiting=false;advance(false);}else refillWave();return;}localEnded=false;handler.removeCallbacks(listenTick);handler.post(listenTick);if(intent.suspended){intent.suspended=false;focusHeld=false;}intent.play();if(!prepared&&!loading){if(!error.isEmpty())ScApi.clearStreamCache();if(!queue.isEmpty())load();return;}startIfFocused();checkpoint();}
 public void pause(){handler.removeCallbacks(listenTick);handler.removeCallbacks(fadeTick);releaseFading();fadeInDur=0;fadeInStart=0;if(waitingForNetwork){waitingForNetwork=false;loading=false;}intent.pause();releaseLoadWakeLock();if(player!=null)player.pause();if(audio!=null&&focus!=null)audio.abandonAudioFocusRequest(focus);focusHeld=false;checkpoint();publish();}
 private void likeFromNotice(String id,String owner,boolean liked){
  if(noticeBusy)return;if(id==null||!id.matches("[0-9]{1,20}")||owner==null||owner.isEmpty()||!owner.equals(PlaybackCheckpoint.owner(this))||activeTrack==null||!id.equals(activeTrack.id())||Session.get(this).isEmpty()){error=L10n.t("Лайк не отправлен. Откройте приложение.","Like not sent. Open the app.");publish();return;}
  noticeBusy=true;noticeWriter=new BrowserAccountWriter(getApplicationContext(),new AccountWriter.Callback(){
   private void done(){noticeBusy=false;if(noticeWriter!=null){noticeWriter.close();noticeWriter=null;}}
   public void complete(Intent result){if(stopped){done();return;}if(!owner.equals(result.getStringExtra("owner"))||!owner.equals(PlaybackCheckpoint.owner(PlaybackService.this))||!id.equals(result.getStringExtra("track"))){done();error=L10n.t("Аккаунт изменился. Лайк не подтверждён.","Account changed. Like not confirmed.");publish();return;}new WaveCatalog(PlaybackService.this).liked(id,liked);Library lib=new Library(PlaybackService.this);for(Library.Track t:lib.tracks)if(id.equals(t.id()))t.liked=liked;lib.save();new OfflineStore(PlaybackService.this).updateLiked(id,liked);LikeCache.confirmed(PlaybackService.this,owner,id,liked,lib.find("sc:"+id));likeConfirmed(owner,id,liked);sendBroadcast(new Intent(NotificationLikeService.EVENT).setPackage(getPackageName()).putExtra("owner",owner).putExtra("track",id).putExtra("liked",liked));done();}
   public void failed(int status,String reason,boolean verification){done();if(stopped)return;error=verification?L10n.t("SoundCloud требует проверку. Откройте приложение и нажмите ♡.","SoundCloud requires verification. Open the app and tap ♡."):L10n.t("Лайк не подтверждён"+(status>0?" (HTTP "+status+")":"")+". Откройте приложение.","Like not confirmed"+(status>0?" (HTTP "+status+")":"")+". Open the app.");publish();}
  });try{if(!noticeWriter.submit(liked?"LIKE":"UNLIKE",id,"","")){noticeWriter.close();noticeWriter=null;noticeBusy=false;error=L10n.t("Лайк не отправлен.","Like not sent.");publish();}}catch(RuntimeException e){if(noticeWriter!=null)noticeWriter.close();noticeWriter=null;noticeBusy=false;error=L10n.t("Лайк не отправлен.","Like not sent.");publish();}
 }
 void likeConfirmed(String owner,String id,boolean liked){if(playbackOwner.equals(owner)&&activeTrack!=null&&id.equals(activeTrack.id())){activeTrack.liked=liked;publish();}}
 public void cycleRepeat(){int mode=RepeatPolicy.next(repeat?1:repeatPlaylist?2:0,playlistContext);repeat=mode==1;repeatPlaylist=mode==2;checkpoint();publish();}
 public boolean canNext(){return QueueNavigation.next(queue,index,shuffle,RepeatPolicy.wraps(playlistContext,repeatPlaylist),wave);}
 public boolean canPrevious(){return QueueNavigation.previous(queue,index,shuffle,RepeatPolicy.wraps(playlistContext,repeatPlaylist));}
 public void next(){if(!canNext())return;networkAttempts=0;waitingForNetwork=false;advance(true);}
 private void advance(boolean manual){
  if(queue.isEmpty())return;
  if(wave&&index+1>=queue.size()){waveWaiting=true;loading=true;intent.play();notice=L10n.t("Продолжаем вашу волну…","Continuing your wave…");refillWave();publish();return;}
  checkpoint();pendingPosition=0;finishListening(manual);
  if(!wave&&shuffle&&queue.size()>1){
   ensureShuffleOrder();
   shufflePos=(shufflePos+1)%shuffleOrder.size();
   index=shuffleOrder.get(shufflePos);
  }else{
   index=(index+1)%queue.size();
  }
  load();
 }
 public void previous(){if(!canPrevious())return;if(position()>3000){seek(0);return;}skipPrevious();}
 public void skipPrevious(){
  if(!canPrevious())return;
  networkAttempts=0;waitingForNetwork=false;
  if(queue.isEmpty())return;
  checkpoint();pendingPosition=0;finishListening(true);
  if(!wave&&shuffle&&queue.size()>1){
   ensureShuffleOrder();
   shufflePos=(shufflePos+shuffleOrder.size()-1)%shuffleOrder.size();
   index=shuffleOrder.get(shufflePos);
  }else{
   index=(index+queue.size()-1)%queue.size();
  }
  load();
 }
 public void seek(int p){if(p>0)localEnded=false;if(player!=null&&prepared){player.seekTo(p);pendingPosition=Math.max(0,p);checkpoint();publish();}}
 private Notification notification(){return PlaybackNotice.playing(this,activeTrack,isPlaying(),intent.wanted,loading,error,session==null?null:session.getSessionToken(),noticeArt);}
 private void publish(){if(stopped||session==null)return;Library.Track t=activeTrack;requestNoticeArtwork(t);if(t!=null)session.setMetadata(PlaybackNotice.metadata(t,duration(),noticeArt));session.setPlaybackState(PlaybackNotice.state(t,isPlaying(),loading,intent.wanted,position(),speed));getSystemService(NotificationManager.class).notify(7,notification());sendBroadcast(new Intent(EVENT).setPackage(getPackageName()));}
 @Override public void onDestroy(){cancelSleepAlarm();sleepUntilElapsed=0;sleepEndTrack=false;releaseFading();if(noticeWriter!=null){noticeWriter.close();noticeWriter=null;}noticeBusy=false;checkpoint();stopped=true;waveEpoch++;waveWorker.shutdownNow();noticeArtworkWorker.shutdownNow();finishListening(false);generation++;resolver.shutdownNow();handler.removeCallbacksAndMessages(null);releaseLoadWakeLock();releasePlayer();if(session!=null)session.release();audio.abandonAudioFocusRequest(focus);try{unregisterReceiver(noisy);}catch(RuntimeException ignored){}try{unregisterReceiver(sleepAlarmReceiver);}catch(RuntimeException ignored){}instance=null;stopForeground(STOP_FOREGROUND_REMOVE);getSystemService(NotificationManager.class).cancel(7);sendBroadcast(new Intent(EVENT).setPackage(getPackageName()));super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}

 /** A bounded moving window, not a finite playlist. Independent of the Activity lifecycle. */
 protected ScApi.Page waveBatch(String owner,Set<String> excluded,java.util.function.BooleanSupplier cancelled)throws Exception{String mode=getSharedPreferences("recommendation_settings",0).getString(owner+":mode","mix");return new RecommendationEngine(this).generate(owner,mode,excluded,true,cancelled);}
 private void refillWave(){
  if(!wave||stopped||waveBusy||queue.size()-index-1>5)return;
  if(SystemClock.elapsedRealtime()<waveRetryAfter){scheduleWaveRetry();return;}
  waveBusy=true;final int epoch=waveEpoch;final String owner=playbackOwner;final HashSet<String> strict=new HashSet<>(queue);final HashSet<String> excluded=new HashSet<>(strict);excluded.addAll(waveRecent);
  waveWorker.execute(()->{try{java.util.function.BooleanSupplier cancelled=()->epoch!=waveEpoch||Thread.currentThread().isInterrupted()||!owner.equals(PlaybackCheckpoint.owner(this));ScApi.Page initial=waveBatch(owner,excluded,cancelled);final ScApi.Page batch=initial.tracks.isEmpty()&&excluded.size()>strict.size()&&!cancelled.getAsBoolean()?waveBatch(owner,strict,cancelled):initial;handler.post(()->{if(epoch!=waveEpoch||!wave||stopped||!owner.equals(PlaybackCheckpoint.owner(this)))return;waveBusy=false;ArrayList<Library.Track> fresh=new ArrayList<>();HashSet<String> present=new HashSet<>(queue);int added=0;for(Library.Track t:batch.tracks)if(t.cloud()&&!t.preview()&&!strict.contains(t.uri)&&present.add(t.uri)){fresh.add(t);queue.add(t.uri);if(++added==30)break;}
   int remove=Math.max(0,index-10);queue.subList(0,remove).clear();index-=remove;
   new WaveCatalog(this).put(fresh);checkpoint();
   if(added==0){waveRetryAfter=SystemClock.elapsedRealtime()+60000;notice=L10n.t("Нет новых доступных треков · повторим проверку","No new available tracks · will check again");scheduleWaveRetry();publish();return;}
   waveRetryAfter=0;if(waveWaiting&&intent.wanted){waveWaiting=false;advance(false);}else publish();
  });}catch(Exception failure){handler.post(()->{if(epoch!=waveEpoch||!wave||stopped)return;waveBusy=false;waveRetryAfter=SystemClock.elapsedRealtime()+60000;notice=L10n.t("Волна ждёт соединения · продолжим автоматически","Wave waiting for connection · will resume automatically");scheduleWaveRetry();publish();});}});
 }
 private void scheduleWaveRetry(){handler.removeCallbacks(waveRetry);if(intent.wanted)handler.postDelayed(waveRetry,Math.max(1000,waveRetryAfter-SystemClock.elapsedRealtime()));}
}
