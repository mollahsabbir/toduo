package io.toduo;

import android.content.Context;
import android.graphics.*;
import android.view.View;

public final class SymbolButton extends View {
    final int kind;
    final ToDuoApp.Repository repo;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final PageRenderer renderer=new PageRenderer();
    public SymbolButton(Context context,ToDuoApp.Repository repo,int kind){
        super(context);this.repo=repo;this.kind=kind;setClickable(true);setFocusable(true);
        String name=kind==PageDocument.BOX?"Empty box":kind==PageDocument.TICK?"Green tick":"Red cross";
        setContentDescription(name+", size "+(int)repo.settings.symbolSize);setTooltipText(name);
    }
    float dp(float value){return value*getResources().getDisplayMetrics().density;}
    @Override protected void onDraw(Canvas canvas){
        Theme theme=Theme.of(repo.settings);boolean selected=repo.settings.tool==kind;
        paint.setStyle(Paint.Style.FILL);paint.setColor(selected||isPressed()||isFocused()?theme.selected:theme.toolbar);
        canvas.drawRoundRect(dp(3),dp(3),getWidth()-dp(3),getHeight()-dp(3),dp(8),dp(8),paint);
        if(selected){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setColor(theme.accent);canvas.drawRoundRect(dp(3),dp(3),getWidth()-dp(3),getHeight()-dp(3),dp(8),dp(8),paint);}
        int color=kind==PageDocument.TICK?0xff33864c:kind==PageDocument.CROSS?0xffc34040:repo.settings.penColor;
        paint.setStyle(Paint.Style.FILL);paint.setColor(repo.history.current.paper);canvas.drawRoundRect(dp(8),dp(8),getWidth()-dp(8),getHeight()-dp(30),dp(5),dp(5),paint);
        int save=canvas.save();canvas.translate(getWidth()/2f,(getHeight()-dp(22))/2);float scale=Math.min(dp(5)/12,(getWidth()-dp(24))/(12*12));canvas.scale(scale,scale);
        renderer.item(canvas,new PageDocument.Item(-1,kind,color,repo.settings.symbolSize,new float[]{0,0}));canvas.restoreToCount(save);
        paint.setStyle(Paint.Style.FILL);paint.setColor(selected?theme.accent:theme.ink);paint.setTextSize(dp(14));paint.setTextAlign(Paint.Align.CENTER);canvas.drawText(""+(int)repo.settings.symbolSize,getWidth()/2f,getHeight()-dp(10),paint);
    }
}
