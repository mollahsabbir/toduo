package io.toduo;

import android.graphics.*;
import java.util.*;

public final class PageRenderer {
    private Bitmap highlights, ink;
    private PageDocument cached;
    private Set<Long> hidden=Collections.emptySet();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint bitmapPaint=new Paint(Paint.FILTER_BITMAP_FLAG);
    public void draw(Canvas c,PageDocument doc,PageDocument.Item draft,PageDocument.Mask erase,Set<Long> removed) {
        paper(c,doc);
        cache(doc,removed);
        int layer=erase!=null?c.saveLayer(0,0,PageDocument.WIDTH,PageDocument.HEIGHT,null):c.save();
        c.drawBitmap(highlights,0,0,bitmapPaint);
        if(draft!=null&&draft.kind==PageDocument.HIGHLIGHT) item(c,draft);
        c.drawBitmap(ink,0,0,bitmapPaint);
        if(draft!=null&&draft.kind!=PageDocument.HIGHLIGHT)item(c,draft);
        if(erase!=null)mask(c,erase);
        c.restoreToCount(layer);
    }
    private void cache(PageDocument doc,Set<Long> removed) {
        if(highlights==null) {highlights=Bitmap.createBitmap((int)PageDocument.WIDTH,(int)PageDocument.HEIGHT,Bitmap.Config.ARGB_8888);ink=Bitmap.createBitmap((int)PageDocument.WIDTH,(int)PageDocument.HEIGHT,Bitmap.Config.ARGB_8888);}
        if(cached==doc&&hidden.equals(removed))return;
        highlights.eraseColor(Color.TRANSPARENT);ink.eraseColor(Color.TRANSPARENT);
        Canvas h=new Canvas(highlights),p=new Canvas(ink);
        for(PageDocument.Item i:doc.items)if(!removed.contains(i.id))item(i.kind==PageDocument.HIGHLIGHT?h:p,i);
        cached=doc;hidden=new HashSet<>(removed);
    }
    public void paper(Canvas c,PageDocument d) {
        paint.reset();paint.setAntiAlias(true);paint.setColor(d.paper);c.drawRect(0,0,PageDocument.WIDTH,PageDocument.HEIGHT,paint);
        if(!d.pattern.equals("Plain")) {
            paint.setColor(contrast(d.paper));paint.setStrokeWidth(1);
            if(!d.pattern.equals("Vertical ruled"))for(float y=72;y<PageDocument.HEIGHT;y+=48)c.drawLine(0,y,PageDocument.WIDTH,y,paint);
            if(d.pattern.equals("Grid")||d.pattern.equals("Vertical ruled"))for(float x=24;x<PageDocument.WIDTH;x+=48)c.drawLine(x,0,x,PageDocument.HEIGHT,paint);
        }
    }
    static int contrast(int paper) {
        double light=(Color.red(paper)*.299+Color.green(paper)*.587+Color.blue(paper)*.114);
        return light>140?0x1d39332a:0x32ffffff;
    }
    public void item(Canvas c,PageDocument.Item i) {
        int layer=i.masks.isEmpty()?-1:c.saveLayer(i.left-4,i.top-4,i.right+4,i.bottom+4,null);
        paint.reset();paint.setAntiAlias(true);paint.setColor(i.color);paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStrokeWidth(i.width);
        if(i.kind==PageDocument.HIGHLIGHT)paint.setAlpha(80);
        if(i.kind<PageDocument.BOX)stroke(c,i.pathPoints,paint,false);
        else {
            float x=i.points[0],y=i.points[1],r=i.width*.42f;paint.setStrokeWidth(Math.max(.5f,i.width/12));
            Path path=new Path();
            if(i.kind==PageDocument.BOX) {path.addRoundRect(x-r,y-r,x+r,y+r,3,3,Path.Direction.CW);}
            if(i.kind==PageDocument.TICK) {path.moveTo(x-r,y);path.lineTo(x-r*.25f,y+r*.65f);path.lineTo(x+r,y-r*.8f);}
            if(i.kind==PageDocument.CROSS) {path.moveTo(x-r,y-r);path.lineTo(x+r,y+r);path.moveTo(x+r,y-r);path.lineTo(x-r,y+r);}
            c.drawPath(path,paint);
        }
        for(PageDocument.Mask m:i.masks)mask(c,m);
        if(layer!=-1)c.restoreToCount(layer);
    }
    public void mask(Canvas c,PageDocument.Mask m) {
        paint.reset();paint.setAntiAlias(true);paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStrokeWidth(m.width);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));stroke(c,m.points,paint,false);paint.setXfermode(null);
    }
    static void stroke(Canvas c,float[] p,Paint paint,boolean smooth) {
        if(p.length==2) {Paint.Style style=paint.getStyle();paint.setStyle(Paint.Style.FILL);c.drawCircle(p[0],p[1],paint.getStrokeWidth()/2,paint);paint.setStyle(style);return;}
        Path path=new Path();path.moveTo(p[0],p[1]);
        if(smooth&&p.length>4) {
            for(int n=2;n<p.length-2;n+=2)path.quadTo(p[n],p[n+1],(p[n]+p[n+2])/2,(p[n+1]+p[n+3])/2);
            path.lineTo(p[p.length-2],p[p.length-1]);
        } else for(int n=2;n<p.length;n+=2)path.lineTo(p[n],p[n+1]);
        c.drawPath(path,paint);
    }
    public static Bitmap thumbnail(PageDocument d,int width) {
        width=Math.max(110,Math.min(440,width));width-=width%22;int height=width/22*17;
        Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(bitmap);c.scale(width/PageDocument.WIDTH,height/PageDocument.HEIGHT);
        PageRenderer r=new PageRenderer();r.paper(c,d);
        for(PageDocument.Item i:d.items)if(i.kind==PageDocument.HIGHLIGHT)r.item(c,i);
        for(PageDocument.Item i:d.items)if(i.kind!=PageDocument.HIGHLIGHT)r.item(c,i);
        return bitmap;
    }
    public static Bitmap export(PageDocument d) {
        Bitmap b=Bitmap.createBitmap((int)PageDocument.WIDTH,(int)PageDocument.HEIGHT,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);PageRenderer r=new PageRenderer();r.paper(c,d);
        for(PageDocument.Item i:d.items)if(i.kind==PageDocument.HIGHLIGHT)r.item(c,i);
        for(PageDocument.Item i:d.items)if(i.kind!=PageDocument.HIGHLIGHT)r.item(c,i);
        return b;
    }
}
