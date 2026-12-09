package com.farika.soundflow;

import android.view.*;
import android.widget.EditText;
import androidx.recyclerview.widget.RecyclerView;

/** Quick-return collapsible header: hides smoothly on downward scroll and reappears on slight upward scroll. */
final class QuickReturnHeader {
 private final View header;
 private final RecyclerView recycler;
 private final int basePadLeft,basePadTop,basePadRight,basePadBottom;
 private int headerHeight;
 private float offset;

 QuickReturnHeader(View header,RecyclerView recycler,int padLeft,int padTop,int padRight,int padBottom){
  this.header=header;
  this.recycler=recycler;
  this.basePadLeft=padLeft;
  this.basePadTop=padTop;
  this.basePadRight=padRight;
  this.basePadBottom=padBottom;
  header.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->syncHeight(b-t));
  recycler.addOnScrollListener(new RecyclerView.OnScrollListener(){
   @Override public void onScrolled(RecyclerView rv,int dx,int dy){
    if(headerHeight<=0)return;
    if(hasFocusedInput(header)){
     if(offset!=0f)applyOffset(0f);
     return;
    }
    if(dy>0){
     applyOffset(Math.max(-headerHeight,offset-dy));
    }else if(dy<0){
     applyOffset(Math.min(0f,offset-dy));
    }
    if(!rv.canScrollVertically(-1)&&offset!=0f)applyOffset(0f);
   }
   @Override public void onScrollStateChanged(RecyclerView rv,int newState){
    if(newState!=RecyclerView.SCROLL_STATE_IDLE||headerHeight<=0)return;
    if(offset>=0f||offset<=-headerHeight)return;
    boolean open=!rv.canScrollVertically(-1)||offset>-headerHeight*0.45f;
    animateTo(open?0f:-headerHeight);
   }
  });
 }

 private void syncHeight(int h){
  if(h<0||h==headerHeight)return;
  boolean wasAtTop=!recycler.canScrollVertically(-1);
  headerHeight=h;
  recycler.setPadding(basePadLeft,basePadTop+headerHeight,basePadRight,basePadBottom);
  if(wasAtTop){
   recycler.scrollToPosition(0);
   applyOffset(0f);
  }else if(offset<-headerHeight){
   applyOffset(-headerHeight);
  }
 }

 private void applyOffset(float value){
  header.animate().cancel();
  offset=value;
  header.setTranslationY(offset);
 }

 private void animateTo(float target){
  offset=target;
  if(Motion.enabled(header.getContext())){
   header.animate().cancel();
   header.animate().translationY(target).setDuration(180).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
  }else{
   header.setTranslationY(target);
  }
 }

 void expand(boolean animate){
  if(offset==0f)return;
  if(animate)animateTo(0f);
  else applyOffset(0f);
 }

 boolean isExpanded(){
  return offset>=-1f;
 }

 float offset(){return offset;}
 int height(){return headerHeight;}

 private static boolean hasFocusedInput(View v){
  if(v instanceof EditText&&v.hasFocus())return true;
  if(v instanceof ViewGroup){
   ViewGroup g=(ViewGroup)v;
   for(int i=0;i<g.getChildCount();i++)if(hasFocusedInput(g.getChildAt(i)))return true;
  }
  return false;
 }
}
