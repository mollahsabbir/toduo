package io.toduo;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.RemoteViews;

public final class PageWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context context,AppWidgetManager manager,int[] ids){refresh(context,ids);}
    @Override public void onAppWidgetOptionsChanged(Context context,AppWidgetManager manager,int id,Bundle options){refresh(context,new int[]{id});}
    private void refresh(Context context,int[] ids){
        final PendingResult pending=goAsync();ToDuoApp app=(ToDuoApp)context.getApplicationContext();
        app.repository.io.execute(()->{try{PageStore.Snapshot snapshot=new PageStore(context.getFilesDir()).read();update(context,snapshot.document,ids);}catch(Exception ignored){}finally{pending.finish();}});
    }
    static void updateAll(Context context,PageDocument document){AppWidgetManager m=AppWidgetManager.getInstance(context);int[] ids=m.getAppWidgetIds(new ComponentName(context,PageWidget.class));if(ids.length>0)update(context,document,ids);}
    static void update(Context context,PageDocument document,int[] ids){
        AppWidgetManager manager=AppWidgetManager.getInstance(context);
        for(int id:ids){
            Bundle options=manager.getAppWidgetOptions(id);int dp=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,220);
            int width=Math.max(110,Math.min(440,Math.round(dp*context.getResources().getDisplayMetrics().density)));
            Bitmap bitmap=PageRenderer.thumbnail(document,width);RemoteViews views=new RemoteViews(context.getPackageName(),R.layout.page_widget);
            views.setImageViewBitmap(R.id.widget_page,bitmap);
            Intent launch=Intent.makeMainActivity(new ComponentName(context,PageActivity.class)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            ActivityOptions activityOptions=ActivityOptions.makeBasic().setLaunchDisplayId(android.view.Display.DEFAULT_DISPLAY);
            if(android.os.Build.VERSION.SDK_INT>=35)activityOptions.setPendingIntentCreatorBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
            PendingIntent click=PendingIntent.getActivity(context,id,launch,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE,activityOptions.toBundle());
            views.setOnClickPendingIntent(R.id.widget_root,click);views.setOnClickPendingIntent(R.id.widget_page,click);
            // RemoteViews owns the bitmap until the launcher applies the update.
            manager.updateAppWidget(id,views);
        }
    }
}
