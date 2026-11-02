package com.farika.soundflow;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.util.UUID;

/** Visible provider verification only. No AccountScript, account write, login or automatic retry. */
public class NativeVerificationActivity extends FlowActivity {
 private final Handler handler=new Handler(Looper.getMainLooper());
 private WebView web;private TextView status;private Button back;
 private String owner="",cipher="",url="",key="",state="NOT_STARTED";
 private boolean showing,received,closed,launching,stopped;private long started;
 protected WebView createWebView(){return new WebView(this);}
 private boolean bound(){return owner.equals(getSharedPreferences("profile",0).getString("id",""))&&cipher.equals(getSharedPreferences("session",0).getString("encrypted",""))&&!getIntent().getBooleanExtra("localRoute",false);}
 private void message(String code,String text){state=code;status.setText(text);}
 private Button button(String text,Runnable action){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(v->action.run());return b;}
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);setResult(RESULT_CANCELED);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(16,16,16,16);
  if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(b.left+16,b.top+16,b.right+16,b.bottom+16);return i;});
  setContentView(root);status=new TextView(this);status.setTextSize(16);status.setPadding(8,8,8,12);root.addView(status);
  back=button("Вернуться в плеер",()->{if(received&&bound()){setResult(RESULT_OK,new Intent().putExtra("verificationOnly",true).putExtra("owner",owner));}finish();});root.addView(back);
  root.addView(button("Диагностика",()->new AlertDialog.Builder(this).setTitle("Проверка SoundCloud").setMessage("SoundFlow "+Motion.version(this)+"\nverification="+state+"\nNo account mutation. No URL, token or cookie values included.").setPositiveButton("Закрыть",null).show()));
  owner=getIntent().getStringExtra("owner");if(owner==null)owner="";
  cipher=getSharedPreferences("session",0).getString("encrypted","");url=getIntent().getStringExtra("challengeUrl");
  long issued=getIntent().getLongExtra("issuedAt",-1);long age=SystemClock.elapsedRealtime()-issued;
  if(issued<0||owner.isEmpty()||cipher.isEmpty()||url==null||url.length()>8192||!AuthCapture.challenge(url)||age<0||age>300000||!bound()){
   message("INVALID_OR_EXPIRED","Проверка недоступна, устарела или сессия/маршрут изменились. Вернитесь в плеер и запросите новую проверку явным нажатием сердечка. Изменение не отправлялось.");return;
  }
  String agent=getIntent().getStringExtra("agent");if(agent==null||agent.isEmpty()||agent.length()>1024||agent.contains("\r")||agent.contains("\n")){message("INVALID_AGENT","Не удалось сохранить контекст исходного запроса. Запросите новую проверку. Лайк не отправлен.");return;}
  try{
   web=createWebView();WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setUserAgentString(agent);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setMediaPlaybackRequiresUserGesture(true);
   CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,true);
   web.setWebViewClient(new WebViewClient(){
    @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return r.isForMainFrame();}
    @Override public void onPageFinished(WebView v,String u){showWhenReady();}
    @Override public void onPageCommitVisible(WebView v,String u){showWhenReady();}
    @Override public void onReceivedSslError(WebView v,SslErrorHandler h,android.net.http.SslError e){h.cancel();showing=false;stopped=true;handler.removeCallbacksAndMessages(null);message("TLS_ERROR","Ошибка сертификата при проверке. Соединение остановлено. Лайк не отправлен.");}
    @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){showing=false;stopped=true;handler.removeCallbacksAndMessages(null);message("PAGE_ERROR","Не удалось открыть окно проверки. Лайк не отправлен.");}}
   });
   root.addView(web,new LinearLayout.LayoutParams(-1,0,1));started=SystemClock.elapsedRealtime();
   message("OPENING","Открываем конкретную проверку из ответа SoundCloud. Пройдите её ниже. Эта страница не ставит лайк и не изменяет плейлисты.");
   handler.postDelayed(poll,500);
   // A local, inert API-origin host: do not load SoundCloud's application or wait for its bootstrap.
   web.loadDataWithBaseURL("https://api-v2.soundcloud.com/","<!doctype html><meta charset=\"utf-8\"><title>SoundCloud verification</title><body></body>","text/html","UTF-8","https://api-v2.soundcloud.com/");
  }catch(RuntimeException unavailable){stopped=true;handler.removeCallbacksAndMessages(null);message("WEBVIEW_UNAVAILABLE","Компонент проверки WebView недоступен. Лайк не отправлен. Сессия не удалена.");}
 }
 private void showWhenReady(){
  if(closed||stopped||showing||launching||received||web==null)return;
  if(!bound()){stopped=true;message("SESSION_CHANGED","Сессия или маршрут изменились. Получите новую проверку. Лайк не отправлен.");return;}
  // loadDataWithBaseURL's display/history URL is not its JS security origin.
  // The script checks HTTPS API origin and document.body before inserting anything.
  launching=true;
  if(key.isEmpty())key="_soundflow_verify_"+UUID.randomUUID().toString().replace("-","");
  web.evaluateJavascript(ChallengeScript.buildForNative(key,url),raw->{
   launching=false;
   if(closed||stopped||received)return;
   if(!bound()){stopped=true;message("SESSION_CHANGED","Сессия или маршрут изменились. Лайк не отправлен.");return;}
   if("true".equals(raw)){
    showing=true;
    message("CHALLENGE_PENDING","Пройдите проверку SoundCloud. Здесь нет кнопки записи: лайк будет отправлен только после возвращения и нового нажатия сердечка.");
   }
  });
 }
 private final Runnable poll=new Runnable(){public void run(){
  if(closed||stopped||received||web==null)return;
  if(!bound()){stopped=true;message("SESSION_CHANGED","Сессия или маршрут изменились. Лайк не отправлен.");return;}
  if(!showing&&SystemClock.elapsedRealtime()-started>=15000){stopped=true;message("HOST_NOT_READY","WebView не запустил окно проверки за 15 секунд. Лайк не отправлен. Вернитесь в плеер и сообщите код HOST_NOT_READY.");return;}
  if(SystemClock.elapsedRealtime()-started>180000){stopped=true;message("TIMED_OUT","Ответ проверки не получен за 3 минуты. Это не подтверждение сохранения. Вернитесь в плеер; автоматического повтора нет.");return;}
  if(!showing){showWhenReady();handler.postDelayed(this,500);return;}
  web.evaluateJavascript("JSON.stringify(window["+AccountScript.quote(key)+"]||{})",raw->{
   if(closed||stopped||received)return;
   try{Object decoded=new JSONTokener(raw).nextValue();JSONObject result=new JSONObject(String.valueOf(decoded));
    if(result.optBoolean("passed")&&bound()){
     CookieManager.getInstance().flush();String cookies=CookieManager.getInstance().getCookie("https://api-v2.soundcloud.com/");
     if(cookies==null||!java.util.regex.Pattern.compile("(?:^|;\\s*)datadome=[^;\\s]+").matcher(cookies).find()){stopped=true;message("API_COOKIE_MISSING","Получен ответ проверки, но cookie для нативного API не появился. Лайк не отправлен. Вернитесь в плеер и сообщите этот код.");return;}
     Session.rememberBrowser(NativeVerificationActivity.this,web.getSettings().getUserAgentString());received=true;showing=false;handler.removeCallbacksAndMessages(null);
     message("PROVIDER_RESPONSE_RECEIVED","Ответ проверки получен, cookie доступен API. Это ещё не подтверждение лайка. Вернитесь в плеер и нажмите сердечко один раз: запрос пойдёт нативно.");
     back.setText("Вернуться и проверить нативный лайк");return;
    }
   }catch(Exception ignored){}
   handler.postDelayed(poll,500);
  });
 }};
 @Override protected void onDestroy(){closed=true;url="";cipher="";handler.removeCallbacksAndMessages(null);if(web!=null){web.stopLoading();web.destroy();web=null;}super.onDestroy();}
}
