package com.farika.soundflow;
import android.content.Context;import android.graphics.*;import android.widget.TextView;
/** Resolution-independent native controls; text remains available to accessibility. */
final class IconGlyph extends TextView {
 private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);private final Path path=new Path();
 IconGlyph(Context c){super(c);}
 @Override protected void onDraw(Canvas canvas){String value=getText().toString();String known="|▶|Ⅱ|❮|❯|‹|›|⌄|⚙|⌕|⌂|♫|▣|♡︎|♥︎|♡|♥|↻|↻ 1|↻ ∞|⤨|⋯|☷|●|↪|＋|☾|";if(value.isEmpty()||!known.contains("|"+value+"|")){super.onDraw(canvas);return;}int save=canvas.save();float edge=Math.min(getWidth()-getPaddingLeft()-getPaddingRight(),getHeight()-getPaddingTop()-getPaddingBottom());edge=Math.min(edge,SoundFlowUi.dp(getContext(),26));canvas.translate(getWidth()/2f-edge/2,getHeight()/2f-edge/2);canvas.scale(edge/24,edge/24);ink.setColor(getCurrentTextColor());ink.setAlpha(isEnabled()?255:115);ink.setStrokeWidth(1.8f);ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);ink.setStyle(Paint.Style.STROKE);path.reset();
 switch(value){
 case "▶":ink.setStyle(Paint.Style.FILL);path.moveTo(8,4);path.lineTo(21,12);path.lineTo(8,20);path.close();canvas.drawPath(path,ink);break;
 case "Ⅱ":ink.setStyle(Paint.Style.FILL);canvas.drawRoundRect(6,4,10,20,1,1,ink);canvas.drawRoundRect(14,4,18,20,1,1,ink);break;
 case "‹":path.moveTo(15,5);path.lineTo(8,12);path.lineTo(15,19);canvas.drawPath(path,ink);break;
 case "›":path.moveTo(9,5);path.lineTo(16,12);path.lineTo(9,19);canvas.drawPath(path,ink);break;
 case "⌄":path.moveTo(5,9);path.lineTo(12,16);path.lineTo(19,9);canvas.drawPath(path,ink);break;
 case "❮":case "❯":boolean next=value.equals("❯");if(!next){canvas.translate(24,0);canvas.scale(-1,1);}ink.setStyle(Paint.Style.FILL);path.moveTo(5,5);path.lineTo(16,12);path.lineTo(5,19);path.close();canvas.drawPath(path,ink);ink.setStyle(Paint.Style.STROKE);canvas.drawLine(19,5,19,19,ink);break;
 case "♡︎":case "♥︎":case "♡":case "♥":if(value.startsWith("♥"))ink.setStyle(Paint.Style.FILL);path.moveTo(12,20);path.cubicTo(9,17,2,12,2,7.5f);path.cubicTo(2,2,9,1.5f,12,6);path.cubicTo(15,1.5f,22,2,22,7.5f);path.cubicTo(22,12,15,17,12,20);canvas.drawPath(path,ink);break;
 case "⌕":canvas.drawCircle(10,10,7,ink);canvas.drawLine(15,15,21,21,ink);break;
 case "⌂":path.moveTo(3,11);path.lineTo(12,3);path.lineTo(21,11);path.moveTo(5,10);path.lineTo(5,21);path.lineTo(10,21);path.lineTo(10,15);path.lineTo(14,15);path.lineTo(14,21);path.lineTo(19,21);path.lineTo(19,10);canvas.drawPath(path,ink);break;
 case "♫":canvas.drawRoundRect(3,3,21,21,3,3,ink);canvas.drawLine(13,7,13,16,ink);canvas.drawLine(13,7,17,6,ink);canvas.drawOval(8,14,13,18,ink);break;
 case "▣":canvas.drawRoundRect(3,4,21,20,3,3,ink);canvas.drawLine(3,9,21,9,ink);canvas.drawLine(10,14,14,14,ink);break;
 case "⚙":canvas.drawCircle(12,12,6.5f,ink);canvas.drawCircle(12,12,2.5f,ink);for(int n=0;n<8;n++){double a=n*Math.PI/4;canvas.drawLine(12+(float)Math.cos(a)*7,12+(float)Math.sin(a)*7,12+(float)Math.cos(a)*10,12+(float)Math.sin(a)*10,ink);}break;
 case "●":case "↪":canvas.drawCircle(12,12,10,ink);canvas.drawCircle(12,9,3,ink);canvas.drawArc(6,12,18,23,200,140,false,ink);break;
 case "⋯":ink.setStyle(Paint.Style.FILL);for(int x=5;x<=19;x+=7)canvas.drawCircle(x,12,1.5f,ink);break;
 case "＋":canvas.drawLine(5,12,19,12,ink);canvas.drawLine(12,5,12,19,ink);break;
 case "☷":for(int n=0;n<3;n++){int y=5+7*n;canvas.drawLine(3,y,21,y,ink);ink.setStyle(Paint.Style.FILL);canvas.drawCircle(n==1?15:8,y,2.5f,ink);ink.setStyle(Paint.Style.STROKE);}break;
 case "⤨":path.moveTo(3,6);path.lineTo(7,6);path.lineTo(17,18);path.lineTo(21,18);path.moveTo(3,18);path.lineTo(7,18);path.lineTo(17,6);path.lineTo(21,6);path.moveTo(18,3);path.lineTo(21,6);path.lineTo(18,9);path.moveTo(18,15);path.lineTo(21,18);path.lineTo(18,21);canvas.drawPath(path,ink);break;
 case "☾":path.moveTo(15.5f,4.5f);path.cubicTo(9.5f,4.5f,5f,9f,5f,14.5f);path.cubicTo(5f,18.5f,8.2f,21f,12.5f,21f);path.cubicTo(16.2f,21f,19.2f,18.9f,20.2f,15.8f);path.cubicTo(17.8f,16.8f,14.8f,16.2f,13f,14.2f);path.cubicTo(11.1f,12.1f,11f,8.7f,12.6f,6.2f);path.cubicTo(13.3f,5.2f,14.4f,4.6f,15.5f,4.5f);path.close();canvas.drawPath(path,ink);break;
 default:canvas.drawArc(3,4,21,21,35,295,false,ink);path.moveTo(17,3);path.lineTo(21,7);path.lineTo(16,8);canvas.drawPath(path,ink);if(!value.equals("↻")){ink.setTextSize(8);ink.setStyle(Paint.Style.FILL);ink.setTextAlign(Paint.Align.CENTER);canvas.drawText(value.endsWith("1")?"1":"∞",12,15,ink);}break;
 }canvas.restoreToCount(save);}
}
