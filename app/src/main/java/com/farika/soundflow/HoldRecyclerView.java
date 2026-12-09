package com.farika.soundflow;

import android.content.Context;
import android.graphics.Rect;
import android.os.*;
import android.view.*;
import androidx.recyclerview.widget.*;

/** RecyclerView with smooth update animations and a single 350ms hold-before-release menu timer. */
final class HoldRecyclerView extends RecyclerView {
 static final int HOLD_MS=350;
 interface OnItemLongClickListener { boolean onItemLongClick(View row,int position); }

 private final LinearLayoutManager layoutManager;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final int slop;
 private float downX,downY;
 private boolean down,handled;
 private int holdPos=NO_POSITION;
 private long holdId=NO_ID;
 private OnItemLongClickListener longClickListener;
 private GapDecoration gapDecoration;

 private final AdapterDataObserver observer=new AdapterDataObserver(){
  @Override public void onChanged(){cancelHold();}
  @Override public void onItemRangeChanged(int s,int c){cancelHold();}
  @Override public void onItemRangeInserted(int s,int c){cancelHold();}
  @Override public void onItemRangeRemoved(int s,int c){cancelHold();}
  @Override public void onItemRangeMoved(int f,int t,int c){cancelHold();}
 };

 HoldRecyclerView(Context c){
  super(c);
  layoutManager=new LinearLayoutManager(c,LinearLayoutManager.VERTICAL,false);
  setLayoutManager(layoutManager);
  setVerticalScrollBarEnabled(false);
  setHorizontalScrollBarEnabled(false);
  setOverScrollMode(OVER_SCROLL_NEVER);
  setClipToPadding(false);
  slop=Math.max(ViewConfiguration.get(c).getScaledTouchSlop(),Math.round(8*c.getResources().getDisplayMetrics().density));
  applyAnimator(c);
 }

 void applyAnimator(Context c){
  if(Motion.enabled(c)){
   DefaultItemAnimator anim=new DefaultItemAnimator();
   anim.setAddDuration(200);
   anim.setRemoveDuration(180);
   anim.setMoveDuration(200);
   anim.setChangeDuration(160);
   anim.setSupportsChangeAnimations(false);
   setItemAnimator(anim);
  }else{
   setItemAnimator(null);
  }
 }

 void setGapDp(int gapDp){
  if(gapDecoration!=null)removeItemDecoration(gapDecoration);
  int px=SoundFlowUi.dp(getContext(),gapDp);
  if(px>0){
   gapDecoration=new GapDecoration(px);
   addItemDecoration(gapDecoration);
  }else gapDecoration=null;
 }

 void setOnItemLongClickListener(OnItemLongClickListener listener){
  longClickListener=listener;
  setLongClickable(false);
 }

 @Override public void setAdapter(Adapter adapter){
  Adapter<?> old=getAdapter();
  if(old!=null){try{old.unregisterAdapterDataObserver(observer);}catch(IllegalStateException ignored){}}
  super.setAdapter(adapter);
  if(adapter!=null)adapter.registerAdapterDataObserver(observer);
  cancelHold();
 }

 int firstVisiblePosition(){
  int p=layoutManager.findFirstVisibleItemPosition();
  return Math.max(0,p);
 }

 int lastVisiblePosition(){
  return layoutManager.findLastVisibleItemPosition();
 }

 int firstVisibleTop(){
  View child=getChildCount()>0?getChildAt(0):null;
  return child==null?0:child.getTop()-getPaddingTop();
 }

 void scrollToPositionWithOffset(int pos,int offset){
  layoutManager.scrollToPositionWithOffset(Math.max(0,pos),offset);
 }

 private void cancelHold(){
  down=false;
  holdPos=NO_POSITION;
  holdId=NO_ID;
  handler.removeCallbacks(holdTask);
 }

 private final Runnable holdTask=()->{
  if(!down||handled||longClickListener==null||holdPos==NO_POSITION)return;
  Adapter<?> a=getAdapter();
  if(a==null||holdPos<0||holdPos>=a.getItemCount())return;
  if(a.hasStableIds()&&a.getItemId(holdPos)!=holdId)return;
  ViewHolder vh=findViewHolderForAdapterPosition(holdPos);
  if(vh==null)return;
  View row=vh.itemView;
  int pos=holdPos;
  down=false;
  if(!longClickListener.onItemLongClick(row,pos))return;
  handled=true;
  if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
  MotionEvent cancel=MotionEvent.obtain(SystemClock.uptimeMillis(),SystemClock.uptimeMillis(),MotionEvent.ACTION_CANCEL,downX,downY,0);
  super.dispatchTouchEvent(cancel);
  cancel.recycle();
  row.setPressed(false);
  performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
 };

 @Override public boolean dispatchTouchEvent(MotionEvent e){
  int action=e.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN){
   cancelHold();handled=false;
   downX=e.getX();downY=e.getY();
   View child=findChildViewUnder(downX,downY);
   int pos=child==null?NO_POSITION:getChildAdapterPosition(child);
   Adapter<?> a=getAdapter();
   holdPos=pos;
   holdId=(pos!=NO_POSITION&&a!=null&&a.hasStableIds())?a.getItemId(pos):NO_ID;
   boolean result=super.dispatchTouchEvent(e);
   down=e.getPointerCount()==1&&pos!=NO_POSITION&&longClickListener!=null;
   if(down)handler.postDelayed(holdTask,HOLD_MS);
   return result||down;
  }
  if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){
   cancelHold();
   if(handled){
    handled=false;
    if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
    return true;
   }
  }
  if((action==MotionEvent.ACTION_MOVE&&(Math.abs(e.getX()-downX)>slop||Math.abs(e.getY()-downY)>slop))||e.getPointerCount()!=1){
   cancelHold();
  }
  if(handled)return true;
  return super.dispatchTouchEvent(e);
 }

 @Override protected void onDetachedFromWindow(){
  cancelHold();
  handled=false;
  super.onDetachedFromWindow();
 }

 private static final class GapDecoration extends ItemDecoration {
  private final int gap;
  GapDecoration(int gap){this.gap=gap;}
  @Override public void getItemOffsets(Rect outRect,View view,RecyclerView parent,State state){
   int pos=parent.getChildAdapterPosition(view);
   if(pos>=0)outRect.bottom=gap;
  }
 }
}
