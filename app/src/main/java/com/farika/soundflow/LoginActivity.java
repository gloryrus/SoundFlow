package com.farika.soundflow;

import android.app.*;
import android.content.*;
import android.net.http.SslError;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Credentials are handled by the official page. No JS bridge, script or password access. */
public class LoginActivity extends FlowActivity {
 private WebView web;private TextView status;private ProgressBar pageProgress,verifyProgress;
 private boolean checking,confirming,waiting;private volatile boolean done;private boolean webReady;
 private String lastClient="",lastCheck="NOT_STARTED",pageError="NONE",source="NONE";private int apiRequests,authHeaders;private boolean cookieFound;
 private final ArrayDeque<Candidate> queue=new ArrayDeque<>();private final LinkedHashSet<String> attempted=new LinkedHashSet<>();
 private final Handler handler=new Handler(Looper.getMainLooper());private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private static final class Candidate {final String auth,client,source;Candidate(String a,String c,String s){auth=a;client=c;source=s;}}
 private final Runnable poll=new Runnable(){public void run(){scanCookies();if(!done)handler.postDelayed(this,2000);}};

 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  LinearLayout root=SoundFlowUi.column(this);
  root.setBackgroundColor(SoundFlowUi.BG);
  if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,insets)->{
   android.graphics.Insets b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   v.setPadding(b.left,b.top,b.right,b.bottom);
   return insets;
  });

  // Modern Pixel top bar
  LinearLayout bar=new LinearLayout(this);
  bar.setGravity(Gravity.CENTER_VERTICAL);
  bar.setPadding(dp(14),dp(10),dp(14),dp(8));
  bar.addView(SoundFlowUi.backButton(this,this::finish),new LinearLayout.LayoutParams(dp(44),dp(44)));
  LinearLayout titleCol=SoundFlowUi.column(this);
  titleCol.setPadding(dp(12),0,dp(8),0);
  TextView title=SoundFlowUi.text(this,L10n.t("Вход в SoundCloud","Sign in to SoundCloud"),19,SoundFlowUi.TEXT,true);
  title.setMaxLines(1);
  title.setEllipsize(TextUtils.TruncateAt.END);
  TextView subtitle=SoundFlowUi.text(this,L10n.t("Официальная страница · безопасно","Official page · secure"),12,SoundFlowUi.MUTED,false);
  subtitle.setMaxLines(1);
  subtitle.setEllipsize(TextUtils.TruncateAt.END);
  titleCol.addView(title);
  titleCol.addView(subtitle);
  bar.addView(titleCol,new LinearLayout.LayoutParams(0,-2,1));
  TextView ready=SoundFlowUi.chip(this,L10n.t("Готово","Done"),true,this::ready);
  bar.addView(ready,new LinearLayout.LayoutParams(-2,dp(40)));
  root.addView(bar);

  // Tonal status banner card
  LinearLayout banner=new LinearLayout(this);
  banner.setGravity(Gravity.CENTER_VERTICAL);
  banner.setPadding(dp(14),dp(10),dp(14),dp(10));
  banner.setBackground(SoundFlowUi.tonalCard(this,18));
  verifyProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleSmall);
  verifyProgress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.ACCENT));
  verifyProgress.setVisibility(View.GONE);
  LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(dp(18),dp(18));
  vp.rightMargin=dp(10);
  banner.addView(verifyProgress,vp);
  status=SoundFlowUi.text(this,L10n.t("Войдите в свой аккаунт SoundCloud — сессия подключится автоматически.","Sign in to your SoundCloud account — your session will connect automatically."),13,SoundFlowUi.TEXT,false);
  status.setMaxLines(3);
  banner.addView(status,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2);
  bp.setMargins(dp(14),dp(2),dp(14),dp(10));
  root.addView(banner,bp);

  // Rounded WebView surface card
  FrameLayout webCard=new FrameLayout(this);
  webCard.setBackground(SoundFlowUi.surfaceCard(this,22));
  webCard.setClipToOutline(true);
  LinearLayout webCol=SoundFlowUi.column(this);
  pageProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  pageProgress.setMax(100);
  pageProgress.setProgress(0);
  pageProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.ACCENT));
  pageProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.RAISED));
  pageProgress.setVisibility(View.GONE);
  webCol.addView(pageProgress,new LinearLayout.LayoutParams(-1,dp(3)));

  try{
   web=new WebView(this);
   webReady=true;
   webCol.addView(web,new LinearLayout.LayoutParams(-1,0,1));
  }catch(RuntimeException unavailable){
   pageError="WEBVIEW_UNAVAILABLE";
   LinearLayout fallbackBox=SoundFlowUi.column(this);
   fallbackBox.setGravity(Gravity.CENTER);
   fallbackBox.setPadding(dp(24),dp(32),dp(24),dp(24));
   TextView fallbackTitle=SoundFlowUi.text(this,L10n.t("WebView недоступен","WebView unavailable"),18,SoundFlowUi.TEXT,true);
   fallbackTitle.setGravity(Gravity.CENTER);
   TextView fallback=SoundFlowUi.text(this,L10n.t("Установите или обновите Android System WebView и откройте вход заново.","Install or update Android System WebView and reopen sign-in."),14,SoundFlowUi.MUTED,false);
   fallback.setGravity(Gravity.CENTER);
   fallbackBox.addView(fallbackTitle);
   SoundFlowUi.gap(fallbackBox,8);
   fallbackBox.addView(fallback);
   webCol.addView(fallbackBox,new LinearLayout.LayoutParams(-1,0,1));
   setStatus(L10n.t("Компонент входа недоступен.","Sign-in component is unavailable."),false);
  }
  webCard.addView(webCol,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(-1,0,1);
  wp.setMargins(dp(10),0,dp(10),dp(10));
  root.addView(webCard,wp);

  setContentView(root);
  Motion.enter(root);
  if(!webReady)return;

  WebSettings s=web.getSettings();
  s.setUserAgentString(AccountBrowserProfile.desktop(s.getUserAgentString()));
  Session.rememberBrowser(this,s.getUserAgentString());
  s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);
  s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);
  CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,true);
  web.setWebChromeClient(new WebChromeClient(){
   @Override public void onProgressChanged(WebView view,int newProgress){
    if(pageProgress==null)return;
    pageProgress.setProgress(newProgress);
    pageProgress.setVisibility(newProgress>=100?View.GONE:View.VISIBLE);
   }
  });
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){if(!r.isForMainFrame())return false;boolean ok=AuthCapture.site(r.getUrl().toString());if(!ok)setStatus(L10n.t("Этот переход недоступен. Используйте вход по email на сайте SoundCloud.","This redirect is blocked. Sign in with email on the SoundCloud page."),false);return !ok;}
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){observe(r);return null;}
   @Override public void onPageFinished(WebView v,String url){CookieManager.getInstance().flush();scanCookies();}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();pageError="TLS_ERROR";setStatus(L10n.t("Ошибка сертификата. Соединение остановлено.","Certificate error. Connection stopped."),false);}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){pageError="WEBVIEW_"+e.getErrorCode();setStatus(L10n.t("Страница недоступна. Проверьте подключение к интернету.","Page unavailable. Check your internet connection."),false);}}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame())pageError="HTTP_"+e.getStatusCode();}
  });
  try{ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient(){@Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){observe(r);return null;}});}catch(UnsupportedOperationException unavailable){}
  web.loadUrl("https://soundcloud.com/signin");
  handler.postDelayed(poll,2000);
 }

 private void setStatus(String message,boolean busy){
  if(status!=null)status.setText(message);
  if(verifyProgress!=null)verifyProgress.setVisibility(busy?View.VISIBLE:View.GONE);
 }
 private int dp(int n){return SoundFlowUi.dp(this,n);}
 /** Observe only first-party API headers, without modifying or replaying website requests. */
 private void observe(WebResourceRequest r){String url=r.getUrl().toString();if(done||!AuthCapture.api(url))return;final String auth=AuthCapture.header(r.getRequestHeaders()),client=AuthCapture.client(url);handler.post(()->{if(done)return;apiRequests++;if(!client.isEmpty())lastClient=client;if(!auth.isEmpty()){authHeaders++;offer(auth,client.isEmpty()?lastClient:client,"API_HEADER");}});}
 private void scanCookies(){if(done||web==null)return;ArrayList<String> urls=new ArrayList<>();String current=web.getUrl();if(AuthCapture.site(current))urls.add(current);Collections.addAll(urls,"https://soundcloud.com/","https://www.soundcloud.com/","https://m.soundcloud.com/","https://secure.soundcloud.com/","https://api-auth.soundcloud.com/","https://api-v2.soundcloud.com/");
  for(String url:urls){String auth=AuthCapture.cookie(CookieManager.getInstance().getCookie(url));if(!auth.isEmpty()){cookieFound=true;offer(auth,lastClient,"COOKIE");}}
 }
 private void offer(String auth,String client,String from){if(done||confirming)return;String key=auth+"|"+client;if(attempted.contains(key)||queue.size()>=12)return;for(Candidate c:queue)if(c.auth.equals(auth)&&c.client.equals(client))return;queue.add(new Candidate(auth,client,from));next();}
 private void next(){if(done||checking||confirming||queue.isEmpty())return;Candidate c=queue.removeFirst();String key=c.auth+"|"+c.client;if(attempted.size()>=32)return;attempted.add(key);checking=true;source=c.source;setStatus(L10n.t("Проверяем аккаунт SoundCloud…","Verifying SoundCloud account…"),true);lastCheck="CHECKING";
  worker.execute(()->{try{ScApi verifier=createVerifier(c.auth,c.client);JSONObject me=verifier.me();Candidate confirmed=new Candidate(c.auth,verifier.effectiveClient(),c.source);if(me.optLong("id",0)<=0)throw new org.json.JSONException("Missing account id");handler.post(()->{if(done||isFinishing())return;checking=false;confirming=true;lastCheck="HTTP_200";setStatus(L10n.t("Подключаем аккаунт…","Connecting account…"),true);save(confirmed,me);});}
   catch(Exception e){final String result=errorCode(e);handler.post(()->{if(done)return;checking=false;lastCheck=result;setStatus(L10n.t("Сессия найдена, но SoundCloud её не подтвердил ("+result+"). Нажмите «Готово» для повтора.","Session found, but SoundCloud did not confirm it ("+result+"). Tap Done to retry."),false);next();});}});
 }
 protected ScApi createVerifier(String auth,String client){return new ScApi(this,auth,client);}
 private void save(Candidate c,JSONObject me){try{String previous=getSharedPreferences("profile",0).getString("id","");if(!previous.isEmpty()&&!previous.equals(me.optString("id"))){confirming=false;setStatus(L10n.t("Это другой аккаунт. Сначала выйдите из прежнего аккаунта в настройках профиля.","This is a different account. Sign out of the previous account in profile settings first."),false);return;}Session.put(this,c.auth,c.client);getSharedPreferences("profile",0).edit().putString("id",me.optString("id")).putString("name",me.optString("username","SoundCloud")).apply();if(!c.client.isEmpty())getSharedPreferences("web_config",0).edit().putString("id",c.client).putLong("at",System.currentTimeMillis()).apply();done=true;CookieManager.getInstance().flush();setResult(RESULT_OK);finish();}catch(Exception e){confirming=false;lastCheck="STORE_ERROR";setStatus(L10n.t("Не удалось сохранить сессию. Попробуйте ещё раз.","Could not save session. Please try again."),false);}}
 private void ready(){if(!webReady){setStatus(L10n.t("Компонент входа недоступен.","Sign-in component is unavailable."),false);return;}if(done||confirming)return;if(checking){setStatus(L10n.t("Идёт проверка сессии…","Checking session…"),true);return;}attempted.clear();scanCookies();if(checking)return;openLibrary();}
 private void openLibrary(){if(!webReady)return;if(done||checking||confirming)return;waiting=true;setStatus(L10n.t("Открываем библиотеку сайта, чтобы обнаружить сессию…","Opening your SoundCloud library to detect the session…"),true);web.loadUrl("https://soundcloud.com/you/likes");handler.postDelayed(()->{if(done||checking||confirming||!waiting)return;waiting=false;setStatus(L10n.t("Если вход выполнен, но подключения нет, проверьте сеть и нажмите «Готово» ещё раз.","If you signed in but did not connect, check your network and tap Done again."),false);},12000);}
 private static String errorCode(Exception e){if(e instanceof ScApi.ApiError)return "HTTP_"+((ScApi.ApiError)e).status;if(e instanceof java.net.SocketTimeoutException)return "TIMEOUT";if(e instanceof javax.net.ssl.SSLException)return "TLS_ERROR";if(e instanceof java.net.UnknownHostException)return "DNS_ERROR";if(e instanceof org.json.JSONException)return "PARSE_ERROR";return "NETWORK_ERROR";}
 @Override protected void onDestroy(){done=true;handler.removeCallbacksAndMessages(null);queue.clear();attempted.clear();worker.shutdownNow();if(webReady)try{ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient(){public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){return null;}});}catch(UnsupportedOperationException unavailable){}if(web!=null){web.stopLoading();web.destroy();web=null;}super.onDestroy();}
 @SuppressWarnings("deprecation")
 @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
}
