package io.toduo;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

public final class InkView extends View {
    final ToDuoApp.Repository repo;
    public final boolean editable;
    final Viewport vp;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<Float> points=new ArrayList<>();
    private final Set<Long> removed=new HashSet<>();
    private final ScaleGestureDetector pinch;
    private boolean navigating,blocked,scrolling,horizontalScroll,drawing;
    private float lastX,lastY;
    private final Runnable listener=()->{configure();invalidate();};
    public InkView(Context context,ToDuoApp.Repository repo,boolean editable) {
        super(context);this.repo=repo;this.editable=editable;vp=editable?repo.viewport:new Viewport();
        pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScaleBegin(ScaleGestureDetector detector){return navigating;}
            @Override public boolean onScale(ScaleGestureDetector detector){
                if(navigating)vp.zoomAt(detector.getScaleFactor(),detector.getFocusX(),detector.getFocusY());return true;
            }
        });
        pinch.setQuickScaleEnabled(false);pinch.setStylusScaleEnabled(false);
        setContentDescription(editable?"Page editor. One finger writes. Two fingers pan and zoom.":"Full page, read only");
        setFocusable(editable);setImportantForAccessibility(editable?IMPORTANT_FOR_ACCESSIBILITY_YES:IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onAttachedToWindow() {super.onAttachedToWindow();repo.observeInk(listener);}
    @Override protected void onDetachedFromWindow() {repo.unobserveInk(listener);super.onDetachedFromWindow();}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);configure();}
    private void configure() {
        if(editable) {
            vp.width=Math.max(1,getWidth()-dp(44));vp.height=Math.max(1,getHeight()-dp(44));
            if(!drawing&&!navigating&&!scrolling) {vp.zoom=repo.settings.zoom;vp.x=repo.settings.scrollX;vp.y=repo.settings.scrollY;}
            vp.clamp();
        }
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);configure();canvas.drawColor(Theme.of(repo.settings).shell);
        int save=canvas.save();float pageScale=vp.scale();
        if(editable) {canvas.clipRect(0,0,vp.width,vp.height);canvas.translate(vp.offsetX()-vp.x*vp.scale(),vp.offsetY()-vp.y*vp.scale());canvas.scale(pageScale,pageScale);}
        else {float padding=dp(16);pageScale=Math.min(Math.max(1,getWidth()-padding*2)/PageDocument.WIDTH,Math.max(1,getHeight()-padding*2)/PageDocument.HEIGHT);canvas.translate((getWidth()-PageDocument.WIDTH*pageScale)/2,(getHeight()-PageDocument.HEIGHT*pageScale)/2);canvas.scale(pageScale,pageScale);}
        canvas.clipRect(0,0,PageDocument.WIDTH,PageDocument.HEIGHT);
        repo.renderer.draw(canvas,repo.history.current,repo.draft,repo.erasing,repo.removing);
        if(!editable&&repo.settings.viewport&&repo.viewport.width>1) {
            Viewport e=repo.viewport;Theme theme=Theme.of(repo.settings);float halo=dp(5)/pageScale,inset=halo/2;
            RectF bounds=new RectF(Math.max(inset,e.x),Math.max(inset,e.y),Math.min(PageDocument.WIDTH-inset,e.x+e.pageWidth()),Math.min(PageDocument.HEIGHT-inset,e.y+e.pageHeight()));
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(halo);paint.setColor(Color.luminance(theme.accent)>.45?Color.BLACK:Color.WHITE);canvas.drawRect(bounds,paint);
            paint.setStrokeWidth(dp(3)/pageScale);paint.setColor(theme.accent);canvas.drawRect(bounds,paint);
        }
        canvas.restoreToCount(save);
        if(editable) {
            drawScrollbar(canvas,false);drawScrollbar(canvas,true);
        }
    }
    private void drawScrollbar(Canvas canvas,boolean horizontal){
        Theme theme=Theme.of(repo.settings);paint.setStyle(Paint.Style.FILL);paint.setColor(theme.toolbar);
        if(horizontal)canvas.drawRect(0,vp.height,getWidth(),getHeight(),paint);else canvas.drawRect(vp.width,0,getWidth(),vp.height,paint);
        float extent=horizontal?vp.width:vp.height,thumb=horizontal?thumbWidth():thumbHeight();
        float range=Math.max(0,horizontal?PageDocument.WIDTH-vp.pageWidth():PageDocument.HEIGHT-vp.pageHeight());
        float position=range==0?0:(horizontal?vp.x:vp.y)/range*(extent-thumb);
        paint.setColor(theme.accent);paint.setAlpha(range==0?90:255);
        if(horizontal)canvas.drawRoundRect(position+dp(4),vp.height+dp(14),position+thumb-dp(4),vp.height+dp(30),dp(8),dp(8),paint);
        else canvas.drawRoundRect(vp.width+dp(14),position+dp(4),vp.width+dp(30),position+thumb-dp(4),dp(8),dp(8),paint);
        paint.setAlpha(255);
    }
    float thumbHeight() {return Math.min(vp.height,Math.max(dp(60),vp.height*Math.min(1,vp.pageHeight()/PageDocument.HEIGHT)));}
    float thumbWidth() {return Math.min(vp.width,Math.max(dp(60),vp.width*Math.min(1,vp.pageWidth()/PageDocument.WIDTH)));}
    int dp(float n) {return Math.round(n*getResources().getDisplayMetrics().density);}
    private boolean inside(float x,float y) {return x>=0&&x<=PageDocument.WIDTH&&y>=0&&y<=PageDocument.HEIGHT;}
    @Override public boolean onTouchEvent(MotionEvent event) {
        if(!editable)return true;
        if(!repo.ready)return true;
        configure();int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);blocked=false;navigating=false;scrolling=event.getX()>=vp.width||event.getY()>=vp.height;horizontalScroll=event.getY()>=vp.height&&event.getX()<vp.width;drawing=false;points.clear();removed.clear();pinch.onTouchEvent(event);
            if(scrolling) {scrollTo(event.getX(),event.getY());return true;}
            float x=vp.pageX(event.getX()),y=vp.pageY(event.getY());if(!inside(x,y)) {blocked=true;return true;}
            if(repo.settings.tool<PageDocument.BOX)requestUnbufferedDispatch(event);
            drawing=true;add(x,y);preview();return true;
        }
        if(action==MotionEvent.ACTION_POINTER_DOWN) {
            cancelDraft();scrolling=false;navigating=true;blocked=true;lastX=focusX(event);lastY=focusY(event);pinch.onTouchEvent(event);return true;
        }
        if(action==MotionEvent.ACTION_MOVE) {
            if(navigating&&event.getPointerCount()>=2) {
                float x=focusX(event),y=focusY(event);vp.pan(x-lastX,y-lastY);pinch.onTouchEvent(event);
                lastX=x;lastY=y;saveViewport(false);return true;
            }
            if(scrolling) {scrollTo(event.getX(),event.getY());return true;}
            if(drawing&&!blocked) {
                samples(event);preview();return true;
            }
        }
        if(action==MotionEvent.ACTION_POINTER_UP) {pinch.onTouchEvent(event);blocked=true;return true;}
        if(action==MotionEvent.ACTION_UP) {
            pinch.onTouchEvent(event);
            if(drawing&&!blocked) {
                samples(event);
                if(repo.settings.tool==EditorSettings.ERASER) {
                    PageDocument next=repo.settings.areaEraser?repo.history.current.erase(array(),repo.settings.eraserWidth):repo.history.current.remove(removed);repo.commit(next);
                } else {
                    float[] p=repo.settings.tool>=PageDocument.BOX?new float[]{points.get(0),points.get(1)}:array();
                    repo.commit(repo.history.current.add(new PageDocument.Item(repo.newId(),repo.settings.tool,repo.settings.color(),repo.settings.width(),p,Collections.emptyList(),false)));
                }
                performClick();
            }
            if(scrolling||navigating)saveViewport(true);drawing=false;scrolling=false;navigating=false;blocked=false;repo.clearDraft();repo.notifyInkChanged();return true;
        }
        if(action==MotionEvent.ACTION_CANCEL) {pinch.onTouchEvent(event);cancelDraft();if(navigating||scrolling)saveViewport(true);drawing=false;navigating=false;scrolling=false;blocked=false;return true;}
        return true;
    }
    private void samples(MotionEvent event){
        for(int n=0;n<event.getHistorySize();n++)add(vp.pageX(event.getHistoricalX(n)),vp.pageY(event.getHistoricalY(n)));
        add(vp.pageX(event.getX()),vp.pageY(event.getY()));
    }
    private void add(float x,float y) {
        x=Math.max(0,Math.min(PageDocument.WIDTH,x));y=Math.max(0,Math.min(PageDocument.HEIGHT,y));
        if(points.size()>=32768)return;
        if(points.size()>=2&&x==points.get(points.size()-2)&&y==points.get(points.size()-1))return;
        if(repo.settings.tool==EditorSettings.ERASER&&!repo.settings.areaEraser) {
            float ax=points.size()>=2?points.get(points.size()-2):x,ay=points.size()>=2?points.get(points.size()-1):y;
            float[] sweep={ax,ay,x,y};
            for(PageDocument.Item i:repo.history.current.items)if(i.touchesVisibleInk(sweep,repo.settings.eraserWidth/2))removed.add(i.id);
        }
        points.add(x);points.add(y);
    }
    private void preview() {
        if(points.isEmpty())return;
        if(repo.settings.tool==EditorSettings.ERASER) {
            if(repo.settings.areaEraser)repo.erasing=new PageDocument.Mask(array(),repo.settings.eraserWidth);
            else repo.removing=new HashSet<>(removed);
        } else {
            float[] p=repo.settings.tool>=PageDocument.BOX?new float[]{points.get(0),points.get(1)}:array();
            repo.draft=new PageDocument.Item(-1,repo.settings.tool,repo.settings.color(),repo.settings.width(),p,Collections.emptyList(),false);
        }
        repo.notifyInkChanged();
    }
    float[] array() {float[] p=new float[points.size()];for(int n=0;n<p.length;n++)p[n]=points.get(n);return p;}
    public void cancelDraft() {drawing=false;repo.clearDraft();points.clear();repo.notifyInkChanged();}
    private void scrollTo(float x,float y) {
        if(horizontalScroll){float w=thumbWidth();vp.x=(x-w/2)/Math.max(1,vp.width-w)*Math.max(0,PageDocument.WIDTH-vp.pageWidth());}
        else{float h=thumbHeight();vp.y=(y-h/2)/Math.max(1,vp.height-h)*Math.max(0,PageDocument.HEIGHT-vp.pageHeight());}
        vp.clamp();saveViewport(false);
    }
    private void saveViewport(boolean persist) {repo.settings.zoom=vp.zoom;repo.settings.scrollX=vp.x;repo.settings.scrollY=vp.y;if(persist)repo.save();repo.notifyChanged();}
    public void fitWidth() {cancelDraft();vp.zoom=1;vp.x=0;vp.clamp();saveViewport(true);}
    public void topLeft() {cancelDraft();configure();vp.x=0;vp.y=0;saveViewport(true);}
    public void zoom(float factor) {cancelDraft();vp.zoomAt(factor,vp.width/2,vp.height/2);saveViewport(true);}
    static float focusX(MotionEvent e) {return (e.getX(0)+e.getX(1))/2;}
    static float focusY(MotionEvent e) {return (e.getY(0)+e.getY(1))/2;}
    @Override public boolean performClick() {super.performClick();return true;}
}
