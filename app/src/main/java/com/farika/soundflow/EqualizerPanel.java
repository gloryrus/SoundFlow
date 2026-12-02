package com.farika.soundflow;
import android.app.*;import android.widget.*;import android.view.*;import java.util.*;
final class EqualizerPanel {
 private static AudioEqualizer eq(Activity a){PlaybackService s=PlaybackService.instance;return s==null?new AudioEqualizer(a):s.equalizer();}
 private static String dbShort(int n){if(n==0)return "0";return (n%100==0)?String.format(Locale.US,"%+.0f",n/100f):String.format(Locale.US,"%+.1f",n/100f);}
 private static String db(int n){return (n==0?"0":dbShort(n))+L10n.t(" дБ"," dB");}
 private static String balanceText(int value){return value==0?L10n.t("Баланс · центр","Balance · center"):L10n.t("Баланс · ","Balance · ")+(value<0?L10n.t("Л ","L "):L10n.t("П ","R "))+Math.abs(value)+"%";}
 interface Value{void set(int value);}
 private static SeekBar slider(Activity a,LinearLayout parent,String name,int value,int min,int max,Value change){
  TextView label=SoundFlowUi.text(a,name,13,SoundFlowUi.MUTED,false);
  parent.addView(label);
  SeekBar bar=new SeekBar(a);
  bar.setContentDescription(name);
  bar.setProgressTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.ACCENT));
  bar.setThumbTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.ACCENT));
  bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.RAISED));
  bar.setMax(max-min);
  bar.setProgress(value-min);
  parent.addView(bar,new LinearLayout.LayoutParams(-1,SoundFlowUi.dp(a,44)));
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar b){}
   public void onStopTrackingTouch(SeekBar b){}
   public void onProgressChanged(SeekBar b,int n,boolean user){if(user)change.set(n+min);}
  });
  return bar;
 }
 static View create(Activity a){
  LinearLayout card=SoundFlowUi.card(a);
  Switch toggle=new Switch(a);
  SoundFlowUi.tint(toggle);
  toggle.setText(L10n.t("Эквалайзер","Equalizer"));
  toggle.setTextColor(SoundFlowUi.TEXT);
  toggle.setTextSize(20);
  toggle.setMinHeight(SoundFlowUi.dp(a,48));
  toggle.setChecked(eq(a).enabled());
  card.addView(toggle);
  SoundFlowUi.gap(card,8);

  Spinner presets=new Spinner(a);
  presets.setBackgroundTintList(android.content.res.ColorStateList.valueOf(SoundFlowUi.ACCENT));
  ArrayAdapter<String> options=new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,presetNames()){
   public View getView(int pos,View old,ViewGroup parent){TextView v=(TextView)super.getView(pos,old,parent);v.setTextColor(SoundFlowUi.TEXT);v.setTextSize(15);v.setMinHeight(SoundFlowUi.dp(a,46));return v;}
   public View getDropDownView(int pos,View old,ViewGroup parent){TextView v=(TextView)super.getDropDownView(pos,old,parent);v.setTextColor(SoundFlowUi.TEXT);v.setBackgroundColor(SoundFlowUi.SURFACE);v.setMinHeight(SoundFlowUi.dp(a,46));return v;}
  };
  presets.setAdapter(options);
  presets.setContentDescription(L10n.t("Пресет эквалайзера","Equalizer preset"));
  card.addView(presets,new LinearLayout.LayoutParams(-1,SoundFlowUi.dp(a,46)));

  int initial=a.getSharedPreferences("equalizer",0).getInt("preset",-1);
  String customDesc=L10n.t("Пользовательская настройка частот","Custom frequency tuning");
  TextView presetDesc=SoundFlowUi.text(a,initial>=0&&initial<EqPresets.NAMES.length?EqPresets.description(initial):customDesc,13,SoundFlowUi.MUTED,false);
  presetDesc.setPadding(SoundFlowUi.dp(a,12),SoundFlowUi.dp(a,8),SoundFlowUi.dp(a,12),SoundFlowUi.dp(a,8));
  presetDesc.setBackground(SoundFlowUi.tonalCard(a,14));
  LinearLayout.LayoutParams pdp=new LinearLayout.LayoutParams(-1,-2);
  pdp.topMargin=SoundFlowUi.dp(a,6);
  pdp.bottomMargin=SoundFlowUi.dp(a,12);
  card.addView(presetDesc,pdp);

  final TextView preLabel=SoundFlowUi.text(a,L10n.t("Предусиление · ","Preamp · ")+db(eq(a).preamp()),14,SoundFlowUi.TEXT,true);
  card.addView(preLabel);
  SeekBar pre=slider(a,card,L10n.t("Громкость перед фильтрами","Gain before filters"),eq(a).preamp(),-1200,600,value->{
   AudioEqualizer e=eq(a);
   int rounded=Math.round(value/50f)*50;
   e.controls(rounded,e.balance(),e.width(),e.safe());
   preLabel.setText(L10n.t("Предусиление · ","Preamp · ")+db(rounded));
  });

  HorizontalScrollView scroll=new HorizontalScrollView(a);
  scroll.setVerticalScrollBarEnabled(false);
  scroll.setHorizontalScrollBarEnabled(false);
  scroll.setFillViewport(true);
  scroll.setBackground(SoundFlowUi.shape(a,SoundFlowUi.BG,20));
  scroll.setClipToOutline(true);
  LinearLayout columns=new LinearLayout(a);
  columns.setPadding(SoundFlowUi.dp(a,4),SoundFlowUi.dp(a,12),SoundFlowUi.dp(a,4),SoundFlowUi.dp(a,12));
  final ArrayList<VerticalFader> faders=new ArrayList<>();
  final ArrayList<TextView> values=new ArrayList<>();
  int[] frequencies=eq(a).frequencies();
  for(int frequency:frequencies){
   LinearLayout band=SoundFlowUi.column(a);
   band.setGravity(Gravity.CENTER);
   String label=frequency>=1000000?String.format(Locale.US,"%dk",frequency/1000000):""+(frequency/1000);
   TextView value=SoundFlowUi.text(a,dbShort(eq(a).gain(frequency)),12,SoundFlowUi.MUTED,false);
   values.add(value);
   band.addView(value);
   VerticalFader fader=new VerticalFader(a,label+L10n.t(" Гц"," Hz"),eq(a).gain(frequency),gain->{
    eq(a).gain(frequency,gain);
    value.setText(dbShort(gain));
    a.getSharedPreferences("equalizer",0).edit().putInt("preset",-1).apply();
    presets.setSelection(0);
    presetDesc.setText(customDesc);
   });
   fader.setEnabled(toggle.isChecked());
   faders.add(fader);
   band.addView(fader,new LinearLayout.LayoutParams(-1,SoundFlowUi.dp(a,172)));
   band.addView(SoundFlowUi.text(a,label,13,SoundFlowUi.TEXT,true));
   LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,-2,1);
   bp.width=SoundFlowUi.dp(a,48);
   columns.addView(band,bp);
  }
  scroll.addView(columns,new HorizontalScrollView.LayoutParams(-1,-2));
  LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2);
  sp.topMargin=SoundFlowUi.dp(a,6);
  sp.bottomMargin=SoundFlowUi.dp(a,12);
  card.addView(scroll,sp);

  TextView balanceLabel=SoundFlowUi.text(a,balanceText(eq(a).balance()),14,SoundFlowUi.TEXT,true);
  card.addView(balanceLabel);
  SeekBar balance=slider(a,card,L10n.t("Левый ↔ правый канал","Left ↔ right channel"),eq(a).balance(),-100,100,value->{
   AudioEqualizer e=eq(a);
   e.controls(e.preamp(),value,e.width(),e.safe());
   balanceLabel.setText(balanceText(value));
  });

  TextView widthLabel=SoundFlowUi.text(a,L10n.t("Стерео · ","Stereo · ")+eq(a).width()+"%",14,SoundFlowUi.TEXT,true);
  card.addView(widthLabel);
  SeekBar width=slider(a,card,L10n.t("Ширина: моно — широкое стерео","Width: mono — wide stereo"),eq(a).width(),0,150,value->{
   AudioEqualizer e=eq(a);
   e.controls(e.preamp(),e.balance(),value,e.safe());
   widthLabel.setText(L10n.t("Стерео · ","Stereo · ")+value+"%");
  });

  Switch safe=new Switch(a);
  SoundFlowUi.tint(safe);
  safe.setText(L10n.t("Автозапас громкости","Auto headroom"));
  safe.setTextSize(16);
  safe.setTextColor(SoundFlowUi.TEXT);
  safe.setMinHeight(SoundFlowUi.dp(a,48));
  safe.setChecked(eq(a).safe());
  safe.setOnCheckedChangeListener((v,on)->{AudioEqualizer e=eq(a);e.controls(e.preamp(),e.balance(),e.width(),on);});
  card.addView(safe);
  SoundFlowUi.gap(card,6);
  card.addView(SoundFlowUi.text(a,L10n.t("Компенсирует пиковое усиление полос без лишней потери громкости. Баланс и ширина действуют на стереозаписи.","Compensates peak band boost without unnecessary loudness drop. Balance and width apply to stereo tracks."),13,SoundFlowUi.MUTED,false));

  presets.setSelection(Math.max(0,Math.min(EqPresets.NAMES.length,initial+1)));
  presets.post(()->presets.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   public void onNothingSelected(AdapterView<?> p){}
   public void onItemSelected(AdapterView<?> p,View v,int index,long id){
    if(index==0){presetDesc.setText(customDesc);return;}
    int presetIndex=index-1;
    presetDesc.setText(EqPresets.description(presetIndex));
    if(a.getSharedPreferences("equalizer",0).getInt("preset",-1)==presetIndex)return;
    int[] gains=EqPresets.gains(presetIndex);
    int preVal=EqPresets.preamp(presetIndex);
    int widthVal=EqPresets.width(presetIndex);
    AudioEqualizer e=eq(a);
    e.enable(true);
    toggle.setChecked(true);
    for(int i=0;i<gains.length;i++){
     e.gain(frequencies[i],gains[i]);
     faders.get(i).gain(gains[i]);
     values.get(i).setText(dbShort(gains[i]));
    }
    e.controls(preVal,e.balance(),widthVal,e.safe());
    pre.setProgress(preVal+1200);
    preLabel.setText(L10n.t("Предусиление · ","Preamp · ")+db(preVal));
    width.setProgress(widthVal);
    widthLabel.setText(L10n.t("Стерео · ","Stereo · ")+widthVal+"%");
    a.getSharedPreferences("equalizer",0).edit().putInt("preset",presetIndex).apply();
   }
  }));

  toggle.setOnCheckedChangeListener((v,on)->{eq(a).enable(on);for(VerticalFader f:faders)f.setEnabled(on);});
  SoundFlowUi.gap(card,14);
  card.addView(SoundFlowUi.button(a,L10n.t("Сбросить настройки звука","Reset audio settings"),false,()->{
   eq(a).reset();
   for(int i=0;i<faders.size();i++){faders.get(i).gain(0);values.get(i).setText("0");}
   pre.setProgress(1200);
   balance.setProgress(100);
   width.setProgress(100);
   safe.setChecked(true);
   preLabel.setText(L10n.t("Предусиление · 0 дБ","Preamp · 0 dB"));
   balanceLabel.setText(balanceText(0));
   widthLabel.setText(L10n.t("Стерео · 100%","Stereo · 100%"));
   presetDesc.setText(EqPresets.description(0));
   a.getSharedPreferences("equalizer",0).edit().putInt("preset",0).apply();
   presets.setSelection(1);
  }));
  return card;
 }
 private static String[] presetNames(){String[] src=EqPresets.localizedNames();String[] names=new String[src.length+1];names[0]=L10n.t("Свой","Custom");System.arraycopy(src,0,names,1,src.length);return names;}
 static void show(Activity a){ScrollView scroll=new ScrollView(a);scroll.setVerticalScrollBarEnabled(false);scroll.setHorizontalScrollBarEnabled(false);scroll.addView(create(a));new AlertDialog.Builder(a).setTitle(L10n.t("Настройка звука","Audio settings")).setView(scroll).setPositiveButton(L10n.t("Готово","Done"),null).show();}
}
