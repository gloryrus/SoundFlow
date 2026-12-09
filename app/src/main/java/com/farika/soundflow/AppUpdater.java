package com.farika.soundflow;

import android.content.*;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Official GitHub Releases updater with strict HTTPS host allowlist and SHA-256 verification. */
final class AppUpdater {
 static final String LATEST_URL="https://api.github.com/repos/gloryrus/SoundFlow/releases/latest";
 private static final long MAX_APK_BYTES=120L*1024*1024;

 static final class Release {
  final String version,tag,notes,htmlUrl,apkName,apkUrl,sha256Url;
  final long apkSize;
  Release(String version,String tag,String notes,String htmlUrl,String apkName,String apkUrl,String sha256Url,long apkSize){
   this.version=version;this.tag=tag;this.notes=notes;this.htmlUrl=htmlUrl;
   this.apkName=apkName;this.apkUrl=apkUrl;this.sha256Url=sha256Url;this.apkSize=apkSize;
  }
 }

 interface Progress {
  void update(long downloaded,long total);
 }

 static boolean trustedUrl(String url){
  if(url==null||url.trim().isEmpty())return false;
  try{
   URI u=new URI(url.trim());
   String h=u.getHost();
   if(!"https".equalsIgnoreCase(u.getScheme())||u.getRawUserInfo()!=null||h==null)return false;
   if(u.getPort()!=-1&&u.getPort()!=443)return false;
   String host=h.toLowerCase(Locale.ROOT);
   return host.equals("api.github.com")
    ||host.equals("github.com")
    ||host.equals("objects.githubusercontent.com")
    ||host.equals("release-assets.githubusercontent.com")
    ||host.equals("uploads.github.com")
    ||host.endsWith(".githubusercontent.com");
  }catch(Exception e){return false;}
 }

 static String cleanVersion(String raw){
  if(raw==null)return "";
  String s=raw.trim();
  if(s.startsWith("v")||s.startsWith("V"))s=s.substring(1);
  int dash=s.indexOf('-');
  if(dash>0)s=s.substring(0,dash);
  int plus=s.indexOf('+');
  if(plus>0)s=s.substring(0,plus);
  return s.trim();
 }

 static boolean isNewer(String remoteRaw,String currentRaw){
  String r=cleanVersion(remoteRaw),c=cleanVersion(currentRaw);
  if(r.isEmpty()||c.isEmpty())return false;
  String[] rp=r.split("\\."),cp=c.split("\\.");
  int n=Math.max(rp.length,cp.length);
  for(int i=0;i<n;i++){
   int rv=parseSegment(i<rp.length?rp[i]:"0");
   int cv=parseSegment(i<cp.length?cp[i]:"0");
   if(rv!=cv)return rv>cv;
  }
  return false;
 }

 private static int parseSegment(String s){
  if(s==null)return 0;
  String digits=s.replaceAll("[^0-9].*$","");
  if(digits.isEmpty())return 0;
  try{return Integer.parseInt(digits);}catch(NumberFormatException e){return 0;}
 }

 static Release parseRelease(String json)throws Exception{
  JSONObject obj=new JSONObject(json);
  String tag=obj.optString("tag_name","").trim();
  String version=cleanVersion(tag.isEmpty()?obj.optString("name",""):tag);
  if(version.isEmpty())throw new IOException(L10n.t("Не удалось определить версию релиза","Could not determine release version"));
  String notes=obj.optString("body","").trim();
  String html=obj.optString("html_url","https://github.com/gloryrus/SoundFlow/releases");
  String apkName="",apkUrl="",shaUrl="";long apkSize=0;
  JSONArray assets=obj.optJSONArray("assets");
  if(assets!=null){
   for(int i=0;i<assets.length();i++){
    JSONObject a=assets.optJSONObject(i);if(a==null)continue;
    String name=a.optString("name","").trim();
    String url=a.optString("browser_download_url","").trim();
    if(!trustedUrl(url))continue;
    if(name.endsWith(".apk")&&name.matches("[A-Za-z0-9._-]{1,80}\\.apk")&&apkUrl.isEmpty()){
     apkName=name;apkUrl=url;apkSize=Math.max(0,a.optLong("size",0));
    }else if(name.endsWith(".apk.sha256")&&shaUrl.isEmpty()){
     shaUrl=url;
    }
   }
  }
  return new Release(version,tag,notes,trustedUrl(html)?html:"https://github.com/gloryrus/SoundFlow/releases",apkName,apkUrl,shaUrl,apkSize);
 }

 static String parseExpectedSha256(String text){
  if(text==null)return "";
  String trimmed=text.trim();
  String[] parts=trimmed.split("\\s+");
  if(parts.length>0&&parts[0].matches("[0-9a-fA-F]{64}"))return parts[0].toLowerCase(Locale.ROOT);
  return "";
 }

 static Release checkLatest(Context context)throws Exception{
  String body=fetchText(LATEST_URL,"SoundFlow/"+Motion.version(context)+" Android",2*1024*1024);
  return parseRelease(body);
 }

 static File downloadAndVerify(Context context,Release release,Progress progress,BooleanSupplier cancelled)throws Exception{
  if(release==null||!trustedUrl(release.apkUrl)||release.apkName.isEmpty())
   throw new IOException(L10n.t("В релизе не найден APK-файл","Release does not contain an APK file"));
  String ua="SoundFlow/"+Motion.version(context)+" Android";
  String expectedSha="";
  if(!release.sha256Url.isEmpty()&&trustedUrl(release.sha256Url)){
   try{expectedSha=parseExpectedSha256(fetchText(release.sha256Url,ua,4096));}catch(Exception ignored){}
  }
  if(cancelled.getAsBoolean())throw new InterruptedIOException();
  File dir=new File(context.getCacheDir(),"updates");
  if(!dir.exists()&&!dir.mkdirs())throw new IOException(L10n.t("Не удалось создать папку для загрузки","Could not create download folder"));
  cleanupDir(dir,release.apkName);
  File target=new File(dir,release.apkName);
  File part=new File(dir,release.apkName+".part");
  if(part.exists())part.delete();
  HttpURLConnection c=openFollowingTrusted(release.apkUrl,ua);
  MessageDigest sha=MessageDigest.getInstance("SHA-256");
  long total=c.getContentLengthLong();if(total<=0)total=release.apkSize;
  if(total>MAX_APK_BYTES){c.disconnect();throw new IOException(L10n.t("Файл обновления слишком большой","Update file is too large"));}
  long read=0;
  try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(part)){
   byte[] buf=new byte[16384];int n;long lastUi=0;
   while((n=in.read(buf))!=-1){
    if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    read+=n;
    if(read>MAX_APK_BYTES)throw new IOException(L10n.t("Файл обновления слишком большой","Update file is too large"));
    sha.update(buf,0,n);
    out.write(buf,0,n);
    long now=android.os.SystemClock.elapsedRealtime();
    if(progress!=null&&(now-lastUi>=120||total>0&&read>=total)){lastUi=now;progress.update(read,total);}
   }
  }catch(Exception e){
   part.delete();throw e;
  }finally{
   c.disconnect();
  }
  if(read<=0){part.delete();throw new IOException(L10n.t("Получен пустой файл обновления","Received an empty update file"));}
  if(!expectedSha.isEmpty()){
   String actual=hex(sha.digest());
   if(!expectedSha.equalsIgnoreCase(actual)){
    part.delete();
    throw new IOException(L10n.t("Контрольная сумма SHA-256 не совпала. Загрузка отменена.","SHA-256 checksum mismatch. Download rejected."));
   }
  }
  if(target.exists())target.delete();
  if(!part.renameTo(target)){
   part.delete();
   throw new IOException(L10n.t("Не удалось сохранить файл обновления","Could not save update file"));
  }
  if(progress!=null)progress.update(read,read);
  return target;
 }

 static Intent installIntent(Context context,File apkFile){
  Uri uri=UpdateApkProvider.uriFor(context,apkFile.getName());
  return new Intent(Intent.ACTION_VIEW)
   .setDataAndType(uri,"application/vnd.android.package-archive")
   .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
 }

 static void cleanupOldApks(Context context){
  cleanupDir(new File(context.getCacheDir(),"updates"),"");
 }

 private static void cleanupDir(File dir,String keepName){
  if(dir==null||!dir.isDirectory())return;
  File[] files=dir.listFiles();
  if(files==null)return;
  for(File f:files)if(keepName.isEmpty()||!f.getName().equals(keepName))f.delete();
 }

 private static HttpURLConnection openFollowingTrusted(String url,String ua)throws Exception{
  String current=url;
  for(int i=0;i<6;i++){
   if(!trustedUrl(current))throw new IOException(L10n.t("Недоверенный адрес обновления","Untrusted update URL"));
   HttpURLConnection c=(HttpURLConnection)new URL(current).openConnection();
   c.setInstanceFollowRedirects(false);
   c.setUseCaches(false);
   c.setConnectTimeout(10000);
   c.setReadTimeout(20000);
   c.setRequestMethod("GET");
   c.setRequestProperty("User-Agent",ua);
   c.setRequestProperty("Accept","application/vnd.github+json, application/octet-stream, */*;q=0.5");
   int code=c.getResponseCode();
   if(code>=300&&code<400){
    String loc=c.getHeaderField("Location");
    c.disconnect();
    if(loc==null||loc.isEmpty())throw new IOException(L10n.t("Пустой адрес перенаправления","Empty redirect location"));
    current=new URL(new URL(current),loc).toString();
    continue;
   }
   if(code<200||code>=300){
    c.disconnect();
    throw new IOException(L10n.t("Сервер обновлений вернул HTTP "+code,"Update server returned HTTP "+code));
   }
   return c;
  }
  throw new IOException(L10n.t("Слишком много перенаправлений","Too many redirects"));
 }

 private static String fetchText(String url,String ua,int maxBytes)throws Exception{
  HttpURLConnection c=openFollowingTrusted(url,ua);
  try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] buf=new byte[8192];int n,total=0;
   while((n=in.read(buf))!=-1){
    total+=n;if(total>maxBytes)throw new IOException(L10n.t("Ответ сервера слишком большой","Server response too large"));
    out.write(buf,0,n);
   }
   return new String(out.toByteArray(),StandardCharsets.UTF_8);
  }finally{c.disconnect();}
 }

 private static String hex(byte[] bytes){
  StringBuilder sb=new StringBuilder(bytes.length*2);
  for(byte b:bytes)sb.append(String.format(Locale.ROOT,"%02x",b&255));
  return sb.toString();
 }

 static String formatBytes(long bytes){
  if(bytes<1024)return bytes+" B";
  if(bytes<1024*1024)return String.format(Locale.ROOT,"%.1f KB",bytes/1024.0);
  return String.format(Locale.ROOT,"%.1f MB",bytes/(1024.0*1024.0));
 }
}
