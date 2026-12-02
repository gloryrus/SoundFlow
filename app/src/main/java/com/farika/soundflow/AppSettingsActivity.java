package com.farika.soundflow;
import android.content.*;import android.os.*;import android.view.*;import android.widget.*;
public final class AppSettingsActivity extends FlowActivity {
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
  SoundFlowUi.gap(root,18);

  root.addView(SoundFlowUi.text(this,"SoundFlow · "+Motion.version(this),14,SoundFlowUi.MUTED,false));
  SoundFlowUi.gap(root,12);
  root.addView(SoundFlowUi.button(this,L10n.t("Лицензии и исходники","Licenses & source code"),false,this::notices));
  Motion.enter(root);
 }
 private int d(int value){return SoundFlowUi.dp(this,value);}
 private void notices(){startActivity(new Intent(this,LicensesActivity.class));}
}
