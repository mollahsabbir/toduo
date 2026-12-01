package io.toduo;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.view.*;
import android.widget.Toast;
import java.io.File;

public final class PageActivity extends Activity {
    ToDuoApp app;
    boolean resumed;
    int routeAttempts;
    final Runnable restoreSurfaces=()->{
        if(!resumed||isFinishing()||app.session.external)return;
        if(getDisplay()!=null&&getDisplay().getDisplayId()!=Display.DEFAULT_DISPLAY){
            app.session.hide();
            if(routeAttempts++<4){
                Intent primary=new Intent(this,PageActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_NO_USER_ACTION|Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(primary,ActivityOptions.makeBasic().setLaunchDisplayId(Display.DEFAULT_DISPLAY).toBundle());
                scheduleRestore(false);
            }
        }else app.session.show();
    };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);app=(ToDuoApp)getApplication();setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);immersive(getWindow());
        app.session.attach(this);
    }
    void scheduleRestore(boolean reset) {
        if(reset)routeAttempts=0;
        getWindow().getDecorView().removeCallbacks(restoreSurfaces);
        // singleTask reparenting can finish after onNewIntent/onResume have returned.
        getWindow().getDecorView().postDelayed(restoreSurfaces,180);
    }
    @Override protected void onResume(){super.onResume();setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);resumed=true;if(app!=null){app.orientation.start();app.session.minimized=false;if(getDisplay().getDisplayId()==0)app.session.show();scheduleRestore(true);}}
    @Override protected void onPause(){resumed=false;getWindow().getDecorView().removeCallbacks(restoreSurfaces);if(app!=null){app.orientation.stop();app.session.pause();}super.onPause();}
    @Override protected void onStop(){if(app!=null){app.session.hide();app.session.refreshAfterExit();}super.onStop();}
    @Override protected void onDestroy(){if(app!=null)app.session.detach(this);super.onDestroy();}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(app!=null){app.session.minimized=false;if(resumed)app.orientation.start();scheduleRestore(true);}}
    @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);immersive(getWindow());if(app!=null){app.session.reconfigure();scheduleRestore(true);}}
    @Override public void onBackPressed(){if(app!=null)app.session.hide();finishAndRemoveTask();}
    void chooseExportDestination(File file){
        app.session.external=true;app.session.hide();
        Intent save=new Intent(this,ExportActivity.class).putExtra("pngName",file.getName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_NO_ANIMATION);
        Display secondary=app.session.secondary();int display=secondary==null?Display.DEFAULT_DISPLAY:secondary.getDisplayId();
        try{startActivity(save,ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle());}
        catch(ActivityNotFoundException|SecurityException e){app.session.external=false;app.session.show();Toast.makeText(this,"Could not open the PNG picker",Toast.LENGTH_LONG).show();}
    }
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus){immersive(getWindow());if(app!=null&&resumed)app.session.show();}}
    static void immersive(Window window){
        window.setDecorFitsSystemWindows(false);window.setStatusBarColor(android.graphics.Color.TRANSPARENT);window.setNavigationBarColor(android.graphics.Color.TRANSPARENT);
        window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        if(window.getInsetsController()!=null){window.getInsetsController().hide(WindowInsets.Type.systemBars());window.getInsetsController().setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);}
    }
}
