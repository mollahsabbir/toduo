package io.toduo;

import android.content.Context;
import android.graphics.*;
import android.view.View;

public final class IconButton extends View {
    final String icon;
    Theme theme=Theme.ALL[1];
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    public IconButton(Context c,String icon,String label) {super(c);this.icon=icon;setContentDescription(label);setTooltipText(label);setFocusable(true);setClickable(true);setMinimumWidth(dp(48));setMinimumHeight(dp(48));}
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    @Override public void setSelected(boolean value){super.setSelected(value);invalidate();}
    @Override public void setEnabled(boolean value){super.setEnabled(value);invalidate();}
    @Override protected void onDraw(Canvas c){
        float s=Math.min(getWidth(),getHeight())/48f;c.save();c.translate((getWidth()-48*s)/2,(getHeight()-48*s)/2);c.scale(s,s);
        p.setStyle(Paint.Style.FILL);p.setColor(isSelected()||isPressed()||isFocused()?theme.selected:theme.toolbar);c.drawRoundRect(3,3,45,45,10,10,p);
        p.setColor(isSelected()||isPressed()||isFocused()?theme.accent:theme.ink);p.setAlpha(isEnabled()?255:65);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        Path path=new Path();
        switch(icon){
            case "pen":path.moveTo(14,34);path.lineTo(17,25);path.lineTo(30,12);path.lineTo(36,18);path.lineTo(23,31);path.close();path.moveTo(17,25);path.lineTo(23,31);path.moveTo(27,15);path.lineTo(33,21);c.drawPath(path,p);break;
            case "highlight":path.moveTo(14,28);path.lineTo(27,13);path.lineTo(36,21);path.lineTo(23,36);path.close();path.moveTo(17,26);path.lineTo(26,34);c.drawPath(path,p);c.drawLine(12,38,30,38,p);break;
            case "eraser":path.moveTo(12,28);path.lineTo(26,13);path.lineTo(37,24);path.lineTo(26,36);path.lineTo(20,36);path.close();path.moveTo(18,22);path.lineTo(30,32);c.drawPath(path,p);c.drawLine(26,36,38,36,p);break;
            case "symbols":c.drawRoundRect(13,13,35,35,3,3,p);path.moveTo(18,24);path.lineTo(23,29);path.lineTo(31,19);c.drawPath(path,p);break;
            case "undo":case "redo":if(icon.equals("redo")){c.translate(48,0);c.scale(-1,1);}path.moveTo(16,15);path.lineTo(10,21);path.lineTo(16,27);path.moveTo(11,21);path.lineTo(27,21);path.cubicTo(39,21,39,35,27,35);c.drawPath(path,p);break;
            case "more":p.setStyle(Paint.Style.FILL);for(int y=15;y<=33;y+=9)c.drawCircle(24,y,1.8f,p);break;
            case "fit":c.drawLine(12,14,12,34,p);c.drawLine(36,14,36,34,p);c.drawLine(17,24,31,24,p);path.moveTo(20,20);path.lineTo(16,24);path.lineTo(20,28);path.moveTo(28,20);path.lineTo(32,24);path.lineTo(28,28);c.drawPath(path,p);break;
            case "viewport":path.moveTo(10,24);path.cubicTo(17,12,31,12,38,24);path.cubicTo(31,36,17,36,10,24);c.drawPath(path,p);c.drawCircle(24,24,4,p);if(!isSelected())c.drawLine(12,36,36,12,p);break;
            case "topLeft":path.moveTo(14,33);path.lineTo(14,14);path.lineTo(33,14);path.moveTo(16,16);path.lineTo(33,33);path.moveTo(16,16);path.lineTo(16,24);path.moveTo(16,16);path.lineTo(24,16);c.drawPath(path,p);break;
            case "minus":c.drawLine(16,24,32,24,p);break;
            case "plus":c.drawLine(16,24,32,24,p);c.drawLine(24,16,24,32,p);break;
        }
        c.restore();
    }
}
