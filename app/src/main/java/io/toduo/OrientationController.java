package io.toduo;

import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.OrientationEventListener;
import java.util.*;

/** Follows Android rotation lock/auto-rotate while the Duo's actual windows remain in landscape. */
public final class OrientationController {
    final ToDuoApp app;
    public int degrees=0;
    boolean active,automatic;
    final ArrayList<Runnable> observers=new ArrayList<>();
    final OrientationEventListener sensor;
    final ContentObserver settings=new ContentObserver(new Handler(Looper.getMainLooper())){@Override public void onChange(boolean self){readSettings();}};
    OrientationController(ToDuoApp app){
        this.app=app;
        sensor=new OrientationEventListener(app){@Override public void onOrientationChanged(int value){
            if(!active||!automatic)return;if(value==ORIENTATION_UNKNOWN){applySystemRotation(1);return;}
            int quadrant=((value+45)/90)%4;int error=Math.abs(value-quadrant*90);error=Math.min(error,360-error);
            if(error<=25)applySystemRotation((4-quadrant)%4);
        }};
    }
    void start(){if(!active){active=true;app.getContentResolver().registerContentObserver(Settings.System.getUriFor(Settings.System.USER_ROTATION),false,settings);app.getContentResolver().registerContentObserver(Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),false,settings);}readSettings();}
    void stop(){if(!active)return;active=false;sensor.disable();app.getContentResolver().unregisterContentObserver(settings);}
    void readSettings(){
        if(!active)return;automatic=Settings.System.getInt(app.getContentResolver(),Settings.System.ACCELEROMETER_ROTATION,0)==1;
        if(automatic&&sensor.canDetectOrientation())sensor.enable();else{sensor.disable();applySystemRotation(Settings.System.getInt(app.getContentResolver(),Settings.System.USER_ROTATION,1));}
    }
    static int degreesForSystemRotation(int rotation){return ((1-Math.floorMod(rotation,4)+4)%4)*90;}
    void applySystemRotation(int rotation){
        int next=degreesForSystemRotation(rotation);if(next==degrees)return;degrees=next;
        app.repository.clearDraft();for(Runnable observer:new ArrayList<>(observers))observer.run();app.repository.notifyChanged();
    }
    void observe(Runnable observer){observers.add(observer);}
    void unobserve(Runnable observer){observers.remove(observer);}
}
