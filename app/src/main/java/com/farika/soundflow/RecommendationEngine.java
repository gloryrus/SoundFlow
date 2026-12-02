package com.farika.soundflow;
import android.content.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
/** Multi-seed direct SoundCloud candidates + local taste reranking; no external recommender or tracking. */
public final class RecommendationEngine {
 private final Context c;private final ScApi api;private final TasteStore taste;
 public RecommendationEngine(Context context){this(context,new ScApi(context));}
 RecommendationEngine(Context context,ScApi source){c=context.getApplicationContext();api=source;taste=new TasteStore(c);}
 protected ScApi.Page related(String id,String next)throws Exception{return api.related(id,next);}
 private void check(BooleanSupplier cancelled)throws IOException{if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();}
 private static boolean allowed(Library.Track t){return !t.id().isEmpty()&&!t.preview()&&(t.remote==null||t.remote.optBoolean("streamable",true)&&!"BLOCK".equals(t.remote.optString("policy")));}
 static boolean readableName(String value){
  if(value==null)return false;
  String s=value.trim();
  if(s.isEmpty()||"SoundCloud".equalsIgnoreCase(s)||"Неизвестный исполнитель".equalsIgnoreCase(s)||"Unknown artist".equalsIgnoreCase(s))return false;
  for(int i=0;i<s.length();i++)if(Character.isLetterOrDigit(s.charAt(i)))return true;
  return false;
 }
 static String reasonFor(Library.Track seed,Library.Track candidate){
  String prefix=L10n.t("По вашим вкусам · ","For your taste · ");
  if(seed!=null&&readableName(seed.artist))return prefix+seed.artist.trim();
  if(candidate!=null&&readableName(candidate.artist))return prefix+candidate.artist.trim();
  if(seed!=null&&readableName(seed.title))return prefix+seed.title.trim();
  return L10n.t("По вашим вкусам","For your taste");
 }
 public ScApi.Page generate(String user,String mode,BooleanSupplier cancelled)throws Exception{
  return generate(user,mode,Collections.emptySet(),false,cancelled);
 }
 private static final class SeedResult {ScApi.Page page;Exception error;}
 public ScApi.Page generate(String user,String mode,Set<String> excluded,boolean continuation,BooleanSupplier cancelled)throws Exception{
  ArrayList<Library.Track> likes=new ArrayList<>();try{likes.addAll(FavoriteLoader.load(next->api.likes(user,next),new FavoriteLoader.Control(){public void check()throws Exception{RecommendationEngine.this.check(cancelled);}public void progress(int n){}}));}catch(Exception e){likes.addAll(new PlaylistCache(c).tracks("likes"));for(Library.Track t:new Library(c).tracks)if(t.liked&&!t.id().isEmpty())likes.add(t);}check(cancelled);
  LinkedHashMap<String,Library.Track> seedsMap=new LinkedHashMap<>();for(Library.Track t:likes)if(allowed(t)&&!taste.hidden(t.id()))seedsMap.put(t.id(),t);
  ArrayList<Library.Track> known=new ArrayList<>(new Library(c).tracks);known.addAll(new WaveCatalog(c).recent());for(Library.Track t:known)if(allowed(t)&&taste.known(t.id())&&!taste.hidden(t.id()))seedsMap.putIfAbsent(t.id(),t);
  ArrayList<Library.Track> seeds=new ArrayList<>(seedsMap.values());seeds.sort((a,b)->Double.compare(taste.score(b.id()),taste.score(a.id())));ScApi.Page out=new ScApi.Page();if(seeds.isEmpty()){out.note=L10n.t("Нужны лайки или прослушивания полных треков, чтобы собрать вашу волну","Like or listen to full tracks to build your personal wave");return out;}
  SharedPreferences settings=c.getSharedPreferences("recommendation_settings",0);int round=settings.getInt(user+":round",0);settings.edit().putInt(user+":round",round+1).apply();Collections.rotate(seeds,-Math.floorMod(round*3,seeds.size()));
  HashSet<String> familiar=new HashSet<>();for(Library.Track t:likes)familiar.add(t.id());LinkedHashMap<String,Library.Track> candidates=new LinkedHashMap<>();HashMap<String,Double> affinity=new HashMap<>();int fetched=0;
  int count=Math.min(6,seeds.size());
  SharedPreferences cursors=c.getSharedPreferences("wave_cursors",0);
  SeedResult[] results=new SeedResult[count];
  if(count==1){
   results[0]=fetchSeed(seeds.get(0),user,continuation,cursors,cancelled);
  }else{
   ExecutorService pool=Executors.newFixedThreadPool(Math.min(3,count));
   try{
    ArrayList<Future<SeedResult>> futures=new ArrayList<>(count);
    for(int i=0;i<count;i++){
     final Library.Track seed=seeds.get(i);
     futures.add(pool.submit(()->fetchSeed(seed,user,continuation,cursors,cancelled)));
    }
    for(int i=0;i<count;i++)results[i]=futures.get(i).get();
   }finally{pool.shutdownNow();}
  }
  check(cancelled);
  SharedPreferences.Editor cursorEditor=cursors.getAll().size()>128?cursors.edit().clear():cursors.edit();
  for(int i=0;i<count;i++){
   SeedResult r=results[i];
   if(r.error!=null){
    if(r.error instanceof ScApi.ApiError){int s=((ScApi.ApiError)r.error).status;if(s==401||s==429)throw r.error;}
    continue;
   }
   Library.Track seed=seeds.get(i);
   ScApi.Page related=r.page;
   cursorEditor.putString(user+":"+seed.id(),related.next);
   fetched++;
   for(int j=0;j<related.tracks.size();j++){
    Library.Track t=related.tracks.get(j);if(!allowed(t)||taste.hidden(t.id()))continue;
    t.liked=familiar.contains(t.id());
    if(!candidates.containsKey(t.id())){t.reason=reasonFor(seed,t);candidates.put(t.id(),t);}
    affinity.put(t.id(),affinity.getOrDefault(t.id(),0.0)+3.0/(1+j/10.0));
   }
  }
  cursorEditor.apply();
  check(cancelled);for(Library.Track t:seedsMap.values())if(allowed(t)&&!taste.hidden(t.id())){if(!candidates.containsKey(t.id())){t.reason=t.liked?L10n.t("Из вашего любимого","From your favorites"):L10n.t("Вы слушали с интересом","You listened to this");candidates.put(t.id(),t);}}
  for(String uri:excluded)if(uri.startsWith("sc:"))candidates.remove(uri.substring(3));
  ArrayList<RecommendationRanker.Item> input=new ArrayList<>();long now=System.currentTimeMillis();for(Library.Track t:candidates.values()){JSONObject stat=taste.stats(t.id());long ago=now-stat.optLong("last");double recent=stat.optLong("last")>0&&ago<4*3600000L?5:0;double score=affinity.getOrDefault(t.id(),0.0)+taste.score(t.id())-recent;input.add(new RecommendationRanker.Item(t.id(),t.artist,score,familiar.contains(t.id())||taste.seen(t.id())));}
  for(String id:RecommendationRanker.rank(input,continuation?30:60,settings.getBoolean(user+":familiar",true)?mode:"new_only"))out.tracks.add(candidates.get(id));out.note=fetched>0?L10n.t("Персональная смесь · источников: "+fetched+" · учитываются прослушивания и пропуски","Personal mix · sources: "+fetched+" · adapts to plays and skips"):L10n.t("По сохранённой библиотеке · рекомендации из сети недоступны","From saved library · online recommendations unavailable");return out;
 }
 private SeedResult fetchSeed(Library.Track seed,String user,boolean continuation,SharedPreferences cursors,BooleanSupplier cancelled){
  SeedResult res=new SeedResult();
  try{
   check(cancelled);
   String key=user+":"+seed.id();
   String cursor=continuation?cursors.getString(key,""):"";
   try{res.page=related(seed.id(),cursor);}
   catch(ScApi.ApiError broken){if(cursor.isEmpty()||broken.status==401||broken.status==429)throw broken;res.page=related(seed.id(),"");}
   check(cancelled);
  }catch(Exception e){res.error=e;}
  return res;
 }
}
