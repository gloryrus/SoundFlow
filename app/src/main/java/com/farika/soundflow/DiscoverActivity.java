package com.farika.soundflow;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

/** Public search, playlist, and artist pages with synchronized mini and full playback controls. */
public class DiscoverActivity extends FlowActivity {
 private final Handler main=new Handler(Looper.getMainLooper());
 private final ExecutorService io=Executors.newFixedThreadPool(2);
 private final ArrayList<Library.Track> tracks=new ArrayList<>();
 private final ArrayList<JSONObject> entries=new ArrayList<>();
 private String mode,value,title,coverUrl="",tab="tracks",next="",sourceTab="search";
 private int generation;
 private boolean loading,registered;
 private LinearLayout root,buttons,nav;
 private ImageView heroArt;
 private TextView heroMeta;
 private TrackSwipeLayout mini;
 private ImageView miniCover;
 private TextView miniTitle,miniArtist,miniPlay,miniPrev,miniNext,status,more;
 private ProgressBar miniProgress;
 private EditText search;
 private HoldRecyclerView list;
 private DiscoverAdapter adapter;
 private QuickReturnHeader quickReturn;
 private ScApi api;
 private ArtworkLoader artwork;
 private Library lib;
 private String displayedTrack="",playerArtUri="";
 private int trackMotionDirection=1;
 private Dialog playerDialog;
 private View playerBackground;
 private android.animation.ValueAnimator paletteAnimator;
 private int paletteColor;
 private ImageView playerCover;
 private View playerFallback;
 private TextView playerTitle,playerArtist,playerPlay,playerTime,playerTotal,playerShuffle,playerRepeat,playerPrev,playerNext,playerSpeed,playerSleep;
 private Boolean playerSleepStyled;
 private SeekBar progress;
 private boolean dragging;
 private final Runnable ticker=new Runnable(){public void run(){updatePlayback();main.postDelayed(this,700);}};
 private final BroadcastReceiver stateReceiver=new BroadcastReceiver(){
  @Override public void onReceive(Context c,Intent i){
   updatePlayback();
   if(adapter!=null)adapter.notifyDataSetChanged();
  }
 };

 private int d(int n){return SoundFlowUi.dp(this,n);}
 private TextView text(String s,int size,boolean bold){return SoundFlowUi.text(this,s,size,bold?SoundFlowUi.TEXT:SoundFlowUi.MUTED,bold);}
 private TextView button(String s,boolean primary,Runnable r){return SoundFlowUi.button(this,s,primary,r);}
 private TextView icon(String value,String label,int color,Runnable r){
  TextView b=SoundFlowUi.text(this,value,22,color,false);
  b.setGravity(Gravity.CENTER);
  b.setContentDescription(label);
  int ripple=(SoundFlowUi.ACCENT&0x00ffffff)|0x26000000;
  b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple),null,SoundFlowUi.shape(this,0xffffffff,20)));
  b.setOnClickListener(v->r.run());
  b.setMinHeight(d(44));
  b.setMinWidth(d(44));
  Motion.press(b);
  return b;
 }

 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  mode=getIntent().getStringExtra("mode");
  value=getIntent().getStringExtra("value");
  title=getIntent().getStringExtra("title");
  coverUrl=getIntent().getStringExtra("artwork");
  sourceTab=getIntent().getStringExtra("source_tab");
  if(mode==null)mode="people";
  if(value==null)value="";
  if(title==null)title="";
  if(coverUrl==null)coverUrl="";
  if(sourceTab==null||sourceTab.isEmpty())sourceTab="search";
  api=createApi();
  lib=new Library(this);
  final Context imgCtx=getApplicationContext();
  artwork=new ArtworkLoader((url,edge)->{
   Bitmap offline=OfflineArt.read(imgCtx,url,edge);
   return offline!=null?offline:ArtworkDisk.read(imgCtx,url,edge,()->api.artwork(url,edge));
  });
  draw();
 }

 protected ScApi createApi(){return new ScApi(this);}
 private boolean searching(){return mode.equals("people")||mode.equals("searchPlaylists");}
 private boolean isTracks(){return mode.equals("playlist")||mode.equals("artist")&&tab.equals("tracks");}

 @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
 @Override protected void onStart(){
  super.onStart();
  if(artwork!=null)artwork.resume();
  lib=new Library(this);
  IntentFilter f=new IntentFilter(PlaybackService.EVENT);
  f.addAction(LocalAudioStore.EVENT);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(stateReceiver,f,Context.RECEIVER_NOT_EXPORTED);
  else registerReceiver(stateReceiver,f,getPackageName()+".INTERNAL",null);
  registered=true;
  main.post(ticker);
  updatePlayback();
  if(adapter!=null)adapter.notifyDataSetChanged();
 }

 @Override protected void onStop(){
  if(artwork!=null)artwork.suspend();
  main.removeCallbacks(ticker);
  if(registered){unregisterReceiver(stateReceiver);registered=false;}
  super.onStop();
 }

 private void draw(){
  root=SoundFlowUi.column(this);
  root.setBackgroundColor(SoundFlowUi.BG);
  if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{
   android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   v.setPadding(x.left,x.top,x.right,x.bottom);
   return i;
  });
  setContentView(root);

  LinearLayout bar=new LinearLayout(this);
  bar.setGravity(Gravity.CENTER_VERTICAL);
  bar.setPadding(d(16),d(10),d(16),d(8));
  bar.addView(SoundFlowUi.backButton(this,this::finish),new LinearLayout.LayoutParams(d(44),d(44)));
  String barTitle=searching()?L10n.t("Поиск","Search"):mode.equals("artist")?L10n.t("Исполнитель","Artist"):L10n.t("Плейлист","Playlist");
  TextView head=text(barTitle,20,true);
  head.setPadding(d(14),0,0,0);
  head.setMaxLines(1);
  head.setEllipsize(TextUtils.TruncateAt.END);
  bar.addView(head,new LinearLayout.LayoutParams(0,-2,1));
  root.addView(bar);

  LinearLayout subHeader=SoundFlowUi.column(this);
  subHeader.setBackgroundColor(SoundFlowUi.BG);

  if(!searching()){
   buildHeroCard(subHeader);
  }

  if(searching()){
   LinearLayout pill=new LinearLayout(this);
   pill.setGravity(Gravity.CENTER_VERTICAL);
   pill.setPadding(d(16),0,d(10),0);
   pill.setBackground(SoundFlowUi.surfaceCard(this,26));
   TextView mag=SoundFlowUi.text(this,"⌕",20,SoundFlowUi.MUTED,false);
   pill.addView(mag,new LinearLayout.LayoutParams(d(28),d(28)));
   search=new EditText(this);
   search.setSingleLine(true);
   search.setTextSize(16);
   search.setTextColor(SoundFlowUi.TEXT);
   search.setHintTextColor(SoundFlowUi.MUTED);
   search.setHint(L10n.t("Поиск","Search"));
   search.setText(value);
   search.setBackground(null);
   search.setPadding(d(10),0,d(8),0);
   pill.addView(search,new LinearLayout.LayoutParams(0,-1,1));
   final TextView clear=icon("×",L10n.t("Очистить поиск","Clear search"),SoundFlowUi.MUTED,()->search.setText(""));
   clear.setTextSize(20);
   clear.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE);
   pill.addView(clear,new LinearLayout.LayoutParams(d(36),d(36)));
   LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,d(52));
   sp.setMargins(d(16),d(4),d(16),d(10));
   subHeader.addView(pill,sp);
   search.addTextChangedListener(new TextWatcher(){
    Runnable pending;
    public void beforeTextChanged(CharSequence s,int a,int c,int f){}
    public void afterTextChanged(Editable e){}
    public void onTextChanged(CharSequence s,int a,int before,int count){
     value=s.toString();
     clear.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE);
     generation++;
     if(pending!=null)main.removeCallbacks(pending);
     pending=()->load(false);
     main.postDelayed(pending,320);
    }
   });
  }

  if(searching()||mode.equals("artist")){
   buttons=new LinearLayout(this);
   buttons.setPadding(d(16),0,d(16),d(8));
   subHeader.addView(buttons);
   tabs();
  }

  status=text("",14,false);
  status.setPadding(d(20),d(4),d(20),d(6));
  status.setVisibility(View.GONE);
  subHeader.addView(status);

  FrameLayout content=new FrameLayout(this);
  content.setClipChildren(true);
  list=new HoldRecyclerView(this);
  list.setGapDp(8);
  list.setPadding(d(16),d(4),d(16),d(10));
  list.setBackgroundColor(SoundFlowUi.BG);
  adapter=new DiscoverAdapter();
  list.setAdapter(adapter);
  content.addView(list,new FrameLayout.LayoutParams(-1,-1));
  content.addView(subHeader,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
  quickReturn=new QuickReturnHeader(subHeader,list,d(16),d(4),d(16),d(10));
  root.addView(content,new LinearLayout.LayoutParams(-1,0,1));

  more=button(L10n.t("Загрузить ещё","Load more"),false,()->load(true));
  more.setVisibility(View.GONE);

  buildMiniPlayer();
  buildBottomNav();

  list.addOnScrollListener(new RecyclerView.OnScrollListener(){
   @Override public void onScrolled(RecyclerView rv,int dx,int dy){
    int total=adapter.getItemCount();
    int last=list.lastVisiblePosition();
    if(!loading&&total>0&&!next.isEmpty()&&last>=total-4)load(true);
   }
  });
  list.setOnItemLongClickListener((v,p)->{
   if(!isTracks()||p<0||p>=tracks.size())return false;
   Library.Track t=tracks.get(p);
   JSONObject u=t.remote==null?null:t.remote.optJSONObject("user");
   if(u==null||!u.optString("id").matches("[0-9]{1,20}"))return false;
   open("artist",u.optString("id"),t.artist,u.optString("avatar_url",""));
   return true;
  });

  load(false);
  updatePlayback();
 }

 private void onItemClicked(int p){
  if(p<0)return;
  if(isTracks()){
   if(p>=tracks.size())return;
   playTrack(tracks.get(p),false);
  }else{
   if(p>=entries.size())return;
   JSONObject j=entries.get(p);
   if(mode.equals("people"))open("artist",j.optString("id"),j.optString("username"),j.optString("avatar_url",""));
   else open("playlist",j.optString("id"),j.optString("title"),j.optString("artwork_url",""));
  }
 }

 private void buildHeroCard(LinearLayout target){
  boolean artist=mode.equals("artist");
  LinearLayout card=SoundFlowUi.column(this);
  card.setPadding(d(16),d(14),d(16),d(14));
  card.setBackground(SoundFlowUi.hero(this));

  LinearLayout top=new LinearLayout(this);
  top.setGravity(Gravity.CENTER_VERTICAL);
  FrameLayout cover=new FrameLayout(this);
  cover.setBackground(SoundFlowUi.shape(this,SoundFlowUi.RAISED,artist?34:16));
  cover.setClipToOutline(true);
  TextView emblem=SoundFlowUi.text(this,artist?"●":"♫",28,SoundFlowUi.ACCENT,true);
  emblem.setGravity(Gravity.CENTER);
  cover.addView(emblem,new FrameLayout.LayoutParams(-1,-1));
  heroArt=new ImageView(this);
  heroArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
  cover.addView(heroArt,new FrameLayout.LayoutParams(-1,-1));
  if(!coverUrl.isEmpty()&&artwork!=null)artwork.bind(heroArt,coverUrl,Math.max(128,d(68)));
  top.addView(cover,new LinearLayout.LayoutParams(d(68),d(68)));

  LinearLayout info=SoundFlowUi.column(this);
  info.setPadding(d(14),0,0,0);
  TextView name=SoundFlowUi.text(this,title.isEmpty()?(artist?L10n.t("Исполнитель","Artist"):L10n.t("Плейлист","Playlist")):title,19,SoundFlowUi.TEXT,true);
  name.setMaxLines(2);
  name.setEllipsize(TextUtils.TruncateAt.END);
  info.addView(name);
  SoundFlowUi.gap(info,4);
  heroMeta=SoundFlowUi.text(this,artist?L10n.t("Исполнитель · SoundCloud","Artist · SoundCloud"):L10n.t("Плейлист · SoundCloud","Playlist · SoundCloud"),13,SoundFlowUi.MUTED,false);
  heroMeta.setMaxLines(1);
  heroMeta.setEllipsize(TextUtils.TruncateAt.END);
  info.addView(heroMeta);
  top.addView(info,new LinearLayout.LayoutParams(0,-2,1));
  card.addView(top);

  SoundFlowUi.gap(card,12);
  LinearLayout actions=new LinearLayout(this);
  actions.setGravity(Gravity.CENTER_VERTICAL);
  TextView playBtn=SoundFlowUi.chip(this,L10n.t("▶  Слушать","▶  Play"),true,()->playCollection(false));
  LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(0,d(42),1);
  pp.rightMargin=d(8);
  actions.addView(playBtn,pp);
  TextView shufBtn=SoundFlowUi.chip(this,L10n.t("⤨  Перемешать","⤨  Shuffle"),false,()->playCollection(true));
  actions.addView(shufBtn,new LinearLayout.LayoutParams(0,d(42),1));
  card.addView(actions);

  LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);
  cp.setMargins(d(16),0,d(16),d(10));
  target.addView(card,cp);
 }

 private void playCollection(boolean shuffled){
  if(tracks.isEmpty())return;
  Library.Track first=tracks.get(0);
  for(Library.Track t:tracks){if(!t.preview()&&!t.blocked()){first=t;break;}}
  playTrack(first,shuffled);
 }

 private void playTrack(Library.Track t,boolean forceShuffle){
  if(t==null)return;
  ArrayList<String> q=new ArrayList<>(tracks.size());
  for(Library.Track x:tracks){lib.upsert(x);q.add(x.uri);}
  lib.save();
  Intent playIntent=new Intent(this,PlaybackService.class)
   .setAction("PLAY")
   .putExtra("uri",t.uri)
   .putStringArrayListExtra("queue",q)
   .putExtra("modeContext",mode+":"+value+":"+tab)
   .putExtra("playlistContext",true)
   .putExtra("wave",false);
  if(forceShuffle){
   playIntent.putExtra("forceShuffle",true).putExtra("randomStart",true);
  }
  startForegroundService(playIntent);
  status.setText("");
  status.setVisibility(View.GONE);
  showPendingMini(t);
 }

 private void showPendingMini(Library.Track t){
  if(mini==null||t==null)return;
  mini.setVisibility(View.VISIBLE);
  miniTitle.setText(t.title);
  miniArtist.setText(L10n.t("Подготовка…","Preparing…"));
  miniPlay.setText("Ⅱ");
  if(artwork!=null)artwork.bind(miniCover,t.artwork(),Math.max(64,d(48)));
  if(adapter!=null)adapter.notifyDataSetChanged();
 }

 private void buildMiniPlayer(){
  mini=new TrackSwipeLayout(this,this::onTrackSwipe);
  mini.setVerticalDrag(-1,new TrackSwipeLayout.VerticalDragListener(){
   public void onStart(){if(playerDialog==null||!playerDialog.isShowing())openPlayer(true);}
   public void onDrag(float offset){if(playerDialog!=null&&playerDialog.isShowing())Motion.playerDragUp(playerDialog,mini,offset);}
   public void onEnd(float offset,float vel,boolean cancelled){if(playerDialog!=null&&playerDialog.isShowing())Motion.playerFinishDragUp(playerDialog,mini,offset,vel,cancelled);else{Motion.resetMini(mini,true);if(!cancelled&&offset>d(64))openPlayer(false);}}
  });
  mini.setOrientation(LinearLayout.VERTICAL);
  mini.setOnClickListener(v->openPlayer());
  mini.setBackground(SoundFlowUi.surfaceCard(this,22));
  mini.setClipToOutline(true);

  LinearLayout row=new LinearLayout(this);
  row.setOrientation(LinearLayout.HORIZONTAL);
  row.setGravity(Gravity.CENTER_VERTICAL);
  row.setPadding(d(12),d(10),d(8),d(8));

  FrameLayout smallArt=new FrameLayout(this);
  smallArt.setBackground(SoundFlowUi.shape(this,SoundFlowUi.RAISED,12));
  smallArt.setClipToOutline(true);
  TextView fallback=SoundFlowUi.text(this,"♫",20,SoundFlowUi.ACCENT,true);
  fallback.setGravity(Gravity.CENTER);
  smallArt.addView(fallback,new FrameLayout.LayoutParams(-1,-1));
  miniCover=new ImageView(this);
  miniCover.setScaleType(ImageView.ScaleType.CENTER_CROP);
  smallArt.addView(miniCover,new FrameLayout.LayoutParams(-1,-1));
  row.addView(smallArt,new LinearLayout.LayoutParams(d(46),d(46)));

  LinearLayout labels=SoundFlowUi.column(this);
  labels.setPadding(d(12),0,d(6),0);
  miniTitle=SoundFlowUi.text(this,L10n.t("Выберите трек","Select a track"),15,SoundFlowUi.TEXT,true);
  miniTitle.setMaxLines(1);
  miniTitle.setEllipsize(TextUtils.TruncateAt.END);
  miniArtist=SoundFlowUi.text(this,L10n.t("Выберите музыку","Choose music"),13,SoundFlowUi.MUTED,false);
  miniArtist.setMaxLines(1);
  miniArtist.setEllipsize(TextUtils.TruncateAt.END);
  labels.addView(miniTitle);
  labels.addView(miniArtist);
  row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));

  miniPrev=icon("❮",L10n.t("Предыдущий трек","Previous track"),SoundFlowUi.TEXT,()->onTrackSwipe(TrackSwipe.PREVIOUS));
  row.addView(miniPrev,new LinearLayout.LayoutParams(d(38),d(44)));

  miniPlay=SoundFlowUi.text(this,"▶",18,SoundFlowUi.light?0xffffffff:0xff0b172a,true);
  miniPlay.setGravity(Gravity.CENTER);
  miniPlay.setContentDescription(L10n.t("Играть или приостановить","Play or pause"));
  miniPlay.setBackground(SoundFlowUi.shape(this,SoundFlowUi.ACCENT,20));
  miniPlay.setOnClickListener(v->{
   Motion.pulse(miniPlay);
   PlaybackService s=PlaybackService.instance;
   if(s!=null)s.toggle();
   else if(PlaybackCheckpoint.read(this)!=null)startForegroundService(new Intent(this,PlaybackService.class).setAction("RESTORE"));
  });
  Motion.press(miniPlay);
  LinearLayout.LayoutParams playLp=new LinearLayout.LayoutParams(d(40),d(40));
  playLp.setMargins(d(2),0,d(2),0);
  row.addView(miniPlay,playLp);

  miniNext=icon("❯",L10n.t("Следующий трек","Next track"),SoundFlowUi.TEXT,()->onTrackSwipe(TrackSwipe.NEXT));
  row.addView(miniNext,new LinearLayout.LayoutParams(d(38),d(44)));
  mini.addView(row,new LinearLayout.LayoutParams(-1,-2));

  miniProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  miniProgress.setMax(1000);
  miniProgress.setProgress(0);
  miniProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.ACCENT));
  miniProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.RAISED));
  mini.addView(miniProgress,new LinearLayout.LayoutParams(-1,d(2)));

  LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-1,-2);
  mp.setMargins(d(12),d(4),d(12),d(6));
  mini.setVisibility(View.GONE);
  root.addView(mini,mp);
 }

 private void buildBottomNav(){
  nav=new LinearLayout(this);
  nav.setOrientation(LinearLayout.HORIZONTAL);
  nav.setGravity(Gravity.CENTER_VERTICAL);
  nav.setPadding(d(8),d(6),d(8),d(6));
  nav.setBackgroundColor(SoundFlowUi.SURFACE);
  nav.setTag("bottom_nav");
  String[] ids={"home","search","own","library"};
  String[] names={L10n.t("Для вас","For you"),L10n.t("Поиск","Search"),L10n.t("Своё","Local"),L10n.t("Медиатека","Library")};
  String[] symbols={"⌂","⌕","▣","♫"};
  for(int n=0;n<ids.length;n++){
   final String id=ids[n];
   boolean active=sourceTab.equals(id);
   LinearLayout tabView=SoundFlowUi.column(this);
   tabView.setGravity(Gravity.CENTER);
   tabView.setPadding(d(4),d(4),d(4),d(4));
   tabView.setTag("nav_"+id);
   TextView sym=SoundFlowUi.text(this,symbols[n],22,active?SoundFlowUi.ACCENT:SoundFlowUi.MUTED,active);
   sym.setGravity(Gravity.CENTER);
   if(active)sym.setBackground(SoundFlowUi.shape(this,SoundFlowUi.TONAL,16));
   TextView label=SoundFlowUi.text(this,names[n],12,active?SoundFlowUi.ACCENT:SoundFlowUi.MUTED,active);
   label.setGravity(Gravity.CENTER);
   label.setPadding(0,d(3),0,0);
   tabView.addView(sym,new LinearLayout.LayoutParams(d(64),d(32)));
   tabView.addView(label);
   tabView.setOnClickListener(v->{
    Intent back=new Intent(this,MainActivity.class)
     .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)
     .putExtra("open_tab",id);
    startActivity(back);
    finish();
   });
   Motion.press(tabView);
   nav.addView(tabView,new LinearLayout.LayoutParams(0,d(64),1));
  }
  root.addView(nav,new LinearLayout.LayoutParams(-1,d(72)));
 }

 private void onTrackSwipe(int direction){
  trackMotionDirection=direction==TrackSwipe.PREVIOUS?-1:1;
  PlaybackService ps=PlaybackService.instance;
  if(ps==null){
   if(PlaybackCheckpoint.read(this)!=null)startForegroundService(new Intent(this,PlaybackService.class).setAction(direction==TrackSwipe.PREVIOUS?"PREV":"NEXT"));
   return;
  }
  if(direction==TrackSwipe.NEXT)ps.next();
  else if(direction==TrackSwipe.PREVIOUS)ps.skipPrevious();
  updatePlayback();
 }

 private Library.Track resolveTrack(String uri){
  if(uri==null||uri.isEmpty())return null;
  for(Library.Track tr:tracks)if(uri.equals(tr.uri))return tr;
  return lib.find(uri);
 }

 private void updatePlayback(){
  PlaybackService s=PlaybackService.instance;
  PlaybackCheckpoint.Snapshot saved=s==null?PlaybackCheckpoint.read(this):null;
  String uri=s!=null?s.current:(saved==null?"":saved.current());
  Library.Track t=resolveTrack(uri);
  if(mini==null)return;
  if(t==null){mini.setVisibility(View.GONE);return;}
  mini.setVisibility(View.VISIBLE);

  boolean prev=s==null?saved!=null:s.canPrevious();
  boolean nextOk=s==null?saved!=null:s.canNext();
  if(miniPrev!=null){miniPrev.setEnabled(prev);miniPrev.setAlpha(prev?1f:.3f);}
  if(miniNext!=null){miniNext.setEnabled(nextOk);miniNext.setAlpha(nextOk?1f:.3f);}

  String display=t.uri;
  if(!display.equals(displayedTrack)){
   if(!displayedTrack.isEmpty()&&!display.isEmpty()){
    Motion.trackChange(mini,trackMotionDirection);
    Motion.trackChange(playerCover,trackMotionDirection);
    Motion.trackChange(playerTitle,trackMotionDirection);
    trackMotionDirection=1;
   }
   displayedTrack=display;
   if(adapter!=null)adapter.notifyDataSetChanged();
  }
  if(miniCover!=null){
   String art=t.artwork();
   if(!art.equals(miniCover.getTag())&&artwork!=null)artwork.bind(miniCover,art,Math.max(64,d(48)));
  }
  if(!t.title.equals(miniTitle.getText().toString()))miniTitle.setText(t.title);
  String sub=s==null?L10n.t("Продолжить · ","Resume · ")+Library.time(saved==null?0:saved.position):!s.error.isEmpty()?s.error:s.isLoading()?L10n.t("Подготовка…","Preparing…"):t.artist;
  if(!sub.equals(miniArtist.getText().toString()))miniArtist.setText(sub);
  String playSym=s!=null&&s.isPlaying()?"Ⅱ":"▶";
  if(!playSym.equals(miniPlay.getText().toString()))miniPlay.setText(playSym);
  if(miniProgress!=null){
   int dur=s==null?1:Math.max(1,s.duration());
   int pos=s==null?0:Math.max(0,s.position());
   miniProgress.setProgress((int)Math.min(1000L,pos*1000L/dur));
  }

  if(playerDialog!=null&&playerDialog.isShowing()){
   if(s==null){playerDialog.dismiss();return;}
   if(!t.uri.equals(playerArtUri)){
    playerArtUri=t.uri;
    playerFallback.setVisibility(t.artwork().isEmpty()?View.VISIBLE:View.GONE);
    resetPlayerBackground();
    if(artwork!=null)artwork.bind(playerCover,t.artwork(),768);
   }
   if(!t.title.equals(playerTitle.getText().toString()))playerTitle.setText(t.title);
   boolean hasErr=!s.error.isEmpty();
   playerArtist.setMaxLines(hasErr?2:1);
   playerArtist.setTextColor(hasErr?(SoundFlowUi.light?0xffb3261e:0xfff2b8b5):SoundFlowUi.MUTED);
   String pSub=hasErr?s.error:t.artist;
   if(!pSub.equals(playerArtist.getText().toString()))playerArtist.setText(pSub);
   if(!playSym.equals(playerPlay.getText().toString()))playerPlay.setText(playSym);
   if(playerPrev!=null){playerPrev.setEnabled(prev);playerPrev.setAlpha(prev?1f:.3f);}
   if(playerNext!=null){playerNext.setEnabled(nextOk);playerNext.setAlpha(nextOk?1f:.3f);}
   if(playerSpeed!=null){String spTxt=(s.speed()==1f?"1":s.speed()==2f?"2":String.valueOf(s.speed()))+"×";if(!spTxt.equals(playerSpeed.getText().toString()))playerSpeed.setText(spTxt);}
   if(playerSleep!=null){
    boolean slActive=s.sleepActive();
    String slTxt=SoundFlowUi.sleepBadge(s.sleepRemainingMs(),s.sleepEndOfTrack());
    if(!slTxt.equals(playerSleep.getText().toString()))playerSleep.setText(slTxt);
    if(playerSleepStyled==null||playerSleepStyled!=slActive){
     playerSleepStyled=slActive;
     playerSleep.setTextColor(slActive?SoundFlowUi.ACCENT:SoundFlowUi.TEXT);
     playerSleep.setBackground(SoundFlowUi.shape(this,slActive?SoundFlowUi.TONAL:SoundFlowUi.RAISED,18));
    }
   }
   playerShuffle.setTextColor(s.shuffle?SoundFlowUi.ACCENT:SoundFlowUi.MUTED);
   playerRepeat.setTextColor(s.repeat||s.repeatPlaylist?SoundFlowUi.ACCENT:SoundFlowUi.MUTED);
   String rep=s.repeat?"↻ 1":s.repeatPlaylist?"↻ ∞":"↻";
   if(!rep.equals(playerRepeat.getText().toString()))playerRepeat.setText(rep);
   if(!dragging){
    progress.setMax(Math.max(s.duration(),1));
    progress.setProgress(s.position());
    playerTime.setText(Library.time(s.position()));
   }
   playerTotal.setText(Library.time(s.duration()));
  }
 }

 private void openPlayer(){openPlayer(false);}
 private void openPlayer(boolean interactive){
  PlaybackService s=PlaybackService.instance;
  if(s==null&&PlaybackCheckpoint.read(this)!=null){
   if(interactive)return;
   startForegroundService(new Intent(this,PlaybackService.class).setAction("RESTORE_PAUSED"));
   main.postDelayed(()->{if(!isFinishing()&&!isDestroyed()&&PlaybackService.instance!=null)openPlayer(false);},350);
   return;
  }
  if(s==null||resolveTrack(s.current)==null)return;
  if(playerDialog!=null&&playerDialog.isShowing())return;

  playerDialog=new Dialog(this,SoundFlowUi.light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
  playerDialog.getWindow().setWindowAnimations(0);
  playerDialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
  playerDialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
  playerDialog.setOnKeyListener((dialog,key,event)->{
   if(key!=KeyEvent.KEYCODE_BACK)return false;
   if(event.getAction()==KeyEvent.ACTION_UP)Motion.close(playerDialog);
   return true;
  });

  final Dialog openedRef=playerDialog;
  TrackSwipeLayout layout=new TrackSwipeLayout(this,this::onTrackSwipe);
  layout.setVerticalDrag(1,new TrackSwipeLayout.VerticalDragListener(){
   public void onStart(){Motion.playerDragDownStart(openedRef);}
   public void onDrag(float offset){Motion.playerDragDown(openedRef,offset);}
   public void onEnd(float offset,float vel,boolean cancelled){Motion.playerFinishDragDown(openedRef,offset,vel,cancelled);}
  });
  layout.setOrientation(LinearLayout.VERTICAL);
  layout.setBackground(SoundFlowUi.hero(this));
  playerBackground=layout;
  paletteColor=SoundFlowUi.BG;
  layout.setPadding(d(24),d(12),d(24),d(24));
  if(Build.VERSION.SDK_INT>=35)layout.setOnApplyWindowInsetsListener((v,insets)->{
   android.graphics.Insets b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   v.setPadding(d(24)+b.left,d(12)+b.top,d(24)+b.right,d(24)+b.bottom);
   return insets;
  });

  View handle=new View(this);
  handle.setBackground(SoundFlowUi.shape(this,SoundFlowUi.MUTED,2));
  handle.setAlpha(.45f);
  LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(d(36),d(4));
  hp.gravity=Gravity.CENTER_HORIZONTAL;
  hp.bottomMargin=d(8);
  layout.addView(handle,hp);

  LinearLayout top=new LinearLayout(this);
  top.setGravity(Gravity.CENTER_VERTICAL);
  top.addView(icon("⌄",L10n.t("Свернуть плеер","Minimize player"),SoundFlowUi.TEXT,()->Motion.close(playerDialog)),new LinearLayout.LayoutParams(d(48),d(48)));
  TextView cap=SoundFlowUi.text(this,title.isEmpty()?L10n.t("Плеер","Player"):title,13,SoundFlowUi.MUTED,true);
  cap.setGravity(Gravity.CENTER);
  cap.setMaxLines(1);
  cap.setEllipsize(TextUtils.TruncateAt.END);
  top.addView(cap,new LinearLayout.LayoutParams(0,-2,1));
  top.addView(new View(this),new LinearLayout.LayoutParams(d(48),d(48)));
  layout.addView(top);

  android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
  int artEdge=Math.max(d(200),Math.min(dm.widthPixels-d(48),Math.round(dm.heightPixels*.42f)));
  FrameLayout art=new FrameLayout(this);
  art.setBackground(SoundFlowUi.shape(this,SoundFlowUi.SURFACE,28));
  art.setClipToOutline(true);
  art.setMinimumWidth(artEdge);
  art.setMinimumHeight(artEdge);
  playerCover=new PlayerArtView(this,this::setPlayerCoverColor);
  playerCover.setScaleType(ImageView.ScaleType.CENTER_CROP);
  art.addView(playerCover,new FrameLayout.LayoutParams(artEdge,artEdge,Gravity.CENTER));
  TextView fb=SoundFlowUi.text(this,"♫",56,SoundFlowUi.ACCENT,true);
  fb.setGravity(Gravity.CENTER);
  playerFallback=fb;
  art.addView(fb,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(artEdge,artEdge);
  ap.gravity=Gravity.CENTER_HORIZONTAL;
  ap.setMargins(0,d(16),0,d(16));
  layout.addView(new View(this),new LinearLayout.LayoutParams(1,0,1));
  layout.addView(art,ap);
  layout.addView(new View(this),new LinearLayout.LayoutParams(1,0,1));
  playerArtUri="";

  LinearLayout titleRow=new LinearLayout(this);
  titleRow.setGravity(Gravity.CENTER_VERTICAL);
  LinearLayout desc=SoundFlowUi.column(this);
  playerTitle=SoundFlowUi.text(this,"",22,SoundFlowUi.TEXT,true);
  playerTitle.setLines(2);
  playerTitle.setMaxLines(2);
  playerTitle.setEllipsize(TextUtils.TruncateAt.END);
  playerArtist=SoundFlowUi.text(this,"",15,SoundFlowUi.MUTED,false);
  playerArtist.setMinLines(1);
  playerArtist.setMaxLines(1);
  playerArtist.setEllipsize(TextUtils.TruncateAt.END);
  playerArtist.setOnClickListener(v->{
   PlaybackService ps=PlaybackService.instance;
   if(ps==null||ps.error.isEmpty())return;
   Library.Track tr=lib.find(ps.current);
   new AlertDialog.Builder(this).setTitle(tr==null?"SoundFlow":tr.title).setMessage(ps.error)
    .setPositiveButton(L10n.t("Повторить","Retry"),(d,w)->{ScApi.clearStreamCache();ps.resume();updatePlayback();})
    .setNegativeButton(L10n.t("Закрыть","Close"),null).show();
  });
  desc.addView(playerTitle);
  SoundFlowUi.gap(desc,4);
  desc.addView(playerArtist);
  titleRow.addView(desc,new LinearLayout.LayoutParams(0,-2,1));

  playerSleepStyled=null;
  playerSleep=SoundFlowUi.text(this,"☾",13,SoundFlowUi.TEXT,true);
  playerSleep.setGravity(Gravity.CENTER);
  playerSleep.setMinWidth(d(40));
  playerSleep.setPadding(d(10),0,d(10),0);
  playerSleep.setBackground(SoundFlowUi.shape(this,SoundFlowUi.RAISED,18));
  playerSleep.setContentDescription(L10n.t("Таймер сна","Sleep timer"));
  playerSleep.setTag("sleep_timer");
  playerSleep.setOnClickListener(v->{
   PlaybackService ps=PlaybackService.instance;if(ps==null)return;
   SoundFlowUi.showSleepTimerMenu(this,playerSleep,ps.sleepRemainingMs(),ps.sleepEndOfTrack(),choice->{
    if(choice>0)ps.setSleepMinutes(choice);
    else if(choice==-1)ps.setSleepEndOfTrack();
    else ps.cancelSleepTimer();
    updatePlayback();
    Toast.makeText(this,SoundFlowUi.sleepStatusText(choice),Toast.LENGTH_SHORT).show();
   });
  });
  Motion.press(playerSleep);
  LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-2,d(34));
  slp.rightMargin=d(6);
  titleRow.addView(playerSleep,slp);

  playerSpeed=SoundFlowUi.text(this,"1×",13,SoundFlowUi.TEXT,true);
  playerSpeed.setGravity(Gravity.CENTER);
  playerSpeed.setPadding(d(10),0,d(10),0);
  playerSpeed.setBackground(SoundFlowUi.shape(this,SoundFlowUi.RAISED,18));
  playerSpeed.setOnClickListener(v->{
   PlaybackService ps=PlaybackService.instance;if(ps==null)return;
   SoundFlowUi.showSpeedMenu(this,playerSpeed,ps.speed(),value->{ps.setSpeed(value);updatePlayback();});
  });
  Motion.press(playerSpeed);
  titleRow.addView(playerSpeed,new LinearLayout.LayoutParams(-2,d(34)));
  layout.addView(titleRow);
  SoundFlowUi.gap(layout,14);

  progress=new SeekBar(this);
  progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.RAISED));
  progress.setProgressTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.ACCENT));
  progress.setThumbTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.ACCENT));
  progress.setPadding(d(8),0,d(8),0);
  layout.addView(progress,new LinearLayout.LayoutParams(-1,d(40)));
  LinearLayout times=new LinearLayout(this);
  playerTime=SoundFlowUi.text(this,"0:00",13,SoundFlowUi.MUTED,false);
  playerTotal=SoundFlowUi.text(this,"0:00",13,SoundFlowUi.MUTED,false);
  times.addView(playerTime,new LinearLayout.LayoutParams(0,-2,1));
  times.addView(playerTotal);
  layout.addView(times);
  progress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar s){dragging=true;}
   public void onProgressChanged(SeekBar s,int p,boolean user){if(user)playerTime.setText(Library.time(p));}
   public void onStopTrackingTouch(SeekBar seek){PlaybackService ps=PlaybackService.instance;if(ps!=null)ps.seek(seek.getProgress());dragging=false;}
  });

  SoundFlowUi.gap(layout,18);
  LinearLayout controls=new LinearLayout(this);
  controls.setGravity(Gravity.CENTER);
  playerShuffle=icon("⤨",L10n.t("Перемешивание","Shuffle"),SoundFlowUi.MUTED,()->{PlaybackService ps=PlaybackService.instance;if(ps!=null){ps.setShuffle(!ps.shuffle);updatePlayback();}});
  controls.addView(playerShuffle,new LinearLayout.LayoutParams(0,d(64),1));
  playerPrev=icon("❮",L10n.t("Предыдущий трек","Previous track"),SoundFlowUi.TEXT,()->onTrackSwipe(TrackSwipe.PREVIOUS));
  controls.addView(playerPrev,new LinearLayout.LayoutParams(0,d(64),1));
  playerPlay=icon("▶",L10n.t("Воспроизвести или приостановить","Play or pause"),SoundFlowUi.light?0xffffffff:0xff0b172a,()->{PlaybackService ps=PlaybackService.instance;if(ps!=null)ps.toggle();});
  playerPlay.setTextSize(28);
  playerPlay.setBackground(SoundFlowUi.shape(this,SoundFlowUi.ACCENT,26));
  controls.addView(playerPlay,new LinearLayout.LayoutParams(d(72),d(72)));
  playerNext=icon("❯",L10n.t("Следующий трек","Next track"),SoundFlowUi.TEXT,()->onTrackSwipe(TrackSwipe.NEXT));
  controls.addView(playerNext,new LinearLayout.LayoutParams(0,d(64),1));
  playerRepeat=icon("↻",L10n.t("Повтор","Repeat"),SoundFlowUi.MUTED,()->{PlaybackService ps=PlaybackService.instance;if(ps!=null){ps.cycleRepeat();updatePlayback();}});
  controls.addView(playerRepeat,new LinearLayout.LayoutParams(0,d(64),1));
  layout.addView(controls);

  final Dialog opened=playerDialog;
  opened.setOnDismissListener(ignored->{
   Motion.resetMini(mini,false);
   if(paletteAnimator!=null){paletteAnimator.cancel();paletteAnimator=null;}
   playerBackground=null;
   if(playerDialog==opened){playerDialog=null;playerCover=null;playerFallback=null;playerTitle=null;playerArtist=null;playerPlay=null;playerTime=null;playerTotal=null;playerShuffle=null;playerRepeat=null;playerPrev=null;playerNext=null;playerSpeed=null;playerSleep=null;playerSleepStyled=null;progress=null;playerArtUri="";dragging=false;}
  });
  playerDialog.setContentView(layout);
  Window w=playerDialog.getWindow();
  w.setLayout(-1,-1);
  if(Build.VERSION.SDK_INT<35)FlowActivity.applyBarColors(w,SoundFlowUi.BG);
  if(Build.VERSION.SDK_INT>=30){
   WindowInsetsController ic=w.getInsetsController();
   if(ic!=null){int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;ic.setSystemBarsAppearance(SoundFlowUi.light?mask:0,mask);}
  }else FlowActivity.applyLegacySystemUi(w,SoundFlowUi.light);
  if(interactive)Motion.playerPrepareDragUp(playerDialog);
  playerDialog.show();
  w.setLayout(-1,-1);
  if(interactive)Motion.playerPrepareDragUp(playerDialog);
  else Motion.playerEnter(playerDialog);
  updatePlayback();
 }

 private void resetPlayerBackground(){
  if(paletteAnimator!=null){paletteAnimator.cancel();paletteAnimator=null;}
  paletteColor=SoundFlowUi.BG;
  if(playerBackground!=null)playerBackground.setBackground(SoundFlowUi.hero(this));
 }

 private void setPlayerCoverColor(Bitmap bitmap){
  if(playerBackground==null||!Motion.enabled(this))return;
  final View target=playerBackground;
  int color=PlayerPalette.tint(bitmap,SoundFlowUi.light);
  if(paletteAnimator!=null)paletteAnimator.cancel();
  paletteAnimator=android.animation.ValueAnimator.ofArgb(paletteColor,color);
  paletteAnimator.setDuration(450);
  paletteAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());
  paletteAnimator.addUpdateListener(animation->{
   if(playerBackground!=target)return;
   paletteColor=(Integer)animation.getAnimatedValue();
   target.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{paletteColor,SoundFlowUi.BG}));
  });
  paletteAnimator.start();
 }

 private final class RowHolder extends RecyclerView.ViewHolder {
  LinearLayout row;FrameLayout cover;TextView mark,name,sub,chevron;ImageView art;
  RowHolder(){
   super(new LinearLayout(DiscoverActivity.this));
   row=(LinearLayout)itemView;
   row.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
   row.setGravity(Gravity.CENTER_VERTICAL);
   row.setPadding(d(12),d(10),d(12),d(10));
   row.setMinimumHeight(d(72));
   cover=new FrameLayout(DiscoverActivity.this);
   cover.setClipToOutline(true);
   mark=text("♫",22,true);
   mark.setTextColor(SoundFlowUi.ACCENT);
   mark.setGravity(Gravity.CENTER);
   cover.addView(mark,new FrameLayout.LayoutParams(-1,-1));
   art=new ImageView(DiscoverActivity.this);
   art.setScaleType(ImageView.ScaleType.CENTER_CROP);
   cover.addView(art,new FrameLayout.LayoutParams(-1,-1));
   row.addView(cover,new LinearLayout.LayoutParams(d(54),d(54)));
   LinearLayout labels=SoundFlowUi.column(DiscoverActivity.this);
   labels.setPadding(d(14),0,d(8),0);
   name=text("",16,true);
   name.setEllipsize(TextUtils.TruncateAt.END);
   labels.addView(name);
   SoundFlowUi.gap(labels,3);
   sub=text("",13,false);
   sub.setMaxLines(1);
   sub.setEllipsize(TextUtils.TruncateAt.END);
   labels.addView(sub);
   row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
   chevron=SoundFlowUi.text(DiscoverActivity.this,"›",20,SoundFlowUi.MUTED,false);
   chevron.setGravity(Gravity.CENTER);
   row.addView(chevron,new LinearLayout.LayoutParams(d(28),d(32)));
   row.setTag(this);
   row.setOnClickListener(v->onItemClicked(getBindingAdapterPosition()));
  }
 }

 private static long stableHash(String key){long h=0xcbf29ce484222325L;if(key!=null)for(int i=0;i<key.length();i++){h^=key.charAt(i);h*=0x100000001b3L;}return h;}

 private final class DiscoverAdapter extends RecyclerView.Adapter<RowHolder> {
  private final ArrayList<String> keys=new ArrayList<>();
  DiscoverAdapter(){setHasStableIds(true);}
  @Override public int getItemCount(){return isTracks()?tracks.size():entries.size();}
  private String keyAt(int p){
   if(isTracks())return p<tracks.size()?"t:"+tracks.get(p).uri:"t:"+p;
   return p<entries.size()?"e:"+mode+":"+entries.get(p).optString("id"):"e:"+p;
  }
  @Override public long getItemId(int p){return stableHash(keyAt(p));}
  void sync(){
   final ArrayList<String> oldKeys=new ArrayList<>(keys);
   final ArrayList<String> newKeys=new ArrayList<>();
   int count=getItemCount();
   for(int i=0;i<count;i++)newKeys.add(keyAt(i));
   keys.clear();keys.addAll(newKeys);
   if(oldKeys.isEmpty()||newKeys.isEmpty()){notifyDataSetChanged();return;}
   DiffUtil.DiffResult diff=DiffUtil.calculateDiff(new DiffUtil.Callback(){
    @Override public int getOldListSize(){return oldKeys.size();}
    @Override public int getNewListSize(){return newKeys.size();}
    @Override public boolean areItemsTheSame(int o,int n){return oldKeys.get(o).equals(newKeys.get(n));}
    @Override public boolean areContentsTheSame(int o,int n){return false;}
   });
   diff.dispatchUpdatesTo(this);
  }
  @Override public RowHolder onCreateViewHolder(ViewGroup parent,int viewType){return new RowHolder();}
  @Override public void onBindViewHolder(RowHolder h,int p){
   PlaybackService ps=PlaybackService.instance;
   String name,sub,url;
   boolean personRow=!isTracks()&&mode.equals("people");
   h.cover.setBackground(SoundFlowUi.shape(DiscoverActivity.this,SoundFlowUi.RAISED,personRow?27:14));
   h.mark.setText(personRow?"●":"♫");
   if(isTracks()){
    if(p>=tracks.size())return;
    Library.Track t=tracks.get(p);
    name=t.title;
    sub=(t.preview()?L10n.t("30с · ","30s · "):"")+t.artist+" · "+Library.time(t.duration);
    url=t.artwork();
    boolean active=ps!=null&&t.uri.equals(ps.current);
    h.row.setBackground(active?SoundFlowUi.tonalCard(DiscoverActivity.this,20):SoundFlowUi.surfaceCard(DiscoverActivity.this,20));
    h.name.setMaxLines(1);
    h.name.setTextColor(active?SoundFlowUi.ACCENT:SoundFlowUi.TEXT);
    h.chevron.setVisibility(View.GONE);
   }else{
    if(p>=entries.size())return;
    JSONObject j=entries.get(p);
    name=j.optString(personRow?"username":"title",L10n.t("Без названия","Untitled"));
    JSONObject u=j.optJSONObject("user");
    int count=j.optInt("track_count",0);
    sub=personRow?L10n.t("Исполнитель","Artist"):(count>0?SoundFlowUi.trackCountLabel(count):L10n.t("Плейлист","Playlist"))+(u==null||u.optString("username").isEmpty()?"":" · "+u.optString("username"));
    url=j.optString(personRow?"avatar_url":"artwork_url","");
    h.row.setBackground(SoundFlowUi.surfaceCard(DiscoverActivity.this,20));
    h.name.setMaxLines(2);
    h.name.setTextColor(SoundFlowUi.TEXT);
    h.chevron.setVisibility(View.VISIBLE);
   }
   h.name.setText(name);
   h.sub.setText(sub);
   if(artwork!=null)artwork.bind(h.art,url,Math.max(64,d(54)));
  }
 }

 private void tabs(){
  buttons.removeAllViews();
  String one=searching()?L10n.t("Исполнители","Artists"):L10n.t("Треки","Tracks"),two=L10n.t("Плейлисты","Playlists");
  boolean first=searching()?mode.equals("people"):tab.equals("tracks");
  buttons.addView(SoundFlowUi.chip(this,one,first,()->{if(searching())mode="people";else tab="tracks";tabs();load(false);}),new LinearLayout.LayoutParams(0,d(42),1));
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,d(42),1);
  p.leftMargin=d(8);
  buttons.addView(SoundFlowUi.chip(this,two,!first,()->{if(searching())mode="searchPlaylists";else tab="playlists";tabs();load(false);}),p);
 }

 private void open(String m,String v,String t,String art){
  startActivity(new Intent(this,DiscoverActivity.class).putExtra("mode",m).putExtra("value",v).putExtra("title",t).putExtra("artwork",art==null?"":art).putExtra("source_tab",sourceTab));
 }

 private void updateHeroFromData(){
  if(heroMeta==null)return;
  if(isTracks()){
   if(!tracks.isEmpty()){
    heroMeta.setText(mode.equals("artist")?L10n.t("Исполнитель · ","Artist · ")+SoundFlowUi.trackCountLabel(tracks.size()):SoundFlowUi.collectionMeta(tracks));
    if(coverUrl.isEmpty()&&heroArt!=null&&artwork!=null){
     for(Library.Track t:tracks){
      String art=t.artwork();
      if(!art.isEmpty()){coverUrl=art;artwork.bind(heroArt,coverUrl,Math.max(128,d(68)));break;}
     }
    }
   }
  }else if(mode.equals("artist")&&!entries.isEmpty()){
   heroMeta.setText(L10n.t("Исполнитель · плейлистов: ","Artist · playlists: ")+entries.size());
  }
 }

 private void load(boolean append){
  if(append&&(loading||next.isEmpty()))return;
  int ticket=++generation;
  String m=mode,v=value.trim(),kind=tab,cursor=append?next:"";
  if(!append){tracks.clear();entries.clear();next="";adapter.sync();}
  more.setVisibility(View.GONE);
  if(searching()&&v.isEmpty()){
   status.setText(L10n.t("Введите запрос","Enter a search query"));
   status.setVisibility(View.VISIBLE);
   loading=false;
   return;
  }
  loading=true;
  status.setText(L10n.t("Загрузка…","Loading…"));
  status.setVisibility(View.VISIBLE);
  io.execute(()->{
   try{
    ScApi.Page result;
    if(m.equals("people"))result=api.searchPeople(v,cursor);
    else if(m.equals("searchPlaylists"))result=api.searchPlaylists(v,cursor);
    else if(m.equals("artist")&&kind.equals("tracks"))result=api.userTracks(v,cursor);
    else if(m.equals("artist"))result=api.playlists(v,false,cursor);
    else{result=new ScApi.Page();result.tracks.addAll(api.playlistTracks(v));}
    main.post(()->{
     if(ticket!=generation||isFinishing()||isDestroyed())return;
     loading=false;
     for(Library.Track t:result.tracks){
      boolean exists=false;
      for(Library.Track old:tracks)if(old.uri.equals(t.uri)){exists=true;break;}
      if(!exists)tracks.add(t);
     }
     for(JSONObject j:m.equals("people")?result.users:result.playlists){
      boolean exists=false;
      for(JSONObject old:entries)if(old.optString("id").equals(j.optString("id"))){exists=true;break;}
      if(!exists)entries.add(j);
     }
     next=result.next==null||result.next.equals(cursor)?"":result.next;
     adapter.sync();
     updateHeroFromData();
     if(!append)Motion.enter(list);
     int n=isTracks()?tracks.size():entries.size();
     if(n==0&&quickReturn!=null)quickReturn.expand(false);
     status.setText(n==0?L10n.t("Ничего не найдено","Nothing found"):"");
     status.setVisibility(n==0?View.VISIBLE:View.GONE);
     more.setVisibility(View.GONE);
    });
   }catch(Exception e){
    main.post(()->{
     if(ticket!=generation||isFinishing()||isDestroyed())return;
     loading=false;
     status.setVisibility(View.VISIBLE);
     status.setText(e instanceof ScApi.ApiError?e.getMessage():L10n.t("Не удалось загрузить. Проверьте сеть и повторите.","Could not load. Check your connection and try again."));
     more.setVisibility(View.GONE);
    });
   }
  });
 }

 @Override protected void onDestroy(){
  generation++;
  main.removeCallbacksAndMessages(null);
  io.shutdownNow();
  if(playerDialog!=null&&playerDialog.isShowing())playerDialog.dismiss();
  if(artwork!=null)artwork.close();
  super.onDestroy();
 }
}
