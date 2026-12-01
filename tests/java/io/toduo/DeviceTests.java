package io.toduo;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public final class DeviceTests extends Instrumentation {
    ToDuoApp app;ToDuoApp.Repository repo;PageActivity activity;
    final ArrayList<String> passed=new ArrayList<>();
    String originalAuto,originalRotation;
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    void check(boolean value,String message){if(!value)throw new AssertionError(message);passed.add(message);}
    void main(Runnable action){runOnMainSync(action);waitForIdleSync();}
    void pause(long ms){SystemClock.sleep(ms);}
    void flush()throws Exception{repo.io.submit(()->{}).get(15,TimeUnit.SECONDS);waitForIdleSync();}
    @Override public void onStart(){
        Bundle result=new Bundle();PageStore.Snapshot original=null;
        try{
            app=(ToDuoApp)getTargetContext().getApplicationContext();
            for(int n=0;n<100&&app.repository==null;n++)pause(50);
            repo=app.repository;
            for(int n=0;n<100&&!repo.ready&&repo.error==null;n++)pause(50);
            check(repo.ready,"Saved page loaded");original=new PageStore.Snapshot(repo.history.current,repo.settings);
            originalAuto=shell("settings get system accelerometer_rotation").trim();originalRotation=shell("settings get system user_rotation").trim();shell("settings put system accelerometer_rotation 0");shell("settings put system user_rotation 1");
            Intent launch=new Intent(getTargetContext(),PageActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity=(PageActivity)startActivitySync(launch);pause(600);waitForIdleSync();
            check(app.session.presentation!=null&&app.session.presentation.isShowing(),"Right-hand Presentation opens on actual secondary display");
            check(app.session.presentation.getDisplay().getDisplayId()==2,"Secondary display ID detected as 2");
            check(activity.getDisplay().getDisplayId()==0,"Paper stays on display 0");
            check(app.session.editor.getWidth()>app.session.editor.getHeight(),"Resting view uses a landscape editor");
            main(()->{repo.history=new PageDocument.History(new PageDocument());repo.settings=new EditorSettings();repo.notifyChanged();});
            InkView ink=app.session.editor.ink;
            main(()->gesture(ink,new float[]{100,180,200,220,400,350,600,400},false));
            check(repo.history.current.items.size()==1,"Fast finger stroke commits once");
            float expected=100/((ink.getWidth()-ink.dp(44))/PageDocument.WIDTH*1.28f);
            check(Math.abs(repo.history.current.items.get(0).points[0]-expected)<.1,"Editor touch maps to page coordinates");
            main(()->windowGesture(new float[]{150,250,250,300,500,400}));
            check(repo.history.current.items.size()==2&&Math.abs(repo.history.current.items.get(1).points[0]-ink.vp.pageX(150))<.1,"Window touch dispatch reaches the correct page coordinate");main(()->repo.undo());
            main(()->{InkView paper=findInk(activity.findViewById(android.R.id.content));gesture(paper,new float[]{100,100,500,500},false);});
            check(repo.history.current.items.size()==1,"Main display blocks ink input");
            main(()->{app.session.editor.options(0);TextView width=findText(app.session.editor.popup.getContentView(),"7");if(width==null)throw new AssertionError("Missing thickness option");width.performClick();gesture(ink,new float[]{120,600,500,600},false);});
            check(repo.settings.penWidth==7&&repo.history.current.items.get(1).width==7,"Pen thickness menu changes actual stroke width");main(()->repo.undo());
            main(()->gesture(ink,new float[]{100,500,400,500},true));check(repo.history.current.items.size()==1,"Cancelled gesture does not commit");
            main(()->{repo.settings.tool=PageDocument.TICK;gesture(ink,new float[]{200,450},false);gesture(ink,new float[]{350,450},false);});
            check(repo.history.current.items.size()==3&&repo.history.current.items.get(2).kind==PageDocument.TICK,"Stamp mode places repeated ticks");
            main(()->repo.undo());check(repo.history.current.items.size()==2,"Undo removes one completed stamp");main(()->repo.redo());check(repo.history.current.items.size()==3,"Redo restores stamp");
            main(()->{repo.settings.tool=EditorSettings.ERASER;repo.settings.areaEraser=false;gesture(ink,new float[]{1,450,700,450},false);});
            check(repo.history.current.items.size()==1,"Fast stroke eraser removes touched stamps");main(()->repo.undo());check(repo.history.current.items.size()==3,"Erase gesture undoes as one command");
            main(()->{repo.settings.tool=0;multiTouch(ink);});check(repo.history.current.items.size()==3,"Two-finger pan and pinch leave no ink");
            check(repo.settings.zoom>1.28f&&repo.settings.scrollX>0,"Pinch magnifies and crops horizontally");
            main(()->ink.fitWidth());check(repo.settings.zoom==1&&repo.settings.scrollX==0,"Fit width resets horizontal crop");
            main(()->{repo.commit(repo.history.current.style(0xffe5efea,"Grid"));PageDocument before=repo.history.current;repo.commit(before.clear());check(repo.history.current.items.isEmpty()&&repo.history.current.pattern.equals("Grid"),"Clear keeps paper settings");repo.undo();check(repo.history.current==before,"Clear is undoable");});
            PageDocument document=repo.history.current;
            for(int theme=0;theme<5;theme++){final int index=theme;main(()->{repo.settings.theme=index;repo.settingsChanged();});check(repo.history.current==document,"Theme "+Theme.ALL[theme].name+" preserves ink and paper");}
            main(()->{app.session.editor.more();});check(app.session.editor.popup!=null&&app.session.editor.popup.isShowing(),"More menu opens on editor display");main(()->app.session.editor.popup.dismiss());
            directInputTests();renderTests();navigationTests();symbolTests();storageTests();exportTests();orientationTests();
            main(()->{repo.settings.zoom=1.75f;repo.settings.scrollX=140;repo.settings.scrollY=400;repo.settings.penColor=0xff8969b5;repo.settings.penWidth=7;repo.settings.highlightWidth=44;repo.settings.tool=1;repo.settingsChanged();});flush();
            PageStore.Snapshot saved=new PageStore(getTargetContext().getFilesDir()).read();check(saved.settings.zoom==1.75f&&saved.settings.scrollY==400&&saved.settings.penColor==0xff8969b5&&saved.settings.penWidth==7&&saved.settings.highlightWidth==44&&saved.settings.tool==1,"Atomic save preserves document and editor state");
            AppWidgetManager wm=AppWidgetManager.getInstance(getTargetContext());AppWidgetProviderInfo provider=null;
            for(AppWidgetProviderInfo info:wm.getInstalledProviders())if(info.provider.equals(new ComponentName(getTargetContext(),PageWidget.class)))provider=info;
            check(provider!=null&&provider.resizeMode==3&&provider.configure==null&&provider.updatePeriodMillis==0,"Widget is discoverable, resizable and needs no configuration or polling");
            check(provider.targetCellWidth==1&&provider.targetCellHeight==1&&provider.minHeight<=120,"Widget defaults fit small Cocoon grids");
            widgetHostTests();
            lifecycleTests();
            result.putString("stream","TODUO_TESTS_PASSED\n"+String.join("\n",passed)+"\n"+passed.size()+" assertions\n");
        }catch(Throwable e){result.putString("stream","TODUO_TESTS_FAILED\n"+android.util.Log.getStackTraceString(e)+"\nPassed: "+String.join("; ",passed));}
        finally{if(original!=null){PageStore.Snapshot snapshot=original;try{main(()->{repo.clearDraft();repo.history=new PageDocument.History(snapshot.document);repo.settings=snapshot.settings;repo.settingsChanged();});flush();}catch(Exception e){result.putString("restoreError",e.toString());}}try{if(originalAuto!=null)shell(originalAuto.equals("null")?"settings delete system accelerometer_rotation":"settings put system accelerometer_rotation "+originalAuto);if(originalRotation!=null)shell(originalRotation.equals("null")?"settings delete system user_rotation":"settings put system user_rotation "+originalRotation);}catch(Exception e){result.putString("rotationRestoreError",e.toString());}}
        finish(Activity.RESULT_OK,result);
    }
    static void event(InkView ink,int action,float x,float y,long start){MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,x,y,0);e.setSource(InputDevice.SOURCE_TOUCHSCREEN);ink.dispatchTouchEvent(e);e.recycle();}
    void windowGesture(float[] p){
        EditorView editor=app.session.editor;float[] screen=p.clone();Matrix transform=new Matrix();editor.ink.transformMatrixToGlobal(transform);transform.mapPoints(screen);
        View window=app.session.presentation.getWindow().getDecorView();long start=SystemClock.uptimeMillis();
        for(int n=0;n<screen.length;n+=2){MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),n==0?MotionEvent.ACTION_DOWN:MotionEvent.ACTION_MOVE,screen[n],screen[n+1],0);e.setSource(InputDevice.SOURCE_TOUCHSCREEN);window.dispatchTouchEvent(e);e.recycle();}
        MotionEvent up=MotionEvent.obtain(start,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,screen[screen.length-2],screen[screen.length-1],0);up.setSource(InputDevice.SOURCE_TOUCHSCREEN);window.dispatchTouchEvent(up);up.recycle();
    }
    static TextView findText(View root,String text){if(root instanceof TextView&&((TextView)root).getText().toString().equals(text))return (TextView)root;if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int n=0;n<group.getChildCount();n++){TextView found=findText(group.getChildAt(n),text);if(found!=null)return found;}}return null;}
    static InkView findInk(View root){if(root instanceof InkView)return (InkView)root;if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int n=0;n<group.getChildCount();n++){InkView found=findInk(group.getChildAt(n));if(found!=null)return found;}}return null;}
    static void gesture(InkView ink,float[] p,boolean cancel){long start=SystemClock.uptimeMillis();event(ink,MotionEvent.ACTION_DOWN,p[0],p[1],start);for(int n=2;n<p.length;n+=2)event(ink,MotionEvent.ACTION_MOVE,p[n],p[n+1],start);event(ink,cancel?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP,p[p.length-2],p[p.length-1],start);}
    static void multiTouch(InkView ink){
        long start=SystemClock.uptimeMillis();event(ink,MotionEvent.ACTION_DOWN,200,200,start);
        pointers(ink,MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),200,200,400,400,start);
        pointers(ink,MotionEvent.ACTION_MOVE,180,180,500,500,start);
        pointers(ink,MotionEvent.ACTION_MOVE,160,160,550,550,start);
        pointers(ink,MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),180,180,500,500,start);
        event(ink,MotionEvent.ACTION_UP,180,180,start);
    }
    static void pointers(InkView ink,int action,float x1,float y1,float x2,float y2,long start){
        pointerEvent(ink,action,x1,y1,x2,y2,start);
    }
    static void pointerEvent(View target,int action,float x1,float y1,float x2,float y2,long start){
        MotionEvent.PointerProperties[] pp={new MotionEvent.PointerProperties(),new MotionEvent.PointerProperties()};MotionEvent.PointerCoords[] pc={new MotionEvent.PointerCoords(),new MotionEvent.PointerCoords()};
        for(int n=0;n<2;n++){pp[n].id=n;pp[n].toolType=MotionEvent.TOOL_TYPE_FINGER;pc[n].pressure=1;pc[n].size=1;}
        pc[0].x=x1;pc[0].y=y1;pc[1].x=x2;pc[1].y=y2;
        MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,2,pp,pc,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);target.dispatchTouchEvent(e);e.recycle();
    }
    IconButton button(String icon){for(IconButton b:app.session.editor.buttons)if(b.icon.equals(icon))return b;throw new AssertionError("Missing button: "+icon);}
    void directInputTests()throws Exception{
        InkView ink=app.session.editor.ink;PageDocument.History original=repo.history;EditorSettings settings=repo.settings.copy();
        int[] uiUpdates={0},inkUpdates={0};Runnable ui=()->uiUpdates[0]++,drawing=()->inkUpdates[0]++;
        try{
            main(()->{repo.history=new PageDocument.History(new PageDocument());repo.settings.tool=0;repo.settings.penWidth=2;repo.settings.penColor=Color.BLACK;repo.settings.zoom=1.28f;repo.settings.scrollX=repo.settings.scrollY=0;repo.notifyChanged();repo.observe(ui);repo.observeInk(drawing);
                long start=SystemClock.uptimeMillis();event(ink,MotionEvent.ACTION_DOWN,220,220,start);
                MotionEvent move=MotionEvent.obtain(start,start+1,MotionEvent.ACTION_MOVE,220.15f,220.1f,0);move.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                float[] p={224,216,228,220,224,224,220,220.2f,220,220};for(int n=0;n<p.length;n+=2)move.addBatch(start+2+n/2,p[n],p[n+1],1,1,0);ink.dispatchTouchEvent(move);move.recycle();
                check(uiUpdates[0]==0&&inkUpdates[0]>0,"Live writing repaints ink without refreshing toolbar controls per sample");
                check(repo.draft!=null&&!repo.draft.smoothed&&repo.draft.points.length==14,"Tiny live loop retains every batched and subpixel sample without curve fitting");
                event(ink,MotionEvent.ACTION_UP,220,220,start);
            });
            PageDocument.Item loop=repo.history.current.items.get(0);
            check(!loop.smoothed&&Arrays.equals(loop.points,loop.pathPoints)&&loop.points[0]==loop.points[loop.points.length-2]&&loop.points[1]==loop.points[loop.points.length-1],"Committing a small closed loop preserves its exact closure and direct geometry");
            float tipX=ink.vp.pageX(224),tipY=ink.vp.pageY(216),centerX=ink.vp.pageX(224),centerY=ink.vp.pageY(220);
            Bitmap b=PageRenderer.export(repo.history.current);check(b.getPixel(Math.round(tipX),Math.round(tipY))!=repo.history.current.paper&&b.getPixel(Math.round(centerX),Math.round(centerY))==repo.history.current.paper,"Exported tiny loop reaches its sampled edge and keeps its center open");b.recycle();
            check(uiUpdates[0]==1,"Completed ink refreshes toolbar and history once");
        }finally{main(()->{repo.unobserve(ui);repo.unobserveInk(drawing);repo.history=original;repo.settings=settings;repo.settingsChanged();});}
    }
    static Bitmap snapshot(View view){Bitmap b=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);view.draw(new Canvas(b));return b;}
    static SymbolButton symbol(View root,int kind){if(root instanceof SymbolButton&&((SymbolButton)root).kind==kind)return (SymbolButton)root;if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int n=0;n<group.getChildCount();n++){SymbolButton found=symbol(group.getChildAt(n),kind);if(found!=null)return found;}}return null;}
    void navigationTests()throws Exception{
        InkView ink=app.session.editor.ink;PageDocument.History history=repo.history;
        try{
            main(()->{repo.history=new PageDocument.History(new PageDocument());repo.settings.zoom=2;repo.settings.scrollX=250;repo.settings.scrollY=300;repo.settings.viewport=true;repo.settingsChanged();});
            for(int theme=0;theme<Theme.ALL.length;theme++){final int index=theme;main(()->{repo.settings.theme=index;repo.settingsChanged();Bitmap b=snapshot(ink);int y=Math.round(ink.vp.y/Math.max(1,PageDocument.HEIGHT-ink.vp.pageHeight())*(ink.vp.height-ink.thumbHeight())+ink.thumbHeight()/2),x=Math.round(ink.vp.x/Math.max(1,PageDocument.WIDTH-ink.vp.pageWidth())*(ink.vp.width-ink.thumbWidth())+ink.thumbWidth()/2);int accent=Theme.ALL[index].accent;check(b.getPixel(ink.getWidth()-ink.dp(22),y)==accent&&b.getPixel(x,ink.getHeight()-ink.dp(22))==accent,"Right and bottom scrollbar thumbs follow theme "+Theme.ALL[index].name);b.recycle();});}
            main(()->gesture(ink,new float[]{ink.getWidth()-ink.dp(22),ink.vp.height-2},false));float bottom=repo.settings.scrollY;
            main(()->gesture(ink,new float[]{ink.vp.width-2,ink.getHeight()-ink.dp(22)},false));float right=repo.settings.scrollX;
            check(bottom>0&&right>0&&repo.settings.scrollY==bottom,"Right scrollbar moves vertically; bottom scrollbar moves horizontally and preserves vertical position");
            main(()->gesture(ink,new float[]{1,ink.getHeight()-ink.dp(22)},false));check(repo.settings.scrollX==0&&repo.settings.scrollY==bottom,"Bottom scrollbar returns to the left edge without changing vertical position");
            main(()->gesture(ink,new float[]{ink.getWidth()-ink.dp(22),1},false));check(repo.settings.scrollY==0&&repo.history.current.items.isEmpty(),"Right scrollbar returns to the top edge; neither scrollbar adds ink");
            main(()->{repo.settings.scrollX=250;repo.settings.scrollY=300;repo.settingsChanged();button("topLeft").performClick();});check(repo.settings.scrollX==0&&repo.settings.scrollY==0&&repo.settings.zoom==2,"Top-left button returns to page origin and keeps zoom");
            main(()->{check(app.session.editor.footer.getChildAt(0)==button("viewport"),"Viewport toggle is the bottom-left footer button");button("viewport").performClick();});flush();
            check(!repo.settings.viewport&&!new PageStore(getTargetContext().getFilesDir()).read().settings.viewport,"Viewport toggle hides the outline and persists the choice");
            main(()->button("viewport").performClick());check(repo.settings.viewport&&button("viewport").isSelected(),"Viewport toggle restores the themed outline");
        }finally{main(()->{repo.history=history;repo.settingsChanged();});}
    }
    void symbolTests()throws Exception{
        InkView ink=app.session.editor.ink;PageDocument.History history=repo.history;
        try{
            main(()->{repo.history=new PageDocument.History(new PageDocument());app.session.editor.symbols();});
            View menu=app.session.editor.popup.getContentView();check(symbol(menu,2)!=null&&symbol(menu,3)!=null&&symbol(menu,4)!=null&&findText(menu,"Empty box")==null,"Symbol picker shows native visual stamps instead of written symbol names");
            float penWidth=repo.settings.penWidth;
            main(()->findText(app.session.editor.popup.getContentView(),"144").performClick());check(repo.settings.symbolSize==144&&repo.settings.penWidth==penWidth&&app.session.editor.popup.isShowing(),"Symbol size choices keep previews open and leave pen thickness unchanged");
            main(()->{symbol(app.session.editor.popup.getContentView(),2).performClick();gesture(ink,new float[]{300,300},false);});
            PageDocument.Item large=repo.history.current.items.get(0);check(large.kind==2&&large.width==144,"Selected large size places a large symbol");
            main(()->{app.session.editor.symbols();findText(app.session.editor.popup.getContentView(),"24").performClick();symbol(app.session.editor.popup.getContentView(),3).performClick();gesture(ink,new float[]{500,500},false);});
            check(repo.history.current.items.get(1).width==24&&repo.history.current.items.get(0)==large,"Smaller symbol size changes new symbols while keeping existing symbols unchanged");
            main(()->{repo.settings.penWidth=12;repo.settings.tool=4;repo.settingsChanged();gesture(ink,new float[]{600,400},false);});
            check(repo.history.current.items.get(2).width==24,"Changing pen thickness leaves symbol size unchanged");flush();check(new PageStore(getTargetContext().getFilesDir()).read().settings.symbolSize==24,"Independent symbol size is saved durably");
            main(()->{repo.undo();repo.redo();});check(repo.history.current.items.get(1).width==24,"Symbol size survives undo and redo");
        }finally{main(()->{repo.history=history;repo.settings.tool=0;repo.settingsChanged();});}
    }
    void windowPinch(boolean spread){
        InkView ink=app.session.editor.ink;float cx=ink.vp.width/2,cy=ink.vp.height/2,r=Math.min(ink.vp.width,ink.vp.height)*.18f;
        long start=SystemClock.uptimeMillis();View window=app.session.presentation.getWindow().getDecorView();Matrix transform=new Matrix();ink.transformMatrixToGlobal(transform);
        float begin=spread?r:r*1.8f,end=spread?r*1.8f:r;float[] first={cx-begin,cy};transform.mapPoints(first);
        MotionEvent down=MotionEvent.obtain(start,SystemClock.uptimeMillis(),MotionEvent.ACTION_DOWN,first[0],first[1],0);down.setSource(InputDevice.SOURCE_TOUCHSCREEN);window.dispatchTouchEvent(down);down.recycle();
        for(int n=0;n<=8;n++){float radius=begin+(end-begin)*n/8;float[] p={cx-radius,cy,cx+radius,cy};transform.mapPoints(p);pointerEvent(window,n==0?MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT):MotionEvent.ACTION_MOVE,p[0],p[1],p[2],p[3],start);}
        float[] p={cx-end,cy,cx+end,cy};transform.mapPoints(p);pointerEvent(window,MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),p[0],p[1],p[2],p[3],start);
        MotionEvent up=MotionEvent.obtain(start,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,p[0],p[1],0);up.setSource(InputDevice.SOURCE_TOUCHSCREEN);window.dispatchTouchEvent(up);up.recycle();
    }
    void renderTests(){
        PageDocument curved=new PageDocument().add(new PageDocument.Item(500,0,Color.BLACK,8,new float[]{100,100,300,400,500,100}));
        Bitmap curve=PageRenderer.export(curved);check(curve.getPixel(275,287)==Color.BLACK&&curved.items.get(0).hit(275,287,1),"Rendered curves and eraser hit geometry agree");curve.recycle();
        PageDocument d=new PageDocument().add(new PageDocument.Item(501,0,Color.BLACK,12,new float[]{100,200,900,200}));
        d=d.add(new PageDocument.Item(502,1,Color.YELLOW,40,new float[]{100,200,900,200}));
        Bitmap before=PageRenderer.export(d);check(before.getPixel(500,200)==Color.BLACK,"Highlighter remains behind earlier opaque ink");check(before.getPixel(500,215)!=d.paper,"Highlighter is translucent on paper");before.recycle();
        PageDocument erased=d.erase(new float[]{500,170,500,230},60);Bitmap after=PageRenderer.export(erased);
        check(after.getPixel(500,200)==d.paper,"Area eraser clears only touched ink");check(after.getPixel(200,200)==Color.BLACK,"Area eraser keeps distant stroke segments");after.recycle();
        PageDocument grid=erased.style(0xffe5efea,"Grid");Bitmap pattern=PageRenderer.export(grid);check(pattern.getPixel(504,192)!=grid.paper,"Erasing preserves underlying grid");check(pattern.getWidth()==2200&&pattern.getHeight()==1700,"Export has landscape US Letter proportions at full page resolution");pattern.recycle();
        PageDocument future=erased.add(new PageDocument.Item(503,0,Color.RED,8,new float[]{450,200,550,200}));Bitmap fresh=PageRenderer.export(future);check(fresh.getPixel(500,200)==Color.RED,"Old area eraser does not erase future ink");fresh.recycle();
        Bitmap thumb=PageRenderer.thumbnail(future,2000);check(thumb.getWidth()==440&&thumb.getHeight()==340&&thumb.getAllocationByteCount()<=598400,"Widget bitmap is bounded US Letter in resting landscape orientation");thumb.recycle();
        PageDocument vertical=new PageDocument().style(0xffe5efea,"Vertical ruled");Bitmap lines=PageRenderer.export(vertical);check(lines.getPixel(24,100)!=vertical.paper&&lines.getPixel(100,72)==vertical.paper,"Vertical ruled paper draws perpendicular lines without horizontal rules");lines.recycle();
        PageDocument.History style=new PageDocument.History(new PageDocument());style.commit(style.current.style(0xfff5ecd7,"Vertical ruled"));check(style.undo()&&style.current.pattern.equals("Plain")&&style.redo()&&style.current.pattern.equals("Vertical ruled"),"Paper color and ruled direction undo and redo together");
    }
    boolean awaitWidgetColor(AppWidgetHostView view,int color){
        int[] pixel={0};
        for(int n=0;n<50;n++){
            main(()->{view.measure(View.MeasureSpec.makeMeasureSpec(440,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(340,View.MeasureSpec.EXACTLY));view.layout(0,0,440,340);Bitmap b=Bitmap.createBitmap(440,340,Bitmap.Config.ARGB_8888);view.draw(new Canvas(b));pixel[0]=b.getPixel(220,170);b.recycle();});
            if(pixel[0]==color)return true;pause(50);
        }
        return false;
    }
    void widgetHostTests()throws Exception{
        Context context=getTargetContext();AppWidgetManager manager=AppWidgetManager.getInstance(context);
        AppWidgetHost[] holder={null};AppWidgetHostView[] view={null};int[] id={-1};
        try{
            main(()->{holder[0]=new AppWidgetHost(context,0x544f44);id[0]=holder[0].allocateAppWidgetId();});
            getUiAutomation().adoptShellPermissionIdentity("android.permission.BIND_APPWIDGET");
            try{check(manager.bindAppWidgetIdIfAllowed(id[0],new ComponentName(context,PageWidget.class)),"Native test host binds the real widget provider");}finally{getUiAutomation().dropShellPermissionIdentity();}
            main(()->{holder[0].startListening();view[0]=holder[0].createView(context,id[0],manager.getAppWidgetInfo(id[0]));});flush();
            PageDocument blank=new PageDocument();PageWidget.update(context,blank,id);
            check(awaitWidgetColor(view[0],blank.paper),"RemoteViews host displays saved paper color");
            PageDocument line=blank.add(new PageDocument.Item(9900,0,Color.BLACK,120,new float[]{400,850,1800,850}));PageWidget.update(context,line,id);
            check(awaitWidgetColor(view[0],Color.BLACK),"Live RemoteViews update displays newly added ink");
            PageWidget.update(context,blank,id);check(awaitWidgetColor(view[0],blank.paper),"Repeated live RemoteViews update removes undone ink");
            PageDocument sage=blank.style(0xffe5efea,"Vertical ruled");PageWidget.update(context,sage,id);
            check(awaitWidgetColor(view[0],sage.paper),"Live RemoteViews update changes page color and ruled direction");
        }finally{main(()->{if(holder[0]!=null){holder[0].stopListening();if(id[0]>=0)holder[0].deleteAppWidgetId(id[0]);holder[0].deleteHost();}});}
    }
    void storageTests()throws Exception{
        File dir=new File(getTargetContext().getCacheDir(),"storage-test");dir.mkdirs();PageStore store=new PageStore(dir);
        PageDocument d=new PageDocument().add(new PageDocument.Item(50,0,0xff123456,7,new float[]{1.25f,2.5f,500,600})).erase(new float[]{500,600},30).style(0xfff5ecd7,"Ruled");EditorSettings s=new EditorSettings();s.areaEraser=true;s.theme=4;
        PageDocument direct=new PageDocument().add(new PageDocument.Item(51,0,Color.BLACK,2,new float[]{100,100,104,96,108,100,104,104,100,100},Collections.emptyList(),false));
        PageStore.Snapshot raw=PageStore.decode(PageStore.encode(new PageStore.Snapshot(direct,s)).toString());check(!raw.document.items.get(0).smoothed&&Arrays.equals(raw.document.items.get(0).pathPoints,direct.items.get(0).points),"Direct stroke geometry survives storage encoding and reload");
        PageDocument old=new PageDocument().add(new PageDocument.Item(52,0,Color.BLACK,4,new float[]{100,100,300,400,500,100}));JSONObject oldFile=PageStore.encode(new PageStore.Snapshot(old,s));oldFile.getJSONArray("items").getJSONObject(0).remove("smoothed");PageDocument.Item restored=PageStore.decode(oldFile.toString()).document.items.get(0);check(restored.smoothed&&Arrays.equals(restored.pathPoints,old.items.get(0).pathPoints),"Existing notes without a smoothing flag retain their original curved shape");
        store.write(new PageStore.Snapshot(d,s));PageStore.Snapshot roundtrip=store.read();check(roundtrip.document.items.size()==1&&roundtrip.document.items.get(0).masks.size()==1&&roundtrip.settings.theme==4&&roundtrip.document.items.get(0).points[0]==1.25f,"Vector ink, masks, paper and settings round-trip");
        File file=new File(dir,"page.json");File backup=new File(dir,"page.json.bak");check(file.renameTo(backup),"Create interrupted atomic write fixture");try(FileOutputStream out=new FileOutputStream(file)){out.write("partial".getBytes("UTF-8"));}check(store.read().document.items.size()==1,"Interrupted atomic write restores previous page");
        try(FileOutputStream out=new FileOutputStream(file)){out.write("corrupt".getBytes("UTF-8"));}
        boolean rejected=false;try{store.read();}catch(IOException expected){rejected=true;}check(rejected&&file.length()==7,"Corrupt file is rejected and preserved");file.delete();backup.delete();dir.delete();
        JSONObject legacy=PageStore.encode(new PageStore.Snapshot(d,s));legacy.put("version",1).remove("width");legacy.remove("height");PageStore.Snapshot migrated=PageStore.decode(legacy.toString());
        check(migrated.migrated&&migrated.document.items.get(0).masks.size()==1&&Math.abs(migrated.document.items.get(0).points[1]-2.5f*(1700f/1920))<.01,"Portrait page migration preserves ink and erase masks without clipping");
        PageStore.Snapshot again=PageStore.decode(PageStore.encode(migrated).toString());check(!again.migrated&&again.document.items.get(0).points[0]==migrated.document.items.get(0).points[0],"Landscape migration is written once and never applied twice");
        JSONObject oldLandscape=PageStore.encode(new PageStore.Snapshot(d,s));oldLandscape.put("version",2).put("width",1920).put("height",1080);PageStore.Snapshot letter=PageStore.decode(oldLandscape.toString());check(letter.migrated&&letter.document.items.size()==d.items.size()&&letter.document.items.get(0).masks.size()==1,"Earlier landscape page migrates safely to US Letter");
    }
    void exportTests()throws Exception{
        PageDocument before=repo.history.current;
        main(()->PngExport.export(repo));flush();
        boolean pickerReady=false;for(int n=0;n<40;n++){String windows=shell("dumpsys window displays");for(String line:windows.split("\n"))if(line.contains("mCurrentFocus=")&&line.contains("documentsui"))pickerReady=true;if(pickerReady)break;pause(100);}
        check(pickerReady,"Android's save picker is focused before interacting");pause(300);
        File[] files=new File(getTargetContext().getCacheDir(),"exports").listFiles();File newest=null;
        if(files!=null)for(File f:files)if(newest==null||f.lastModified()>newest.lastModified())newest=f;
        check(newest!=null&&newest.length()>0,"Export produces a PNG and opens Android's save picker");
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(newest.getAbsolutePath(),bounds);
        check(bounds.outWidth==2200&&bounds.outHeight==1700&&repo.history.current==before,"Exported PNG has full page resolution and leaves board unchanged");
        try(DataInputStream input=new DataInputStream(new FileInputStream(newest))){input.skipBytes(33);int size=input.readInt();byte[] type=new byte[4];input.readFully(type);check(size==9&&new String(type,"US-ASCII").equals("pHYs")&&input.readInt()==7874&&input.readInt()==7874&&input.readByte()==1,"PNG declares 200 DPI for physical 11 by 8.5 inch printing");}
        check(app.session.presentation==null&&app.session.external,"Editor yields the secondary display to the system picker");
        File destination=new File(getTargetContext().getCacheDir(),"export-destination-test.png");PngExport.write(getTargetContext(),newest,android.net.Uri.fromFile(destination));check(destination.length()==newest.length(),"Save writes the complete PNG to the selected destination");destination.delete();
        shell("input -d 2 keyevent KEYCODE_BACK");for(int n=0;n<60&&(app.session.editor==null||app.session.external);n++)pause(50);
        check(app.session.host==activity&&!activity.isFinishing()&&app.session.editor!=null,"Cancelling export restores the same two-screen session");
    }
    void orientationTests()throws Exception{
        String auto=shell("settings get system accelerometer_rotation").trim(),rotation=shell("settings get system user_rotation").trim();
        try{
            shell("settings put system accelerometer_rotation 0");
            for(int direction=0;direction<4;direction++){
                shell("settings put system user_rotation "+direction);
                int degrees=OrientationController.degreesForSystemRotation(direction);
                for(int n=0;n<40;n++){if(app.orientation.degrees==degrees)break;pause(75);}pause(150);
                InkView paper=findInk(activity.findViewById(android.R.id.content));
                check(paper.getRotation()==degrees&&app.session.editor.getRotation()==degrees,"Both displays follow system orientation "+direction);
                boolean wide=app.session.editor.getWidth()>app.session.editor.getHeight();check(app.session.editor.toolbar.getOrientation()==(wide?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL),"Toolbar moves with orientation "+direction);
                LinearLayout toolbar=app.session.editor.toolbar;check(toolbar.getLeft()>=0&&toolbar.getTop()>=0&&toolbar.getRight()<=app.session.editor.getWidth()&&toolbar.getBottom()<=app.session.editor.getHeight()&&toolbar.getWidth()>0&&toolbar.getHeight()>0,"All tool buttons stay inside the visible editor bounds in orientation "+direction);
                check(wide?toolbar.getLeft()==0&&app.session.editor.workArea.getLeft()==toolbar.getRight():toolbar.getTop()==0&&app.session.editor.workArea.getTop()==toolbar.getBottom(),"Toolbar is on the left in landscape and above the page in portrait "+direction);
                int count=repo.history.current.items.size();
                main(()->{repo.settings.zoom=2;repo.settings.scrollX=300;repo.settings.scrollY=100;repo.settingsChanged();windowPinch(true);});float expanded=repo.settings.zoom;
                check(expanded>2,"Spreading two fingers zooms in through rotated window "+direction);
                main(()->windowPinch(false));check(repo.settings.zoom<expanded&&repo.history.current.items.size()==count,"Pinching two fingers zooms out without ink through rotated window "+direction);
                main(()->{repo.settings.zoom=2;repo.settings.scrollX=300;repo.settings.scrollY=100;repo.settingsChanged();assertViewportBorder(paper);});
                main(()->assertFullLetterSheet(paper));
            }
            shell("settings put system accelerometer_rotation 1");pause(400);
            check(app.orientation.automatic&&app.orientation.active,"Auto-rotate follows the user's system setting");
            main(()->{int[] sensor={270,0,180,90};int[] expected={0,90,270,180};for(int n=0;n<sensor.length;n++){app.orientation.sensor.onOrientationChanged(sensor[n]);check(app.orientation.degrees==expected[n],"Auto-rotate sensor maps quadrant "+sensor[n]);}app.orientation.sensor.onOrientationChanged(-1);check(app.orientation.degrees==0,"Resting flat grip defaults to landscape");});
        }finally{
            shell(auto.equals("null")?"settings delete system accelerometer_rotation":"settings put system accelerometer_rotation "+auto);
            shell(rotation.equals("null")?"settings delete system user_rotation":"settings put system user_rotation "+rotation);
        }
    }
    void assertFullLetterSheet(InkView paper){
        PageDocument.History original=repo.history;boolean outline=repo.settings.viewport;Bitmap bitmap=null;
        try{repo.history=new PageDocument.History(new PageDocument().add(new PageDocument.Item(999,0,Color.BLACK,8,new float[]{4,80,PageDocument.WIDTH-4,80})));repo.settings.viewport=false;
            bitmap=Bitmap.createBitmap(paper.getWidth(),paper.getHeight(),Bitmap.Config.ARGB_8888);paper.draw(new Canvas(bitmap));int color=repo.history.current.paper,w=bitmap.getWidth(),h=bitmap.getHeight(),left=0,right=w-1,top=0,bottom=h-1;
            while(left<w&&bitmap.getPixel(left,h/2)!=color)left++;while(right>=0&&bitmap.getPixel(right,h/2)!=color)right--;while(top<h&&bitmap.getPixel(w/2,top)!=color)top++;while(bottom>=0&&bitmap.getPixel(w/2,bottom)!=color)bottom--;
            check(left>0&&right<w-1&&top>0&&bottom<h-1&&Math.abs((right-left+1)/(float)(bottom-top+1)-22f/17)<.02,"Whole US Letter sheet remains visible with margins and correct proportions");
        }finally{if(bitmap!=null)bitmap.recycle();repo.history=original;repo.settings.viewport=outline;repo.notifyChanged();}
    }
    void assertViewportBorder(InkView paper){
        PageDocument.History original=repo.history;boolean visible=repo.settings.viewport;Bitmap shown=null,hidden=null;
        try{
            repo.history=new PageDocument.History(new PageDocument());repo.settings.viewport=true;shown=snapshot(paper);
            float scale=Math.min((paper.getWidth()-2*paper.dp(16))/PageDocument.WIDTH,(paper.getHeight()-2*paper.dp(16))/PageDocument.HEIGHT);
            int x=Math.round((paper.getWidth()-PageDocument.WIDTH*scale)/2+repo.viewport.x*scale),y=Math.round((paper.getHeight()-PageDocument.HEIGHT*scale)/2+(repo.viewport.y+repo.viewport.pageHeight()/2)*scale),count=0;
            for(int dx=-paper.dp(5);dx<=paper.dp(5);dx++)if(shown.getPixel(x+dx,y)==Theme.of(repo.settings).accent)count++;
            check(count>=paper.dp(3)-1,"Viewport border renders a thick opaque theme accent at screen size");
            repo.settings.viewport=false;hidden=snapshot(paper);check(hidden.getPixel(x,y)==repo.history.current.paper,"Hiding the viewport removes its visible border");
        }finally{if(shown!=null)shown.recycle();if(hidden!=null)hidden.recycle();repo.history=original;repo.settings.viewport=visible;repo.notifyChanged();}
    }
    String shell(String command)throws IOException {ParcelFileDescriptor fd=getUiAutomation().executeShellCommand(command);try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}}
    void awaitEditor(){for(int n=0;n<60;n++){if(app.session.presentation!=null&&app.session.presentation.isShowing()&&app.session.host.getDisplay().getDisplayId()==0)return;pause(50);}}
    void lifecycleTests()throws Exception{
        shell("input -d 0 keyevent KEYCODE_HOME");pause(650);check(app.session.presentation==null,"Home dismisses editor surface");
        shell("am start -n io.toduo/.PageActivity");awaitEditor();check(app.session.presentation!=null&&app.session.presentation.isShowing(),"Reopen restores both displays");
        Presentation first=app.session.presentation;shell("am start -n io.toduo/.PageActivity");pause(350);check(app.session.presentation!=null&&(app.session.presentation==first||!first.isShowing()),"Repeated launch does not duplicate windows");
        shell("am start --display 2 -n io.toduo/.PageActivity");pause(800);check(app.session.host.getDisplay().getDisplayId()==0&&app.session.presentation!=null,"Launch from secondary display returns paper to display 0");
        shell("input -d 0 keyevent KEYCODE_APP_SWITCH");pause(650);check(app.session.presentation==null,"Recents dismisses editor surface");
        shell("am start -n io.toduo/.PageActivity");awaitEditor();
        shell("input -d 0 keyevent KEYCODE_SLEEP");pause(500);check(app.session.presentation==null,"Lock dismisses editor surface");
        shell("input -d 0 keyevent KEYCODE_WAKEUP");shell("wm dismiss-keyguard");pause(800);
        shell("am start -n io.toduo/.PageActivity");awaitEditor();check(app.session.presentation!=null,"Unlock restores editor with primary page");
        PageActivity active=app.session.host;main(()->app.session.presentation.onBackPressed());pause(500);check(app.session.presentation==null&&active.isFinishing(),"Back from editor exits entire session");
    }
}
