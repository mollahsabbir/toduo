package io.toduo;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.view.*;

/** One Activity owns both surfaces, so Home, Recents, Back, lock and task removal share a lifecycle. */
public final class DisplaySession implements DisplayManager.DisplayListener {
    final ToDuoApp app;
    final DisplayManager displays;
    PageActivity host;
    public Presentation presentation;
    public EditorView editor;
    boolean listening;
    boolean external;
    boolean minimized;
    ExportActivity exportActivity;
    int displayId=-1;
    int lastPrimaryRotation=-1;
    final Handler main=new Handler(Looper.getMainLooper());
    final Runnable hideWhenPaused=()->{if(host==null||!host.resumed)hide();};
    final Runnable refreshReturnedLauncher=this::refreshSavedWidget;
    void refreshSavedWidget(){app.repository.refreshWidgets();}
    void refreshAfterExit(){main.removeCallbacks(refreshReturnedLauncher);main.postDelayed(refreshReturnedLauncher,600);}
    final BroadcastReceiver system=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent intent){
        String action=intent.getAction();
        if(Intent.ACTION_SCREEN_OFF.equals(action))hide();
        else if(Intent.ACTION_USER_PRESENT.equals(action))show();
        else if(Intent.ACTION_CLOSE_SYSTEM_DIALOGS.equals(action)) {
            String reason=intent.getStringExtra("reason");
            if("homekey".equals(reason)||"recentapps".equals(reason)){minimized=true;app.orientation.stop();hide();refreshAfterExit();if(exportActivity!=null)exportActivity.cancel();if(host!=null&&"homekey".equals(reason))host.moveTaskToBack(true);}
        }
    }};
    DisplaySession(ToDuoApp app){this.app=app;displays=app.getSystemService(DisplayManager.class);}
    void attach(PageActivity activity){
        host=activity;if(!listening){displays.registerDisplayListener(this,new Handler(Looper.getMainLooper()));IntentFilter f=new IntentFilter();f.addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);f.addAction(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_USER_PRESENT);if(Build.VERSION.SDK_INT>=33)app.registerReceiver(system,f,Context.RECEIVER_EXPORTED);else app.registerReceiver(system,f);listening=true;}
        configureMain();
    }
    Display secondary(){
        for(Display d:displays.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION))if(d.getDisplayId()!=Display.DEFAULT_DISPLAY&&(d.getFlags()&Display.FLAG_PRIVATE)==0)return d;
        return null;
    }
    void configureMain(){
        if(host==null)return;
        if(secondary()==null){editor=new EditorView(host,app.repository);host.setContentView(new RotationFrame(host,editor));}
        else {host.setContentView(new RotationFrame(host,new InkView(host,app.repository,false)));}
    }
    void show(){
        main.removeCallbacks(hideWhenPaused);
        if(host==null||!host.resumed||host.isFinishing()||host.getDisplay().getDisplayId()!=Display.DEFAULT_DISPLAY||external||minimized||app.getSystemService(KeyguardManager.class).isKeyguardLocked())return;
        Display d=secondary();if(d==null)return;
        if(presentation!=null&&displayId==d.getDisplayId()&&presentation.isShowing())return;
        hide();displayId=d.getDisplayId();
        presentation=new Presentation(host,d,R.style.AppTheme){
            @Override protected void onCreate(Bundle saved){
                super.onCreate(saved);Window w=getWindow();
                w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
                WindowManager.LayoutParams params=w.getAttributes();params.screenOrientation=secondaryOrientation();w.setAttributes(params);
                editor=new EditorView(getContext(),app.repository);setContentView(new RotationFrame(getContext(),editor));
                w.setLayout(-1,-1);PageActivity.immersive(w);
            }
            @Override public void onBackPressed(){hide();if(host!=null){host.finishAndRemoveTask();}}
        };
        presentation.setOnCancelListener(dialog->{hide();if(host!=null)host.finishAndRemoveTask();});
        try{presentation.show();presentation.getWindow().setLayout(-1,-1);PageActivity.immersive(presentation.getWindow());}
        catch(WindowManager.InvalidDisplayException|WindowManager.BadTokenException e){presentation=null;editor=new EditorView(host,app.repository);host.setContentView(new RotationFrame(host,editor));}
    }
    void pause(){main.removeCallbacks(hideWhenPaused);main.postDelayed(hideWhenPaused,120);}
    void hide(){main.removeCallbacks(hideWhenPaused);if(editor!=null)editor.ink.cancelDraft();if(presentation!=null){Presentation old=presentation;presentation=null;old.dismiss();editor=null;app.repository.save();} }
    void detach(PageActivity activity){if(host!=activity)return;hide();host=null;if(listening){displays.unregisterDisplayListener(this);app.unregisterReceiver(system);listening=false;}}
    int secondaryOrientation(){
        return ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
    }
    void reconfigure(){if(host==null)return;Display primary=displays.getDisplay(Display.DEFAULT_DISPLAY);if(primary!=null)lastPrimaryRotation=primary.getRotation();app.repository.clearDraft();if(presentation!=null){Window w=presentation.getWindow();WindowManager.LayoutParams p=w.getAttributes();p.screenOrientation=secondaryOrientation();w.setAttributes(p);w.getDecorView().requestLayout();}app.repository.notifyChanged();}
    @Override public void onDisplayAdded(int id){hide();configureMain();show();}
    @Override public void onDisplayRemoved(int id){if(id==displayId){hide();configureMain();show();}}
    @Override public void onDisplayChanged(int id){if(id==Display.DEFAULT_DISPLAY){Display primary=displays.getDisplay(id);if(primary!=null&&primary.getRotation()!=lastPrimaryRotation)reconfigure();}else if(presentation!=null&&id==displayId)presentation.getWindow().getDecorView().requestLayout();}
}
