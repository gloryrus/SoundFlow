package com.farika.soundflow;
import android.content.*;
import android.content.res.*;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.List;
import java.util.function.Consumer;

final class SoundFlowUi {
 static void notice(Context context,CharSequence message){
  if(!(context instanceof android.app.Activity))return;
  android.app.Activity activity=(android.app.Activity)context;
  if(activity.isFinishing()||activity.isDestroyed())return;
  ViewGroup root=activity.findViewById(android.R.id.content);
  TextView status=root.findViewWithTag("inline-status");
  if(status==null){
   LinearLayout column=findColumn(root);
   if(column==null)return;
   status=text(context,"",14,MUTED,false);
   status.setTag("inline-status");
   status.setMaxLines(3);
   status.setPadding(dp(context,16),dp(context,6),dp(context,16),dp(context,6));
   column.addView(status,Math.min(1,column.getChildCount()),new LinearLayout.LayoutParams(-1,-2));
  }
  status.setText(message);
  status.setVisibility(message==null||message.length()==0?View.GONE:View.VISIBLE);
 }
 private static LinearLayout findColumn(View v){
  if(v instanceof LinearLayout&&((LinearLayout)v).getOrientation()==LinearLayout.VERTICAL)return (LinearLayout)v;
  if(v instanceof ViewGroup){
   ViewGroup g=(ViewGroup)v;
   for(int i=0;i<g.getChildCount();i++){LinearLayout found=findColumn(g.getChildAt(i));if(found!=null)return found;}
  }
  return null;
 }
 static int BG=0xff0b0e14,SURFACE=0xff151a24,RAISED=0xff202838,TONAL=0xff24344f,TEXT=0xffeef2fa,MUTED=0xff9aa7be,ACCENT=0xff9ec5ff,ERROR=0xfff2b8b5;
 static boolean light;
 static String theme(Context c){return c.getSharedPreferences("appearance",0).getString("theme","system");}
 static boolean isLight(Context c){
  String mode=theme(c);
  return "light".equals(mode)||"system".equals(mode)&&(c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)!=Configuration.UI_MODE_NIGHT_YES;
 }
 static void palette(Context c){
  light=isLight(c);
  BG=light?0xfff5f7fc:0xff0b0e14;
  SURFACE=light?0xffffffff:0xff151a24;
  RAISED=light?0xffe7eef9:0xff202838;
  TONAL=light?0xffd2e3fc:0xff24344f;
  TEXT=light?0xff182339:0xffeef2fa;
  MUTED=light?0xff56647a:0xff9aa7be;
  ACCENT=light?0xff1a56c4:0xff9ec5ff;
  ERROR=light?0xffb3261e:0xfff2b8b5;
 }
 static GradientDrawable hero(Context c){
  GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,light?new int[]{0xffe3eeff,0xffedf3ff,0xfff6f9ff}:new int[]{0xff1b2b47,0xff1c253b,0xff131926});
  d.setCornerRadius(dp(c,28));
  d.setStroke(dp(c,1),light?0x1a1a56c4:0x1e9ec5ff);
  return d;
 }
 static void tint(Switch v){
  int[][] states={new int[]{android.R.attr.state_checked},new int[]{}};
  v.setThumbTintList(new ColorStateList(states,new int[]{ACCENT,MUTED}));
  v.setTrackTintList(new ColorStateList(states,new int[]{(ACCENT&0x00ffffff)|0x66000000,(MUTED&0x00ffffff)|0x44000000}));
 }
 static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
 static GradientDrawable shape(Context c,int color,int radius){
  GradientDrawable d=new GradientDrawable();
  d.setColor(color);
  d.setCornerRadius(dp(c,radius));
  return d;
 }
 static GradientDrawable surfaceCard(Context c,int radiusDp){
  GradientDrawable d=shape(c,SURFACE,radiusDp);
  d.setStroke(dp(c,1),light?0x14182339:0x14eef2fa);
  return d;
 }
 static GradientDrawable tonalCard(Context c,int radiusDp){
  GradientDrawable d=shape(c,TONAL,radiusDp);
  d.setStroke(dp(c,1),light?0x221a56c4:0x289ec5ff);
  return d;
 }
 static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
 static TextView text(Context c,String value,int size,int color,boolean bold){
  TextView v=new IconGlyph(c);
  v.setText(value);
  v.setTextSize(size);
  v.setTextColor(color);
  if(bold)v.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));
  return v;
 }
 static TextView button(Context c,String title,boolean primary,Runnable action){
  TextView v=text(c,title,15,primary?(light?0xffffffff:0xff0b172a):TEXT,true);
  v.setGravity(Gravity.CENTER);
  v.setPadding(dp(c,18),dp(c,11),dp(c,18),dp(c,11));
  v.setMinHeight(dp(c,46));
  int ripple=(ACCENT&0x00ffffff)|0x26000000;
  v.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),shape(c,primary?ACCENT:RAISED,24),null));
  v.setClickable(true);
  v.setFocusable(true);
  v.setOnClickListener(w->{Motion.pulse(v);action.run();});
  Motion.press(v);
  return v;
 }
 static TextView chip(Context c,String title,boolean selected,Runnable action){
  TextView v=text(c,title,13,selected?(light?0xffffffff:0xff0b172a):TEXT,true);
  v.setGravity(Gravity.CENTER);
  v.setPadding(dp(c,14),0,dp(c,14),0);
  v.setMinHeight(dp(c,40));
  int ripple=(ACCENT&0x00ffffff)|0x26000000;
  v.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),shape(c,selected?ACCENT:RAISED,20),null));
  v.setClickable(true);
  v.setFocusable(true);
  v.setOnClickListener(w->{Motion.pulse(v);action.run();});
  Motion.press(v);
  return v;
 }
 static TextView badge(Context c,String label){
  TextView v=text(c,label,11,ACCENT,true);
  v.setPadding(dp(c,8),dp(c,2),dp(c,8),dp(c,2));
  v.setBackground(shape(c,TONAL,10));
  return v;
 }
 static TextView backButton(Context c,Runnable action){
  TextView v=text(c,"‹",22,TEXT,true);
  v.setGravity(Gravity.CENTER);
  v.setContentDescription(L10n.t("Назад","Back"));
  int ripple=(ACCENT&0x00ffffff)|0x26000000;
  v.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),shape(c,RAISED,22),null));
  v.setClickable(true);
  v.setFocusable(true);
  v.setOnClickListener(w->{Motion.pulse(v);action.run();});
  Motion.press(v);
  return v;
 }
 static LinearLayout card(Context c){
  LinearLayout l=column(c);
  l.setPadding(dp(c,18),dp(c,18),dp(c,18),dp(c,18));
  l.setBackground(surfaceCard(c,24));
  return l;
 }
 static void gap(LinearLayout l,int n){l.addView(new View(l.getContext()),new LinearLayout.LayoutParams(1,dp(l.getContext(),n)));}
 static String trackCountLabel(int count){
  if(!L10n.ru())return count==1?"1 track":count+" tracks";
  int mod10=count%10,mod100=count%100;
  String word=(mod10==1&&mod100!=11)?"трек":(mod10>=2&&mod10<=4&&(mod100<12||mod100>14))?"трека":"треков";
  return count+" "+word;
 }
 static String collectionMeta(List<Library.Track> tracks){
  if(tracks==null||tracks.isEmpty())return trackCountLabel(0);
  long totalMs=0;
  for(Library.Track t:tracks)if(t.duration>0)totalMs+=t.duration;
  String base=trackCountLabel(tracks.size());
  if(totalMs<=0)return base;
  long mins=Math.max(1,totalMs/60000L);
  if(mins>=60)return base+" · "+(mins/60)+L10n.t(" ч "," h ")+(mins%60)+L10n.t(" мин"," min");
  return base+" · "+mins+L10n.t(" мин"," min");
 }
 /** Compact floating pill popover for playback speed selection (0.5x, 1x, 1.5x, 2x). */
 static void showSpeedMenu(Context c,View anchor,float current,Consumer<Float> onPick){
  if(anchor==null)return;
  LinearLayout row=new LinearLayout(c);
  row.setOrientation(LinearLayout.HORIZONTAL);
  row.setGravity(Gravity.CENTER_VERTICAL);
  int pad=dp(c,5);
  row.setPadding(pad,pad,pad,pad);
  GradientDrawable bg=shape(c,SURFACE,22);
  bg.setStroke(dp(c,1),light?0x20182339:0x28eef2fa);
  row.setBackground(bg);
  row.setElevation(dp(c,10));
  final PopupWindow popup=new PopupWindow(row,ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT,true);
  popup.setOutsideTouchable(true);
  popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
  popup.setElevation(dp(c,10));
  float[] speeds={0.5f,1f,1.5f,2f};
  String[] labels={"0.5×","1×","1.5×","2×"};
  int ripple=(ACCENT&0x00ffffff)|0x26000000;
  for(int i=0;i<speeds.length;i++){
   final float sp=speeds[i];
   boolean active=Math.abs(current-sp)<0.01f;
   TextView item=text(c,labels[i],13,active?(light?0xffffffff:0xff0b172a):TEXT,true);
   item.setGravity(Gravity.CENTER);
   item.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),shape(c,active?ACCENT:Color.TRANSPARENT,17),null));
   item.setOnClickListener(v->{popup.dismiss();onPick.accept(sp);});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(c,46),dp(c,34));
   if(i>0)lp.leftMargin=dp(c,2);
   row.addView(item,lp);
  }
  row.measure(View.MeasureSpec.UNSPECIFIED,View.MeasureSpec.UNSPECIFIED);
  int pw=row.getMeasuredWidth(),ph=row.getMeasuredHeight();
  int xOff=anchor.getWidth()-pw;
  int yOff=-(anchor.getHeight()+ph+dp(c,8));
  popup.showAsDropDown(anchor,xOff,yOff);
 }
 static String sleepStatusText(int choice){
  if(choice>0)return L10n.t("Таймер сна: "+choice+" мин","Sleep timer: "+choice+" min");
  if(choice==-1)return L10n.t("Таймер сна: до конца трека","Sleep timer: end of track");
  return L10n.t("Таймер сна выключен","Sleep timer off");
 }
 static String sleepBadge(long remainingMs,boolean endOfTrack){
  if(endOfTrack)return "☾ 1";
  if(remainingMs<=0)return "☾";
  long sec=(remainingMs+999)/1000;
  if(sec<60)return "0:"+(sec<10?"0":"")+sec;
  long mins=(sec+59)/60;
  return mins+L10n.t("м","m");
 }
 /** Compact floating popover for Sleep Timer selection (5/15/30/45/60 min, end of track, off). */
 static PopupWindow showSleepTimerMenu(Context c,View anchor,long remainingMs,boolean endOfTrack,Consumer<Integer> onPick){
  if(anchor==null)return null;
  LinearLayout col=column(c);
  int pad=dp(c,8);
  col.setPadding(pad,pad,pad,pad);
  GradientDrawable bg=shape(c,SURFACE,20);
  bg.setStroke(dp(c,1),light?0x20182339:0x28eef2fa);
  col.setBackground(bg);
  col.setElevation(dp(c,12));
  String title=L10n.t("Таймер сна","Sleep timer");
  if(endOfTrack)title+=" · "+L10n.t("до конца трека","end of track");
  else if(remainingMs>0){
   long sec=(remainingMs+999)/1000;
   title+=" · "+(sec/60)+":"+(sec%60<10?"0":"")+(sec%60);
  }
  TextView hdr=text(c,title,12,MUTED,true);
  hdr.setPadding(dp(c,8),dp(c,4),dp(c,8),dp(c,8));
  col.addView(hdr);
  LinearLayout minsRow=new LinearLayout(c);
  minsRow.setOrientation(LinearLayout.HORIZONTAL);
  int[] mins={5,15,30,45,60};
  int ripple=(ACCENT&0x00ffffff)|0x26000000;
  final PopupWindow[] ref=new PopupWindow[1];
  for(int i=0;i<mins.length;i++){
   final int m=mins[i];
   TextView item=text(c,m+L10n.t("м","m"),13,TEXT,true);
   item.setGravity(Gravity.CENTER);
   item.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),shape(c,RAISED,16),null));
   item.setOnClickListener(v->{if(ref[0]!=null)ref[0].dismiss();onPick.accept(m);});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(c,44),dp(c,36));
   if(i>0)lp.leftMargin=dp(c,4);
   minsRow.addView(item,lp);
  }
  col.addView(minsRow);
  gap(col,6);
  TextView eot=text(c,L10n.t("До конца трека","End of track"),13,endOfTrack?(light?0xffffffff:0xff0b172a):TEXT,true);
  eot.setGravity(Gravity.CENTER);
  eot.setPadding(dp(c,12),dp(c,9),dp(c,12),dp(c,9));
  eot.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),shape(c,endOfTrack?ACCENT:RAISED,16),null));
  eot.setOnClickListener(v->{if(ref[0]!=null)ref[0].dismiss();onPick.accept(-1);});
  col.addView(eot,new LinearLayout.LayoutParams(-1,-2));
  if(endOfTrack||remainingMs>0){
   gap(col,6);
   TextView off=text(c,L10n.t("Выключить таймер","Turn off timer"),13,ERROR,true);
   off.setGravity(Gravity.CENTER);
   off.setPadding(dp(c,12),dp(c,9),dp(c,12),dp(c,9));
   off.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),shape(c,Color.TRANSPARENT,16),null));
   off.setOnClickListener(v->{if(ref[0]!=null)ref[0].dismiss();onPick.accept(0);});
   col.addView(off,new LinearLayout.LayoutParams(-1,-2));
  }
  int pw=dp(c,44)*mins.length+dp(c,4)*(mins.length-1)+pad*2;
  col.measure(View.MeasureSpec.makeMeasureSpec(pw,View.MeasureSpec.EXACTLY),View.MeasureSpec.UNSPECIFIED);
  int ph=col.getMeasuredHeight();
  PopupWindow popup=new PopupWindow(col,pw,ViewGroup.LayoutParams.WRAP_CONTENT,true);
  ref[0]=popup;
  popup.setOutsideTouchable(true);
  popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
  popup.setElevation(dp(c,12));
  int[] loc=new int[2];
  anchor.getLocationInWindow(loc);
  int screenW=c.getResources().getDisplayMetrics().widthPixels;
  int margin=dp(c,12);
  if(loc[0]>0||loc[1]>0){
   int x=Math.max(margin,Math.min(screenW-pw-margin,loc[0]+anchor.getWidth()-pw));
   int y=Math.max(margin,loc[1]-ph-dp(c,8));
   popup.showAtLocation(anchor,Gravity.NO_GRAVITY,x,y);
  }else{
   int xOff=Math.min(0,anchor.getWidth()-pw);
   int yOff=-(anchor.getHeight()+ph+dp(c,8));
   popup.showAsDropDown(anchor,xOff,yOff);
  }
  return popup;
 }
}
