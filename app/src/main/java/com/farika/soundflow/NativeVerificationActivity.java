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
 private WebView web;private TextView status,doneMark;private Button back,diagBtn;
 private String owner="",cipher="",url="",key="",state="NOT_STARTED";
 private boolean showing,received,closed,launching,stopped;private long started;
 protected WebView createWebView(){return new WebView(this);}
 private boolean bound(){return owner.equals(getSharedPreferences("profile",0).getString("id",""))&&cipher.equals(getSharedPreferences("session",0).getString("encrypted",""))&&!getIntent().getBooleanExtra("localRoute",false);}
 private void message(String code,String text){state=code;status.setText(text);}
 private int d(int v){return SoundFlowUi.dp(this,v);}
 private Button button(String text,boolean primary,Runnable action){
  Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(15);
  b.setPadding(d(16),d(10),d(16),d(10));b.setMinHeight(d(48));
  styleButton(b,primary);b.setOnClickListener(v->action.run());return b;
 }
 private void styleButton(Button b,boolean primary){
  b.setTextColor(primary?(SoundFlowUi.light?0xffffffff:0xff0c1a30):SoundFlowUi.TEXT);
  b.setBackground(SoundFlowUi.shape(this,primary?SoundFlowUi.ACCENT:SoundFlowUi.RAISED,20));
 }
 private void finishWithResult(){if(received&&bound())setResult(RESULT_OK,new Intent().putExtra("verificationOnly",true).putExtra("owner",owner));finish();}
 @SuppressWarnings("deprecation")
 @Override public void onBackPressed(){finishWithResult();}
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);setResult(RESULT_CANCELED);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(SoundFlowUi.BG);root.setPadding(d(16),d(14),d(16),d(16));
  if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(b.left+d(16),b.top+d(14),b.right+d(16),b.bottom+d(16));return i;});
  setContentView(root);
  LinearLayout card=SoundFlowUi.card(this);
  status=new TextView(this);status.setTextColor(SoundFlowUi.TEXT);status.setTextSize(15);card.addView(status);
  SoundFlowUi.gap(card,12);
  LinearLayout actions=new LinearLayout(this);actions.setOrientation(LinearLayout.HORIZONTAL);
  back=button(L10n.t("Вернуться в плеер","Return to player"),false,this::finishWithResult);
  LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,-2,1);bp.rightMargin=d(8);actions.addView(back,bp);
  diagBtn=button(L10n.t("Диагностика","Diagnostics"),false,()->new AlertDialog.Builder(this).setTitle(L10n.t("Проверка SoundCloud","SoundCloud verification")).setMessage("SoundFlow "+Motion.version(this)+"\nverification="+state+"\nNo account mutation. No URL, token or cookie values included.").setPositiveButton(L10n.t("Закрыть","Close"),null).show());
  actions.addView(diagBtn,new LinearLayout.LayoutParams(-2,-2));
  card.addView(actions);
  root.addView(card,new LinearLayout.LayoutParams(-1,-2));
  SoundFlowUi.gap(root,12);
  doneMark=SoundFlowUi.text(this,"✓",54,SoundFlowUi.ACCENT,true);doneMark.setGravity(Gravity.CENTER);doneMark.setVisibility(View.GONE);
  root.addView(doneMark,new LinearLayout.LayoutParams(-1,-2));
  owner=getIntent().getStringExtra("owner");if(owner==null)owner="";
  cipher=getSharedPreferences("session",0).getString("encrypted","");url=getIntent().getStringExtra("challengeUrl");
  long issued=getIntent().getLongExtra("issuedAt",-1);long age=SystemClock.elapsedRealtime()-issued;
  if(issued<0||owner.isEmpty()||cipher.isEmpty()||url==null||url.length()>8192||!AuthCapture.challenge(url)||age<0||age>300000||!bound()){
   message("INVALID_OR_EXPIRED",L10n.t("Проверка недоступна, устарела или сессия/маршрут изменились. Вернитесь в плеер и запросите новую проверку явным нажатием сердечка. Изменение не отправлялось.","Verification is unavailable, expired, or session/route changed. Return to the player and tap the heart to request a new check. No change was sent."));return;
  }
  String agent=getIntent().getStringExtra("agent");if(agent==null||agent.isEmpty()||agent.length()>1024||agent.contains("\r")||agent.contains("\n")){message("INVALID_AGENT",L10n.t("Не удалось сохранить контекст исходного запроса. Запросите новую проверку. Лайк не отправлен.","Could not preserve request context. Request a new check. Like was not sent."));return;}
  try{
   web=createWebView();WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setUserAgentString(agent);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setMediaPlaybackRequiresUserGesture(true);
   CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,true);
   web.setWebViewClient(new WebViewClient(){
    @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return r.isForMainFrame();}
    @Override public void onPageFinished(WebView v,String u){showWhenReady();}
    @Override public void onPageCommitVisible(WebView v,String u){showWhenReady();}
    @Override public void onReceivedSslError(WebView v,SslErrorHandler h,android.net.http.SslError e){h.cancel();showing=false;stopped=true;handler.removeCallbacksAndMessages(null);message("TLS_ERROR",L10n.t("Ошибка сертификата при проверке. Соединение остановлено. Лайк не отправлен.","Certificate error during verification. Connection stopped. Like was not sent."));}
    @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){showing=false;stopped=true;handler.removeCallbacksAndMessages(null);message("PAGE_ERROR",L10n.t("Не удалось открыть окно проверки. Лайк не отправлен.","Could not open verification page. Like was not sent."));}}
   });
   root.addView(web,new LinearLayout.LayoutParams(-1,0,1));started=SystemClock.elapsedRealtime();
   message("OPENING",L10n.t("Открываем конкретную проверку из ответа SoundCloud. Пройдите её ниже. Эта страница не ставит лайк и не изменяет плейлисты.","Opening verification from SoundCloud's response. Complete it below. This page does not send likes or edit playlists."));
   handler.postDelayed(poll,500);
   // A local, inert API-origin host: do not load SoundCloud's application or wait for its bootstrap.
   web.loadDataWithBaseURL("https://api-v2.soundcloud.com/","<!doctype html><meta charset=\"utf-8\"><title>SoundCloud verification</title><body></body>","text/html","UTF-8","https://api-v2.soundcloud.com/");
  }catch(RuntimeException unavailable){stopped=true;handler.removeCallbacksAndMessages(null);message("WEBVIEW_UNAVAILABLE",L10n.t("Компонент проверки WebView недоступен. Лайк не отправлен. Сессия не удалена.","WebView verification component is unavailable. Like was not sent. Session was kept."));}
 }
 private void showWhenReady(){
  if(closed||stopped||showing||launching||received||web==null)return;
  if(!bound()){stopped=true;message("SESSION_CHANGED",L10n.t("Сессия или маршрут изменились. Получите новую проверку. Лайк не отправлен.","Session or route changed. Request a new verification. Like was not sent."));return;}
  // loadDataWithBaseURL's display/history URL is not its JS security origin.
  // The script checks HTTPS API origin and document.body before inserting anything.
  launching=true;
  if(key.isEmpty())key="_soundflow_verify_"+UUID.randomUUID().toString().replace("-","");
  web.evaluateJavascript(ChallengeScript.buildForNative(key,url),raw->{
   launching=false;
   if(closed||stopped||received)return;
   if(!bound()){stopped=true;message("SESSION_CHANGED",L10n.t("Сессия или маршрут изменились. Лайк не отправлен.","Session or route changed. Like was not sent."));return;}
   if("true".equals(raw)){
    showing=true;
    message("CHALLENGE_PENDING",L10n.t("Пройдите проверку SoundCloud. Здесь нет кнопки записи: лайк будет отправлен только после возвращения и нового нажатия сердечка.","Complete the SoundCloud verification. Likes are sent only after you return and tap the heart again."));
   }
  });
 }
 private final Runnable poll=new Runnable(){public void run(){
  if(closed||stopped||received||web==null)return;
  if(!bound()){stopped=true;message("SESSION_CHANGED",L10n.t("Сессия или маршрут изменились. Лайк не отправлен.","Session or route changed. Like was not sent."));return;}
  if(!showing&&SystemClock.elapsedRealtime()-started>=15000){stopped=true;message("HOST_NOT_READY",L10n.t("WebView не запустил окно проверки за 15 секунд. Лайк не отправлен. Вернитесь в плеер и сообщите код HOST_NOT_READY.","WebView did not start verification within 15 seconds. Like was not sent. Return to the player (code HOST_NOT_READY)."));return;}
  if(SystemClock.elapsedRealtime()-started>180000){stopped=true;message("TIMED_OUT",L10n.t("Ответ проверки не получен за 3 минуты. Это не подтверждение сохранения. Вернитесь в плеер; автоматического повтора нет.","No verification response within 3 minutes. Change not confirmed. Return to the player; there is no automatic retry."));return;}
  if(!showing){showWhenReady();handler.postDelayed(this,500);return;}
  web.evaluateJavascript("JSON.stringify(window["+AccountScript.quote(key)+"]||{})",raw->{
   if(closed||stopped||received)return;
   try{Object decoded=new JSONTokener(raw).nextValue();JSONObject result=new JSONObject(String.valueOf(decoded));
    if(result.optBoolean("passed")&&bound()){
     CookieManager.getInstance().flush();String cookies=CookieManager.getInstance().getCookie("https://api-v2.soundcloud.com/");
     if(cookies==null||!java.util.regex.Pattern.compile("(?:^|;\\s*)datadome=[^;\\s]+").matcher(cookies).find()){stopped=true;message("API_COOKIE_MISSING",L10n.t("Получен ответ проверки, но cookie для нативного API не появился. Лайк не отправлен. Вернитесь в плеер и сообщите этот код.","Verification responded, but the native API cookie was missing. Like was not sent. Return to the player."));return;}
     Session.rememberBrowser(NativeVerificationActivity.this,web.getSettings().getUserAgentString());received=true;showing=false;handler.removeCallbacksAndMessages(null);
     if(web!=null)web.setVisibility(View.GONE);
     if(doneMark!=null){doneMark.setPadding(0,d(32),0,d(16));doneMark.setVisibility(View.VISIBLE);}
     styleButton(back,true);
     message("PROVIDER_RESPONSE_RECEIVED",L10n.t("Ответ проверки получен, cookie доступен API. Это ещё не подтверждение лайка. Вернитесь в плеер и нажмите сердечко один раз: запрос пойдёт нативно.","Verification passed and cookie is ready for the API. Return to the player and tap the heart once to send the like natively."));
     back.setText(L10n.t("Вернуться и проверить нативный лайк","Return and retry native like"));return;
    }
   }catch(Exception ignored){}
   handler.postDelayed(poll,500);
  });
 }};
 @Override protected void onDestroy(){closed=true;url="";cipher="";handler.removeCallbacksAndMessages(null);if(web!=null){web.stopLoading();web.destroy();web=null;}super.onDestroy();}
}
