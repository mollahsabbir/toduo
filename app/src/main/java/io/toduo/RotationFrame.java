package io.toduo;

import android.content.Context;
import android.view.*;

public final class RotationFrame extends ViewGroup {
    final View content;
    final OrientationController orientation;
    final Runnable changed=()->{requestLayout();invalidate();};
    public RotationFrame(Context context,View content){super(context);this.content=content;orientation=((ToDuoApp)context.getApplicationContext()).orientation;addView(content);}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();orientation.observe(changed);requestLayout();}
    @Override protected void onDetachedFromWindow(){orientation.unobserve(changed);super.onDetachedFromWindow();}
    @Override protected void onMeasure(int ws,int hs){int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);boolean swap=orientation.degrees%180!=0;content.measure(MeasureSpec.makeMeasureSpec(swap?h:w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(swap?w:h,MeasureSpec.EXACTLY));}
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){int w=content.getMeasuredWidth(),h=content.getMeasuredHeight();int x=(getWidth()-w)/2,y=(getHeight()-h)/2;content.layout(x,y,x+w,y+h);content.setPivotX(w/2f);content.setPivotY(h/2f);content.setRotation(orientation.degrees);}
}
