package com.farika.soundflow;

import android.content.Context;
import android.graphics.Bitmap;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.zip.GZIPInputStream;

/** Experimental direct adapter: website-session reads and mutations. No remote proxy, borrowed secret or custom backend. */
public class ScApi {
 public static final String BASE="https://api-v2.soundcloud.com",OFFICIAL="https://api.soundcloud.com";
 private static final Pattern API_CLIENT_PATTERN=Pattern.compile("\"hydratable\"\\s*:\\s*\"apiClient\"\\s*,\\s*\"data\"\\s*:\\s*\\{\\s*\"id\"\\s*:\\s*\"([^\"\\s]+)\"");
 private static final long CLIENT_TTL_MS=43200000L,STREAM_TTL_MS=180000L;
 private static final int STREAM_CACHE_MAX=32;
 private static final class CachedStream {final Stream stream;final long expiresAt;CachedStream(Stream s,long exp){stream=s;expiresAt=exp;}}
 private static final LinkedHashMap<String,CachedStream> streamCache=new LinkedHashMap<String,CachedStream>(32,.75f,true){
  @Override protected boolean removeEldestEntry(Map.Entry<String,CachedStream> eldest){return size()>STREAM_CACHE_MAX;}
 };
 static void clearStreamCache(){synchronized(streamCache){streamCache.clear();}}

 private final Context context;private final String overrideToken,overrideClient;
 public ScApi(Context c){this(c,null);}
 public ScApi(Context c,String token){this(c,token,null);}
 public ScApi(Context c,String token,String client){context=c.getApplicationContext();overrideToken=token;overrideClient=client;}
 public static class ApiError extends IOException { public String stage="REQUEST";public ApiError at(String value){stage=value;return this;}public String reason="",responseKind="UNKNOWN",endpoint="OTHER";public boolean verificationRequired;String challengeUrl="";public long retryAfterMs=0;public final int status;ApiError(int s){super("SoundCloud: HTTP "+s+(s==401?L10n.t(". Войдите заново.",". Please sign in again."):s==403?L10n.t(". Нет доступа к этому ресурсу.",". Access to this resource was denied."):s==429?L10n.t(". Слишком много запросов, попробуйте позже.",". Too many requests, try again later."):""));status=s;} }
 public static class Page { public final ArrayList<Library.Track> tracks=new ArrayList<>();public final ArrayList<JSONObject> playlists=new ArrayList<>();public final ArrayList<JSONObject> users=new ArrayList<>();public String next="",note=""; }
 public static boolean trusted(String url){try{URI u=new URI(url);String h=u.getHost();return "https".equals(u.getScheme())&&u.getRawUserInfo()==null&&h!=null&&(h.equals("soundcloud.com")||h.endsWith(".soundcloud.com")||h.equals("sndcdn.com")||h.endsWith(".sndcdn.com")||h.equals("playback.media-streaming.soundcloud.cloud")||h.endsWith(".media-streaming.soundcloud.cloud"))&&(u.getPort()==-1||u.getPort()==443);}catch(Exception e){return false;}}
 private static boolean apiHost(URL u){return "api-v2.soundcloud.com".equals(u.getHost())||"api.soundcloud.com".equals(u.getHost());}
 protected HttpURLConnection openConnection(URL url)throws IOException{return (HttpURLConnection)url.openConnection();}
 protected int connectTimeoutMs(){return 10000;}
 protected int readTimeoutMs(){return 15000;}
 protected void beforeRequest(String method)throws IOException{}
 protected void prepareApiConnection(HttpURLConnection connection)throws IOException{}
 protected ScApi credentialApi(String token,String client){return new ScApi(context,token,client);}
 private HttpURLConnection connect(String url,String method,byte[] body)throws Exception{return connect(url,method,body,0,"",true);}
 private HttpURLConnection connect(String url,String method,byte[] body,long offset,String validator)throws Exception{return connect(url,method,body,offset,validator,true);}
 private HttpURLConnection connect(String url,String method,byte[] body,long offset,String validator,boolean useCaches)throws Exception{
  for(int redirect=0;redirect<6;redirect++){
   if(!trusted(url))throw new IOException(L10n.t("Остановлен переход на посторонний сервер","Blocked redirect to an untrusted server"));
   beforeRequest(method);URL u=new URL(url);HttpURLConnection c=openConnection(u);try{c.setInstanceFollowRedirects(false);c.setUseCaches(useCaches);c.setConnectTimeout(connectTimeoutMs());c.setReadTimeout(readTimeoutMs());c.setRequestMethod(method);c.setRequestProperty("User-Agent","api.soundcloud.com".equals(u.getHost())?"SoundFlow/1.3.1 Android":"Mozilla/5.0");c.setRequestProperty("Accept","application/json, audio/*;q=0.9, */*;q=0.5");c.setRequestProperty("Connection","keep-alive");
   if(apiHost(u)){String t=overrideToken==null?Session.get(context):overrideToken;if(!t.isEmpty()){String auth=AuthCapture.authorization(t);if(auth.isEmpty())auth=AuthCapture.authorization("OAuth "+t);if(!auth.isEmpty())c.setRequestProperty("Authorization",auth);}}
   if("api-v2.soundcloud.com".equals(u.getHost())){c.setRequestProperty("Origin","https://soundcloud.com");c.setRequestProperty("Referer","https://soundcloud.com/");}
   if(apiHost(u))prepareApiConnection(c);
   if(offset>0){c.setRequestProperty("Range","bytes="+offset+"-");c.setRequestProperty("If-Range",validator);c.setRequestProperty("Accept-Encoding","identity");}else c.setRequestProperty("Accept-Encoding","gzip");
   if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(body);}}else if("PUT".equals(method)||"POST".equals(method)){c.setDoOutput(true);c.setFixedLengthStreamingMode(0);try(OutputStream out=c.getOutputStream()){}}
   int code=c.getResponseCode();
   if(code>=300&&code<400){String location=c.getHeaderField("Location");c.disconnect();if(location==null)throw new IOException(L10n.t("Пустой адрес перенаправления","Empty redirect location"));url=new URL(u,location).toString();if(!method.equals("GET"))throw new IOException(L10n.t("Неожиданный переход при изменении данных","Unexpected redirect while modifying data"));continue;}
   if(code==416&&offset>0)return c;
   if(code<200||code>=300){ApiError error=new ApiError(code);error.endpoint=errorEndpoint(u);String contentType=c.getContentType();error.responseKind=contentType==null?"UNKNOWN":contentType.toLowerCase(java.util.Locale.ROOT).contains("html")?"HTML":contentType.toLowerCase(java.util.Locale.ROOT).contains("json")?"JSON":"OTHER";String authError=c.getHeaderField("WWW-Authenticate");try{c.setReadTimeout(Math.min(5000,readTimeoutMs()));InputStream failed=c.getErrorStream();if(failed!=null)try(InputStream in=responseStream(c,failed);ByteArrayOutputStream bytes=new ByteArrayOutputStream()){byte[] buffer=new byte[1024];int n;while(bytes.size()<8192&&(n=in.read(buffer,0,Math.min(buffer.length,8192-bytes.size())))>0)bytes.write(buffer,0,n);String response=bytes.toString("UTF-8");error.reason=ApiRefusal.extract(response,authError);if(code==403)try{String challenge=new JSONObject(response).optString("url");error.verificationRequired=challenge.length()<=8192&&AuthCapture.challenge(challenge);if(error.verificationRequired)error.challengeUrl=challenge;}catch(JSONException ignored){}}}catch(Exception ignored){}if(error.reason.isEmpty())error.reason=ApiRefusal.extract("",authError);String wait=c.getHeaderField("Retry-After");try{error.retryAfterMs=Math.min(86400L,Math.max(0,Long.parseLong(wait)))*1000L;}catch(Exception ignored){long date=c.getHeaderFieldDate("Retry-After",0);error.retryAfterMs=Math.min(86400000L,Math.max(0,date-System.currentTimeMillis()));}c.disconnect();throw error;}return c;
   }catch(Exception e){c.disconnect();throw e;}
  }throw new IOException(L10n.t("Слишком много перенаправлений","Too many redirects"));
 }
 private static InputStream responseStream(HttpURLConnection c,InputStream raw)throws IOException{
  return "gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw;
 }
 private static String errorEndpoint(URL u){String path=u.getPath();if(!apiHost(u))return "WEB_CONFIG";if("/me".equals(path))return "ACCOUNT";if(path.contains("/track_likes/"))return "TRACK_LIKE";if(path.startsWith("/playlists"))return "PLAYLIST";return "API_OTHER";}
 private byte[] read(String url,int max)throws Exception{return read(url,max,true);}
 private byte[] read(String url,int max,boolean useCaches)throws Exception{
  for(int attempt=0;;attempt++){
   HttpURLConnection c=connect(url,"GET",null,0,"",useCaches);
   try(InputStream in=responseStream(c,c.getInputStream());ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] buf=new byte[16384];int n,total=0;
    while((n=in.read(buf))!=-1){total+=n;if(total>max)throw new IOException(L10n.t("Ответ слишком большой","Response too large"));out.write(buf,0,n);}
    return out.toByteArray();
   }catch(EOFException|SocketException stale){
    c.disconnect();
    if(attempt>=1||Thread.currentThread().isInterrupted())throw stale;
   }catch(Exception e){c.disconnect();throw e;}
  }
 }
 private synchronized String clientId()throws Exception{
  if(overrideClient!=null&&overrideClient.matches("[A-Za-z0-9_-]{16,256}"))return overrideClient;
  if(overrideToken==null){Session.migrateClient(context);String bound=Session.client(context);if(!bound.isEmpty()&&!Session.get(context).isEmpty())return bound;}
  android.content.SharedPreferences p=context.getSharedPreferences("web_config",0);String id=p.getString("id","");long at=p.getLong("at",0);
  if(!id.isEmpty()&&System.currentTimeMillis()-at<CLIENT_TTL_MS)return id;
  String html=new String(read("https://soundcloud.com",4*1024*1024),"UTF-8");
  Matcher m=API_CLIENT_PATTERN.matcher(html);
  if(!m.find())throw new IOException(L10n.t("Не удалось получить конфигурацию SoundCloud.","Could not fetch SoundCloud configuration."));
  id=m.group(1);p.edit().putString("id",id).putLong("at",System.currentTimeMillis()).apply();return id;
 }
 public String effectiveClient()throws Exception{return clientId();}
 private String apiUrl(String path)throws Exception{
  String url=path.startsWith("https://")?path:BASE+path;
  URL u=new URL(url);if(!apiHost(u)||!trusted(url))throw new IOException(L10n.t("Недопустимый адрес API","Invalid API address"));
  if("api-v2.soundcloud.com".equals(u.getHost())){String id=enc(clientId());if(url.matches(".*[?&]client_id=.*"))url=url.replaceAll("([?&])client_id=[^&#]*","$1client_id="+id);else url+=(url.contains("?")?"&":"?")+"client_id="+id;}return url;
 }
 private String get(String path)throws Exception{return get(path,true);}
 private String getNoCache(String path)throws Exception{return get(path,false);}
 private String get(String path,boolean useCaches)throws Exception{try{return new String(read(apiUrl(path),8*1024*1024,useCaches),"UTF-8");}catch(ApiError e){if(e.status!=401||overrideToken!=null||!recoverSession())throw e;return new String(read(apiUrl(path),8*1024*1024,false),"UTF-8");}}
 private static final Object recoveryLock=new Object();private static long lastRecovery;private static String recoveryOwner="";
 private boolean recoverSession(){synchronized(recoveryLock){clearStreamCache();String owner=context.getSharedPreferences("profile",0).getString("id","");String key=owner.isEmpty()?"anon":owner;long now=android.os.SystemClock.elapsedRealtime();if(key.equals(recoveryOwner)&&now-lastRecovery<30000)return false;lastRecovery=now;recoveryOwner=key;try{context.getSharedPreferences("web_config",0).edit().putLong("at",0).commit();String freshClient=credentialApi("",null).effectiveClient();if(owner.isEmpty())return freshClient!=null&&!freshClient.isEmpty();String cookie=AuthCapture.cookie(android.webkit.CookieManager.getInstance().getCookie("https://soundcloud.com/"));String saved=Session.get(context);java.util.LinkedHashSet<String> candidates=new java.util.LinkedHashSet<>();if(!cookie.isEmpty())candidates.add(cookie);if(!saved.isEmpty())candidates.add(saved);for(String candidate:candidates){try{ScApi check=credentialApi(candidate,freshClient);if(owner.equals(check.me().optString("id"))&&owner.equals(context.getSharedPreferences("profile",0).getString("id",""))){Session.put(context,candidate,freshClient);return true;}}catch(Exception ignored){}}}catch(Exception ignored){}return false;}}

 private static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
 public JSONObject me()throws Exception{return new JSONObject(get("/me"));}
 public static Library.Track track(JSONObject j){
  JSONObject user=j.optJSONObject("user");String id=j.optString("id");Library.Track t=new Library.Track("sc:"+id,j.optString("title",L10n.t("Без названия","Untitled")),user==null?"SoundCloud":user.optString("username","SoundCloud"),j.optLong("duration"),j.optBoolean("user_favorite"));t.remote=Library.compactRemote(j);return t;
 }
 private Page tracks(String path,boolean liked)throws Exception{
  JSONObject root=new JSONObject(get(path));Page p=new Page();p.next=root.isNull("next_href")?"":root.optString("next_href","");JSONArray a=root.optJSONArray("collection");if(a!=null)for(int i=0;i<a.length();i++){JSONObject item=a.optJSONObject(i);if(item==null)continue;JSONObject t=item.optJSONObject("track");if(t==null)t=item;if(!t.has("title")||!t.has("id"))continue;Library.Track tr=track(t);if(liked)tr.liked=true;p.tracks.add(tr);}return p;
 }
 public Page search(String q,String next)throws Exception{return tracks(next.isEmpty()?"/search/tracks?q="+enc(q)+"&limit=50&linked_partitioning=1":next,false);}
 public Page userTracks(String user,String next)throws Exception{numeric(user);return tracks(next.isEmpty()?"/users/"+enc(user)+"/tracks?limit=50&linked_partitioning=1":next,false);}
 public Page searchPeople(String q,String next)throws Exception{JSONObject root=new JSONObject(get(next.isEmpty()?"/search/users?q="+enc(q)+"&limit=50&linked_partitioning=1":next));Page p=new Page();p.next=root.isNull("next_href")?"":root.optString("next_href","");JSONArray a=root.optJSONArray("collection");if(a!=null)for(int i=0;i<a.length();i++){JSONObject u=a.optJSONObject(i);if(u!=null&&u.optString("id").matches("[0-9]{1,20}"))p.users.add(new JSONObject().put("id",u.optString("id")).put("username",u.optString("username",L10n.t("Исполнитель","Artist"))).put("avatar_url",u.optString("avatar_url","")));}return p;}
 public Page searchPlaylists(String q,String next)throws Exception{JSONObject root=new JSONObject(get(next.isEmpty()?"/search/playlists?q="+enc(q)+"&limit=50&linked_partitioning=1":next));Page p=new Page();p.next=root.isNull("next_href")?"":root.optString("next_href","");JSONArray a=root.optJSONArray("collection");if(a!=null)for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j!=null&&j.has("title")&&j.optString("id").matches("[0-9]{1,20}"))p.playlists.add(playlistSummary(j));}return p;}
 public Page likes(String user,String next)throws Exception{return tracks(next.isEmpty()?"/users/"+enc(user)+"/track_likes?limit=100&linked_partitioning=1":next,true);}
 public Page related(String id,String next)throws Exception{return tracks(next.isEmpty()?"/tracks/"+enc(id)+"/related?limit=50&linked_partitioning=1":next,false);}
 public Page playlists(String user,boolean liked,String next)throws Exception{
  String path=next.isEmpty()?"/users/"+enc(user)+(liked?"/playlist_likes":"/playlists")+"?limit=100&linked_partitioning=1":next;
  JSONObject j=new JSONObject(get(path));Page p=new Page();p.next=j.isNull("next_href")?"":j.optString("next_href","");JSONArray a=j.optJSONArray("collection");if(a!=null)for(int i=0;i<a.length();i++){JSONObject item=a.optJSONObject(i);if(item==null)continue;JSONObject l=item.optJSONObject("playlist");if(l==null)l=item;if(l.has("title")&&l.has("id"))p.playlists.add(playlistSummary(l));}return p;
 }
 static JSONObject playlistSummary(JSONObject source){JSONObject out=new JSONObject();try{for(String k:new String[]{"id","title","track_count","artwork_url","kind","cached","requested","savedAt","_cacheKind"})if(source.has(k)&&!source.isNull(k))out.put(k,source.get(k));JSONObject user=source.optJSONObject("user");if(user!=null)out.put("user",new JSONObject().put("username",user.optString("username")));}catch(JSONException e){throw new IllegalArgumentException(e);}return out;}
 public ArrayList<Library.Track> playlistTracks(String id)throws Exception{
  JSONObject p=new JSONObject(get("/playlists/"+enc(id)+"?representation=full"));JSONArray a=p.optJSONArray("tracks");ArrayList<Library.Track> out=new ArrayList<>();if(a==null){if(p.optInt("track_count")>0)throw new IOException(L10n.t("Полный список плейлиста не получен","Full playlist track list was not received"));return out;}if(p.has("track_count")&&p.optInt("track_count")!=a.length())throw new IOException(L10n.t("Сервис вернул неполный список плейлиста.","Service returned an incomplete playlist."));
  ArrayList<String> batch=new ArrayList<>();ConcurrentHashMap<String,Library.Track> map=new ConcurrentHashMap<>();
  for(int i=0;i<a.length();i++){JSONObject t=a.getJSONObject(i);if(t.has("title"))map.put(t.optString("id"),track(t));else batch.add(t.optString("id"));}
  if(batch.size()<=50){
   if(!batch.isEmpty()){String ids=android.text.TextUtils.join(",",batch);JSONArray loaded=new JSONArray(get("/tracks?ids="+enc(ids)));for(int k=0;k<loaded.length();k++){JSONObject t=loaded.optJSONObject(k);if(t!=null&&t.has("title"))map.put(t.optString("id"),track(t));}}
  }else{
   ArrayList<String> chunks=new ArrayList<>();
   for(int off=0;off<batch.size();off+=50)chunks.add(android.text.TextUtils.join(",",batch.subList(off,Math.min(off+50,batch.size()))));
   ExecutorService pool=Executors.newFixedThreadPool(Math.min(3,chunks.size()));
   try{
    ArrayList<Future<?>> futures=new ArrayList<>();
    for(String ids:chunks){
     futures.add(pool.submit(()->{
      JSONArray loaded=new JSONArray(get("/tracks?ids="+enc(ids)));
      for(int k=0;k<loaded.length();k++){JSONObject t=loaded.optJSONObject(k);if(t!=null&&t.has("title"))map.put(t.optString("id"),track(t));}
      return null;
     }));
    }
    for(Future<?> f:futures){
     try{f.get();}
     catch(ExecutionException ex){Throwable c=ex.getCause();if(c instanceof Exception)throw (Exception)c;throw ex;}
    }
   }finally{pool.shutdownNow();}
  }
  for(int i=0;i<a.length();i++){String tid=a.getJSONObject(i).optString("id");Library.Track t=map.get(tid);if(t==null){t=new Library.Track("sc:"+tid,L10n.t("Недоступный трек","Unavailable track"),"SoundCloud",0,false);t.remote=new JSONObject().put("id",tid).put("streamable",false).put("policy","BLOCK");}out.add(t);}return out;
 }
 public Library.Track freshTrack(Library.Track old)throws Exception{Library.Track t;try{t=track(new JSONObject(get("/tracks/"+enc(old.id())+"?representation=full")));}catch(ApiError e){throw e.at("TRACK");}t.liked=old.liked;return t;}
 public static class WriteUnknown extends IOException {WriteUnknown(){super(L10n.t("Результат изменения неизвестен. Проверьте библиотеку перед повтором, чтобы не создать дубликат.","Mutation outcome is unknown. Check your library before retrying to avoid duplicates."));}}
 private JSONObject write(String method,String path,JSONObject body)throws Exception{if((overrideToken==null?Session.get(context):overrideToken).isEmpty())throw new IOException(L10n.t("Нужен вход в SoundCloud","SoundCloud sign-in required"));String url=apiUrl(path);HttpURLConnection c;try{c=connect(url,method,body==null?null:body.toString().getBytes("UTF-8"));}catch(ApiError e){throw e.at("WRITE");}catch(IOException e){throw new WriteUnknown();}try(InputStream in=responseStream(c,c.getInputStream());ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>2*1024*1024)throw new WriteUnknown();out.write(buf,0,n);}return out.size()==0?new JSONObject():new JSONObject(out.toString("UTF-8"));}catch(Exception e){c.disconnect();throw new WriteUnknown();}}
 protected void own(String user)throws Exception{if(!user.matches("[0-9]+")||!user.equals(context.getSharedPreferences("profile",0).getString("id","")))throw new IOException(L10n.t("Аккаунт изменился","Account changed"));JSONObject profile;try{profile=me();}catch(ApiError e){throw e.at("READ_ACCOUNT");}if(!user.equals(profile.optString("id")))throw new IOException(L10n.t("Сессия другого аккаунта. Обновите вход.","Session belongs to another account. Please sign in again."));}
 private static void numeric(String id)throws IOException{if(!id.matches("[0-9]{1,20}"))throw new IOException(L10n.t("Некорректный идентификатор","Invalid identifier"));}
 public void nativeLike(String owner,String id,boolean liked)throws Exception{numeric(id);own(owner);write(liked?"PUT":"DELETE","/users/"+owner+"/track_likes/"+id,null);}
 public JSONObject nativeCreate(String owner,String title,String track)throws Exception{own(owner);if(title.trim().isEmpty()||title.trim().length()>80)throw new IOException(L10n.t("Название должно содержать от 1 до 80 символов","Title must be between 1 and 80 characters"));JSONArray tracks=new JSONArray();if(!track.isEmpty()){numeric(track);tracks.put(Long.parseLong(track));}JSONObject created=write("POST","/playlists",new JSONObject().put("playlist",new JSONObject().put("title",title.trim()).put("sharing","private").put("tracks",tracks)));if(!created.optString("id").matches("[0-9]{1,20}"))throw new WriteUnknown();return created;}
 public void nativeAdd(String owner,String playlist,String track)throws Exception{numeric(playlist);numeric(track);own(owner);JSONObject old;try{old=new JSONObject(get("/playlists/"+playlist+"?representation=full"));}catch(ApiError e){throw e.at("READ_PLAYLIST");}JSONObject user=old.optJSONObject("user");if(!owner.equals(old.optString("user_id",user==null?"":user.optString("id"))))throw new IOException(L10n.t("Этот плейлист принадлежит другому аккаунту","This playlist belongs to another account"));JSONArray rows=old.optJSONArray("tracks");if(rows==null||rows.length()!=old.optInt("track_count",-1))throw new IOException(L10n.t("Сервис вернул неполный плейлист. Изменение отменено.","Service returned an incomplete playlist. Change cancelled."));JSONArray ids=new JSONArray();for(int i=0;i<rows.length();i++){String id=rows.getJSONObject(i).optString("id");numeric(id);if(id.equals(track))return;ids.put(Long.parseLong(id));}ids.put(Long.parseLong(track));write("PUT","/playlists/"+playlist,new JSONObject().put("playlist",new JSONObject().put("tracks",ids)));}
 public void nativeRemove(String owner,String playlist,String track)throws Exception{numeric(playlist);numeric(track);own(owner);JSONObject old;try{old=new JSONObject(get("/playlists/"+playlist+"?representation=full"));}catch(ApiError e){throw e.at("READ_PLAYLIST");}JSONObject user=old.optJSONObject("user");if(!owner.equals(old.optString("user_id",user==null?"":user.optString("id"))))throw new IOException(L10n.t("Этот плейлист принадлежит другому аккаунту","This playlist belongs to another account"));JSONArray rows=old.optJSONArray("tracks");if(rows==null||rows.length()!=old.optInt("track_count",-1))throw new IOException(L10n.t("Сервис вернул неполный плейлист. Изменение отменено.","Service returned an incomplete playlist. Change cancelled."));JSONArray ids=new JSONArray();boolean removed=false;for(int i=0;i<rows.length();i++){String id=rows.getJSONObject(i).optString("id");numeric(id);if(id.equals(track)){removed=true;continue;}ids.put(Long.parseLong(id));}if(!removed)return;write("PUT","/playlists/"+playlist,new JSONObject().put("playlist",new JSONObject().put("tracks",ids)));}
 public static class Stream {
  public String note="";public final String url,licenseToken;public final boolean hls,preview;public final long duration;
  Stream(String u,boolean h,String token,boolean p,long d){url=u;hls=h;licenseToken=token;preview=p;duration=d;}
  public boolean drm(){return !licenseToken.isEmpty();}
 }
 public Stream playable(Library.Track track)throws Exception{return playable(track,false);}
 public Stream playable(Library.Track track,boolean offline)throws Exception{
  String trackId=track.id();if(trackId.isEmpty()&&track.uri!=null&&track.uri.startsWith("sc:"))trackId=track.uri.substring(3);
  if(!trackId.matches("[0-9]{1,20}"))throw new IOException(L10n.t("Некорректный идентификатор трека","Invalid track identifier"));
  final boolean useCache=getClass()==ScApi.class&&!offline;
  final String cacheKey=useCache?context.getSharedPreferences("profile",0).getString("id","")+":"+trackId:"";
  if(useCache){
   synchronized(streamCache){
    CachedStream hit=streamCache.get(cacheKey);
    if(hit!=null&&System.currentTimeMillis()<hit.expiresAt)return hit.stream;
   }
  }
  JSONObject fresh;try{fresh=new JSONObject(getNoCache("/tracks/"+enc(trackId)+"?representation=full"));}catch(ApiError e){throw e.at("TRACK");}
  if(!fresh.optBoolean("streamable",true)||"BLOCK".equalsIgnoreCase(fresh.optString("policy")))throw new IOException(L10n.t("SoundCloud не разрешает воспроизведение в текущем регионе или аккаунте","SoundCloud does not allow playback in the current region or account"));
  JSONObject media=fresh.optJSONObject("media");JSONArray trans=media==null?null:media.optJSONArray("transcodings");if(trans==null)throw new IOException(L10n.t("У трека нет доступного потока","No stream is available for this track"));
  ArrayList<JSONObject> candidates=new ArrayList<>();boolean otherDrm=false;
  for(int i=0;i<trans.length();i++){JSONObject t=trans.getJSONObject(i),f=t.optJSONObject("format");if(f==null)continue;String mime=f.optString("mime_type"),proto=f.optString("protocol");if(proto.contains("encrypted"))otherDrm=true;if(StreamPolicy.supported(proto,mime))candidates.add(t);}
  if(candidates.isEmpty())throw new IOException(otherDrm?L10n.t("SoundCloud отдаёт защищённый поток, но совместимый Widevine-вариант не найден","SoundCloud returned a protected stream, but no compatible Widevine variant was found"):L10n.t("SoundCloud не предоставил поддерживаемый аудиопоток","SoundCloud did not provide a supported audio stream"));
  final String policy=fresh.optString("policy");final long fullDuration=fresh.optLong("full_duration",fresh.optLong("duration"));
  Collections.sort(candidates,(a,b)->streamScore(b,policy,fullDuration,offline)-streamScore(a,policy,fullDuration,offline));Exception last=null;
  boolean hasFull=false;for(JSONObject candidate:candidates)if(!isPreview(candidate,policy,fullDuration))hasFull=true;
  for(JSONObject chosen:candidates){
   // Never silently fall back to a short preview when a full supported variant was advertised.
   if(hasFull&&isPreview(chosen,policy,fullDuration))continue;
   String raw=chosen.getString("url"),auth=fresh.optString("track_authorization","");if(!auth.isEmpty())raw+=(raw.contains("?")?"&":"?")+"track_authorization="+enc(auth);
   try{JSONObject result=new JSONObject(getNoCache(raw));String url=result.optString("url");if(!trusted(url))throw new IOException(L10n.t("SoundCloud вернул неподдерживаемый адрес аудио","SoundCloud returned an unsupported audio URL"));String protocol=chosen.getJSONObject("format").optString("protocol"),token="";
    if(StreamPolicy.encrypted(protocol)){if(!DrmBridge.supported())throw new IOException(L10n.t("Полный поток требует Widevine, недоступный на этом устройстве","Full stream requires Widevine, which is unavailable on this device"));token=result.optString("licenseAuthToken","");if(!StreamPolicy.tokenValid(token))throw new IOException(L10n.t("SoundCloud не выдал авторизацию Widevine-лицензии","SoundCloud did not issue Widevine license authorization"));}
    boolean preview=isPreview(chosen,policy,fullDuration);Stream stream=new Stream(url,!"progressive".equals(protocol),token,preview,chosen.optLong("duration",fresh.optLong("duration")));if(preview)stream.note=L10n.t("Превью "+Library.time(stream.duration)+(fullDuration>stream.duration?" из "+Library.time(fullDuration):"")+" · полная версия ограничена условиями SoundCloud, аккаунтом и регионом.","Preview "+Library.time(stream.duration)+(fullDuration>stream.duration?" of "+Library.time(fullDuration):"")+" · full track restricted by SoundCloud terms, account, or region.");
    if(useCache&&!stream.drm()&&!stream.preview)synchronized(streamCache){streamCache.put(cacheKey,new CachedStream(stream,System.currentTimeMillis()+STREAM_TTL_MS));}
    return stream;
   }catch(ApiError e){if(e.status==401||e.status==429)throw e;last=e;}catch(IOException e){last=e;}
  }
  if(last!=null)throw last;throw new IOException(L10n.t("SoundCloud не предоставил совместимый поток","SoundCloud did not provide a compatible stream"));
 }
 private static boolean isPreview(JSONObject t,String policy,long fullDuration){return StreamPolicy.preview(t.optBoolean("snipped"),policy,t.optLong("duration"),fullDuration);}
 private static int streamScore(JSONObject t,String policy,long fullDuration,boolean offline){JSONObject f=t.optJSONObject("format");return f==null?-99999:StreamPolicy.rank(f.optString("protocol"),f.optString("mime_type"),t.optString("quality"),isPreview(t,policy,fullDuration),offline);}
 /** Original files only if explicitly downloadable. Protected offline uses OfflineStore + a real CDM licence. */
 public File download(Library.Track t)throws Exception{return download(t,null);}
 public File download(Library.Track t,OfflineStore.Progress progress)throws Exception{
  JSONObject fresh=new JSONObject(get("/tracks/"+enc(t.id())));
  if(!fresh.optBoolean("downloadable",false))throw new IOException(L10n.t("Автор не разрешил скачивание оригинала. Поток не будет копироваться.","The artist did not allow downloading the original file."));
  String raw=fresh.isNull("download_url")?"":fresh.optString("download_url","");if(raw.isEmpty())raw=BASE+"/tracks/"+enc(t.id())+"/download";
  final String downloadPath=raw;final String endpoint=apiUrl(downloadPath);String owner=context.getSharedPreferences("profile",0).getString("id","");
  String identity=t.id()+":"+fresh.optString("last_modified")+":"+fresh.optLong("original_content_size",-1);
  return OriginalTransfer.fetch(new File(context.getFilesDir(),"original_parts"),OriginalTransfer.key(owner,t.id()),identity,(offset,validator)->{
   HttpURLConnection c;try{c=connect(endpoint,"GET",null,offset,validator);}catch(ApiError e){if(e.status!=401||overrideToken!=null||!recoverSession())throw e.at("ORIGINAL");try{c=connect(apiUrl(downloadPath),"GET",null,offset,validator);}catch(ApiError again){throw again.at("ORIGINAL");}}
   String type=c.getContentType();if(c.getResponseCode()!=416&&type!=null&&type.contains("json")){
    String target;try(InputStream in=responseStream(c,c.getInputStream());ByteArrayOutputStream bytes=new ByteArrayOutputStream()){byte[] buffer=new byte[4096];int n;while((n=in.read(buffer))!=-1){if(bytes.size()+n>65536)throw new IOException(L10n.t("Некорректный ответ загрузки","Invalid download response"));bytes.write(buffer,0,n);}JSONObject j=new JSONObject(bytes.toString("UTF-8"));target=j.optString("redirectUri",j.optString("redirect_uri",j.optString("url","")));}finally{c.disconnect();}
    if(!trusted(target))throw new IOException(L10n.t("Нет доступной ссылки на разрешённую загрузку","No authorized download link available"));c=connect(target,"GET",null,offset,validator);
   }return c;
  },new OriginalTransfer.Progress(){public boolean cancelled(){return progress!=null&&progress.cancelled()||!owner.equals(context.getSharedPreferences("profile",0).getString("id",""));}public void update(int p){if(progress!=null)progress.update(p);}});
 }

 public Bitmap artwork(String url)throws Exception{return artwork(url,512);}
 public Bitmap artwork(String url,int edge)throws Exception{if(!trusted(url))return null;edge=Math.max(32,Math.min(768,edge));String replacement=edge<=200?"-t200x200.":"-t500x500.";String sized=url.replaceFirst("-(?:large|small|badge|tiny|t[0-9]+x[0-9]+)\\.",replacement);byte[] b=read(sized,2*1024*1024);return OfflineArt.decode(b,edge);}

 public static String normalizeSoundCloudLink(String raw){
  if(raw==null)return "";
  String s=raw.trim();
  if(s.isEmpty()||s.length()>2048)return "";
  try{
   URI u=new URI(s);
   String scheme=u.getScheme(),host=u.getHost();
   if(scheme==null||host==null||u.getRawUserInfo()!=null)return "";
   if(!scheme.equalsIgnoreCase("https")&&!scheme.equalsIgnoreCase("http"))return "";
   String h=host.toLowerCase(Locale.ROOT);
   if(!(h.equals("soundcloud.com")||h.equals("www.soundcloud.com")||h.equals("m.soundcloud.com")||h.equals("on.soundcloud.com")))return "";
   if(u.getPort()!=-1&&u.getPort()!=80&&u.getPort()!=443)return "";
   String rebuilt="https://"+(h.equals("m.soundcloud.com")?"soundcloud.com":h)+(u.getRawPath()==null?"":u.getRawPath())+(u.getRawQuery()==null?"":"?"+u.getRawQuery());
   return trusted(rebuilt)?rebuilt:"";
  }catch(Exception e){return "";}
 }

 public JSONObject resolveUrl(String rawUrl)throws Exception{
  String target=normalizeSoundCloudLink(rawUrl);
  if(target.isEmpty())throw new IOException(L10n.t("Неподдерживаемая ссылка SoundCloud","Unsupported SoundCloud link"));
  if(target.startsWith("https://on.soundcloud.com/")){
   String current=target;
   for(int i=0;i<5;i++){
    if(!trusted(current))throw new IOException(L10n.t("Остановлен переход на посторонний сервер","Blocked redirect to an untrusted server"));
    URL u=new URL(current);
    HttpURLConnection c=openConnection(u);
    try{
     c.setInstanceFollowRedirects(false);c.setUseCaches(false);
     c.setConnectTimeout(connectTimeoutMs());c.setReadTimeout(readTimeoutMs());
     c.setRequestMethod("GET");c.setRequestProperty("User-Agent","Mozilla/5.0");
     int code=c.getResponseCode();
     if(code>=300&&code<400){
      String loc=c.getHeaderField("Location");
      if(loc==null||loc.isEmpty())break;
      String next=normalizeSoundCloudLink(new URL(u,loc).toString());
      if(next.isEmpty())throw new IOException(L10n.t("Остановлен переход на посторонний сервер","Blocked redirect to an untrusted server"));
      current=next;
      if(!current.startsWith("https://on.soundcloud.com/"))break;
      continue;
     }
     break;
    }finally{c.disconnect();}
   }
   target=current;
  }
  return new JSONObject(getNoCache("/resolve?url="+enc(target)));
 }

}
