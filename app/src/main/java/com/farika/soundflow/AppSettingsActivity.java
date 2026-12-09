package com.farika.soundflow;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AppSettingsActivity extends FlowActivity {
 private final ExecutorService io=Executors.newSingleThreadExecutor();
 private TextView updateStatus,checkBtn;
 private boolean checkingUpdate,downloadingUpdate;
 private File pendingInstallApk;

 protected void onCreate(Bundle b){
  super.onCreate(b);
  LinearLayout root=SoundFlowUi.column(this);
  root.setBackgroundColor(SoundFlowUi.BG);
  root.setPadding(d(20),d(12),d(20),d(20));
  if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets s=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(s.left+d(20),s.top+d(12),s.right+d(20),s.bottom+d(20));return i;});
  ScrollView container=new ScrollView(this);
  container.setVerticalScrollBarEnabled(false);
  container.setHorizontalScrollBarEnabled(false);
  container.setFillViewport(true);
  container.setBackgroundColor(SoundFlowUi.BG);
  container.addView(root);
  setContentView(container);

  LinearLayout bar=new LinearLayout(this);
  bar.setGravity(Gravity.CENTER_VERTICAL);
  bar.addView(SoundFlowUi.backButton(this,this::finish),new LinearLayout.LayoutParams(d(44),d(44)));
  TextView title=SoundFlowUi.text(this,L10n.t("Настройки","Settings"),28,SoundFlowUi.TEXT,true);
  title.setPadding(d(16),0,0,0);
  bar.addView(title);
  root.addView(bar);
  SoundFlowUi.gap(root,20);

  LinearLayout themes=SoundFlowUi.card(this);
  themes.addView(SoundFlowUi.text(this,L10n.t("Оформление","Appearance"),20,SoundFlowUi.TEXT,true));
  SoundFlowUi.gap(themes,6);
  themes.addView(SoundFlowUi.text(this,L10n.t("Тема приложения","App theme"),14,SoundFlowUi.MUTED,false));
  SoundFlowUi.gap(themes,6);
  RadioGroup modes=new RadioGroup(this);
  String[] modeIds={"system","light","dark"},modeNames={L10n.t("Как в системе","System default"),L10n.t("Светлая","Light"),L10n.t("Тёмная","Dark")};
  for(int n=0;n<modeIds.length;n++){
   final String mode=modeIds[n];
   RadioButton choice=new RadioButton(this);
   choice.setText(modeNames[n]);
   choice.setTextColor(SoundFlowUi.TEXT);
   choice.setTextSize(16);
   choice.setMinHeight(d(48));
   choice.setButtonTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.ACCENT));
   choice.setId(View.generateViewId());
   modes.addView(choice);
   choice.setChecked(mode.equals(SoundFlowUi.theme(this)));
   choice.setOnClickListener(v->{if(!mode.equals(SoundFlowUi.theme(this))){getSharedPreferences("appearance",0).edit().putString("theme",mode).commit();recreate();}});
  }
  themes.addView(modes);
  root.addView(themes);
  SoundFlowUi.gap(root,14);

  LinearLayout card=SoundFlowUi.card(this);
  card.addView(SoundFlowUi.text(this,L10n.t("Сеть и загрузки","Network & downloads"),20,SoundFlowUi.TEXT,true));
  SoundFlowUi.gap(card,12);
  Switch wifi=new Switch(this);
  SoundFlowUi.tint(wifi);
  wifi.setText(L10n.t("Только Wi-Fi","Wi-Fi only"));
  wifi.setTextSize(16);
  wifi.setTextColor(SoundFlowUi.TEXT);
  wifi.setChecked(AutoDownloads.wifi(this));
  card.addView(wifi);
  SoundFlowUi.gap(card,10);
  card.addView(SoundFlowUi.text(this,L10n.t("Для автозагрузки выбранных списков. При выключении разрешается мобильная сеть.","For auto-downloading selected lists. When off, mobile data is allowed."),14,SoundFlowUi.MUTED,false));
  wifi.setOnCheckedChangeListener((v,on)->{AutoDownloads.wifi(this,on);AutoDownloads.kick(this);});
  SoundFlowUi.gap(card,14);
  card.addView(SoundFlowUi.button(this,L10n.t("Открыть загрузки","Open downloads"),false,()->startActivity(new Intent(this,AutoDownloadActivity.class))));
  root.addView(card);
  SoundFlowUi.gap(root,14);

  LinearLayout transitionCard=SoundFlowUi.card(this);
  transitionCard.addView(SoundFlowUi.text(this,L10n.t("Плавное переключение треков","Smooth track transitions"),20,SoundFlowUi.TEXT,true));
  SoundFlowUi.gap(transitionCard,6);
  transitionCard.addView(SoundFlowUi.text(this,L10n.t("Мягкое затухание и плавный переход (кроссфейд) при смене треков.","Gentle fade-out and crossfade when switching tracks."),14,SoundFlowUi.MUTED,false));
  SoundFlowUi.gap(transitionCard,12);
  LinearLayout cfRow=new LinearLayout(this);
  cfRow.setOrientation(LinearLayout.HORIZONTAL);
  final int[] cfValues={0,2,4,6};
  final String[] cfLabels={L10n.t("Выкл","Off"),L10n.t("2 с","2s"),L10n.t("4 с","4s"),L10n.t("6 с","6s")};
  final TextView[] cfChips=new TextView[cfValues.length];
  final Runnable styleCf=()->{
   int cur=PlaybackService.crossfadeSeconds(this);
   for(int i=0;i<cfValues.length;i++){
    boolean sel=cur==cfValues[i];
    cfChips[i].setTextColor(sel?(SoundFlowUi.light?0xffffffff:0xff0b172a):SoundFlowUi.TEXT);
    cfChips[i].setBackground(SoundFlowUi.shape(this,sel?SoundFlowUi.ACCENT:SoundFlowUi.RAISED,18));
   }
  };
  for(int i=0;i<cfValues.length;i++){
   final int sec=cfValues[i];
   TextView chip=SoundFlowUi.chip(this,cfLabels[i],PlaybackService.crossfadeSeconds(this)==sec,()->{
    PlaybackService.setCrossfadeSeconds(this,sec);
    styleCf.run();
   });
   chip.setPadding(0,0,0,0);
   cfChips[i]=chip;
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,d(40),1);
   if(i>0)lp.leftMargin=d(6);
   cfRow.addView(chip,lp);
  }
  styleCf.run();
  transitionCard.addView(cfRow);
  root.addView(transitionCard);
  SoundFlowUi.gap(root,20);

  root.addView(SoundFlowUi.text(this,L10n.t("Звук","Audio"),20,SoundFlowUi.TEXT,true));
  SoundFlowUi.gap(root,8);
  root.addView(EqualizerPanel.create(this));
  SoundFlowUi.gap(root,16);

  LinearLayout appearance=SoundFlowUi.card(this);
  appearance.addView(SoundFlowUi.text(this,L10n.t("Интерфейс","Interface"),20,SoundFlowUi.TEXT,true));
  SoundFlowUi.gap(appearance,10);
  Switch motion=new Switch(this);
  SoundFlowUi.tint(motion);
  motion.setText(L10n.t("Анимации","Animations"));
  motion.setTextSize(16);
  motion.setTextColor(SoundFlowUi.TEXT);
  motion.setChecked(getSharedPreferences("appearance",0).getBoolean("motion",true));
  appearance.addView(motion);
  SoundFlowUi.gap(appearance,6);
  appearance.addView(SoundFlowUi.text(this,L10n.t("Плавные переходы, отклик кнопок и живая волна плеера.","Smooth transitions, button feedback, and live player visualizer."),14,SoundFlowUi.MUTED,false));
  motion.setOnCheckedChangeListener((v,on)->{getSharedPreferences("appearance",0).edit().putBoolean("motion",on).apply();Motion.refresh(root);Motion.enter(appearance);});
  root.addView(appearance);
  SoundFlowUi.gap(root,14);

  LinearLayout updates=SoundFlowUi.card(this);
  updates.addView(SoundFlowUi.text(this,L10n.t("Обновления","Updates"),20,SoundFlowUi.TEXT,true));
  SoundFlowUi.gap(updates,6);
  updateStatus=SoundFlowUi.text(this,L10n.t("Текущая версия: ","Current version: ")+Motion.version(this),14,SoundFlowUi.MUTED,false);
  updates.addView(updateStatus);
  SoundFlowUi.gap(updates,12);
  checkBtn=SoundFlowUi.button(this,L10n.t("Проверить обновления","Check for updates"),true,this::checkUpdates);
  updates.addView(checkBtn);
  root.addView(updates);
  SoundFlowUi.gap(root,18);

  root.addView(SoundFlowUi.text(this,"SoundFlow · "+Motion.version(this),14,SoundFlowUi.MUTED,false));
  SoundFlowUi.gap(root,12);
  root.addView(SoundFlowUi.button(this,L10n.t("Лицензии и исходники","Licenses & source code"),false,this::notices));
  Motion.enter(root);
 }

 private void checkUpdates(){
  if(checkingUpdate||downloadingUpdate)return;
  checkingUpdate=true;
  updateStatus.setText(L10n.t("Проверяем GitHub Releases…","Checking GitHub Releases…"));
  checkBtn.setEnabled(false);
  io.execute(()->{
   try{
    AppUpdater.Release latest=AppUpdater.checkLatest(this);
    String current=Motion.version(this);
    boolean newer=AppUpdater.isNewer(latest.version,current);
    runOnUiThread(()->{
     checkingUpdate=false;
     if(isFinishing()||isDestroyed())return;
     checkBtn.setEnabled(true);
     if(!newer){
      updateStatus.setText(L10n.t("Установлена последняя версия (","You are on the latest version (")+current+").");
      return;
     }
     updateStatus.setText(L10n.t("Доступна новая версия: ","New version available: ")+latest.version);
     showUpdateDialog(latest);
    });
   }catch(Exception e){
    String m=e.getMessage();
    runOnUiThread(()->{
     checkingUpdate=false;
     if(isFinishing()||isDestroyed())return;
     checkBtn.setEnabled(true);
     updateStatus.setText(m!=null&&!m.isEmpty()&&m.length()<=140?m:L10n.t("Не удалось проверить обновления. Проверьте сеть.","Could not check for updates. Check your connection."));
    });
   }
  });
 }

 private void showUpdateDialog(AppUpdater.Release rel){
  StringBuilder msg=new StringBuilder();
  msg.append(L10n.t("Версия ","Version ")).append(rel.version);
  if(rel.apkSize>0)msg.append(" · ").append(AppUpdater.formatBytes(rel.apkSize));
  if(!rel.notes.isEmpty())msg.append("\n\n").append(rel.notes.length()>700?rel.notes.substring(0,700)+"…":rel.notes);
  AlertDialog.Builder dlg=new AlertDialog.Builder(this)
   .setTitle(L10n.t("Доступно обновление SoundFlow","SoundFlow update available"))
   .setMessage(msg.toString())
   .setNegativeButton(L10n.t("Позже","Later"),null)
   .setNeutralButton(L10n.t("Открыть GitHub","Open GitHub"),(d,w)->openExternal(rel.htmlUrl));
  if(!rel.apkUrl.isEmpty()){
   dlg.setPositiveButton(L10n.t("Скачать и установить","Download & install"),(d,w)->downloadUpdate(rel));
  }
  dlg.show();
 }

 private void downloadUpdate(AppUpdater.Release rel){
  if(downloadingUpdate)return;
  downloadingUpdate=true;
  final AtomicBoolean cancelled=new AtomicBoolean(false);
  LinearLayout box=SoundFlowUi.column(this);
  box.setPadding(d(24),d(16),d(24),d(12));
  TextView label=SoundFlowUi.text(this,L10n.t("Подготовка загрузки…","Preparing download…"),14,SoundFlowUi.TEXT,false);
  ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  bar.setIndeterminate(true);bar.setMax(100);
  bar.setProgressTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.ACCENT));
  box.addView(label);SoundFlowUi.gap(box,10);box.addView(bar,new LinearLayout.LayoutParams(-1,d(8)));
  AlertDialog progressDialog=new AlertDialog.Builder(this)
   .setTitle(L10n.t("Скачивание SoundFlow ","Downloading SoundFlow ")+rel.version)
   .setView(box)
   .setCancelable(false)
   .setNegativeButton(L10n.t("Отмена","Cancel"),(d,w)->cancelled.set(true))
   .show();
  io.execute(()->{
   try{
    File apk=AppUpdater.downloadAndVerify(this,rel,(done,total)->runOnUiThread(()->{
     if(isFinishing()||isDestroyed()||!progressDialog.isShowing())return;
     if(total>0){
      int pct=(int)Math.min(100L,done*100L/total);
      bar.setIndeterminate(false);bar.setProgress(pct);
      label.setText(pct+"% · "+AppUpdater.formatBytes(done)+" / "+AppUpdater.formatBytes(total));
     }else{
      bar.setIndeterminate(true);
      label.setText(AppUpdater.formatBytes(done));
     }
    }),cancelled::get);
    runOnUiThread(()->{
     downloadingUpdate=false;
     if(progressDialog.isShowing())progressDialog.dismiss();
     if(isFinishing()||isDestroyed())return;
     updateStatus.setText(L10n.t("Обновление скачано: ","Update downloaded: ")+rel.version);
     installApk(apk);
    });
   }catch(Exception e){
    String m=e.getMessage();
    runOnUiThread(()->{
     downloadingUpdate=false;
     if(progressDialog.isShowing())progressDialog.dismiss();
     if(isFinishing()||isDestroyed())return;
     if(cancelled.get()||e instanceof InterruptedIOException){
      updateStatus.setText(L10n.t("Загрузка отменена","Download cancelled"));
      return;
     }
     String err=m!=null&&!m.isEmpty()&&m.length()<=160?m:L10n.t("Не удалось скачать обновление.","Could not download update.");
     updateStatus.setText(err);
     SoundFlowUi.notice(this,err);
    });
   }
  });
 }

 private void installApk(File apk){
  if(apk==null||!apk.isFile())return;
  if(Build.VERSION.SDK_INT>=26&&!getPackageManager().canRequestPackageInstalls()){
   pendingInstallApk=apk;
   new AlertDialog.Builder(this)
    .setTitle(L10n.t("Разрешите установку обновлений","Allow app updates"))
    .setMessage(L10n.t("Чтобы установить скачанный APK из SoundFlow, разрешите установку из этого источника в настройках Android.","To install the downloaded APK from SoundFlow, allow installs from this source in Android settings."))
    .setNegativeButton(L10n.t("Отмена","Cancel"),(d,w)->pendingInstallApk=null)
    .setPositiveButton(L10n.t("Открыть настройки","Open settings"),(d,w)->{
     try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}
     catch(ActivityNotFoundException ex){SoundFlowUi.notice(this,L10n.t("Откройте настройки безопасности Android вручную.","Open Android security settings manually."));}
    }).show();
   return;
  }
  pendingInstallApk=null;
  try{
   startActivity(AppUpdater.installIntent(this,apk));
  }catch(ActivityNotFoundException e){
   SoundFlowUi.notice(this,L10n.t("Не удалось открыть системный установщик APK.","Could not launch Android APK installer."));
  }
 }

 @Override protected void onResume(){
  super.onResume();
  if(pendingInstallApk!=null&&pendingInstallApk.isFile()&&Build.VERSION.SDK_INT>=26&&getPackageManager().canRequestPackageInstalls()){
   File apk=pendingInstallApk;pendingInstallApk=null;
   installApk(apk);
  }
 }

 @Override protected void onDestroy(){
  io.shutdownNow();
  super.onDestroy();
 }

 private void openExternal(String url){
  if(!AppUpdater.trustedUrl(url))return;
  try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
  catch(ActivityNotFoundException ignored){}
 }

 private int d(int value){return SoundFlowUi.dp(this,value);}
 private void notices(){startActivity(new Intent(this,LicensesActivity.class));}
}
