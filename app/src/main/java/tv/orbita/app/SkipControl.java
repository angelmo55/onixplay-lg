package tv.orbita.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.widget.LinearLayout;

/** Drawn skip icon so TV font/emoji support cannot change its appearance. */
final class SkipControl extends View {
  private final boolean previous;
  private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  SkipControl(Context context,boolean previous,String description,Runnable action){
    super(context);this.previous=previous;setFocusable(true);setClickable(true);setBackground(Ui.focus());
    setContentDescription(description);
    if(android.os.Build.VERSION.SDK_INT>=26)setTooltipText(description);
    setLayoutParams(new LinearLayout.LayoutParams(Ui.d(context,54),Ui.d(context,44)));
    setOnClickListener(v->action.run());
  }
  @Override protected void onDraw(Canvas canvas){
    super.onDraw(canvas);float w=getWidth(),h=getHeight();int save=canvas.save();
    if(previous)canvas.scale(-1,1,w/2,h/2);paint.setColor(Ui.TEXT);
    Path first=new Path();first.moveTo(w*.23f,h*.28f);first.lineTo(w*.48f,h*.5f);first.lineTo(w*.23f,h*.72f);first.close();canvas.drawPath(first,paint);
    Path second=new Path();second.moveTo(w*.47f,h*.28f);second.lineTo(w*.72f,h*.5f);second.lineTo(w*.47f,h*.72f);second.close();canvas.drawPath(second,paint);
    canvas.drawRect(w*.73f,h*.27f,w*.79f,h*.73f,paint);canvas.restoreToCount(save);
  }
}
