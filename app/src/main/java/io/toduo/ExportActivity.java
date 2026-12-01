package io.toduo;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.io.File;

/** A temporary secondary task owns the system picker, keeping the paper's task on display 0. */
public final class ExportActivity extends Activity {
    static final int SAVE=42;
    ToDuoApp app;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);app=(ToDuoApp)getApplication();app.session.exportActivity=this;app.session.external=true;app.session.hide();
        String name=getIntent().getStringExtra("pngName");
        if(name==null||!name.matches("ToDuo-[0-9]+\\.png")||!new File(getCacheDir(),"exports/"+name).isFile()){finishAndRemoveTask();return;}
        if(state==null){
            Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/png").putExtra(Intent.EXTRA_TITLE,name);
            try{startActivityForResult(save,SAVE);}catch(ActivityNotFoundException e){Toast.makeText(this,"No document picker is installed",Toast.LENGTH_LONG).show();finishAndRemoveTask();}
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=SAVE)return;
        if(result==RESULT_OK&&data!=null&&data.getData()!=null){
            File png=new File(getCacheDir(),"exports/"+getIntent().getStringExtra("pngName"));Uri destination=data.getData();
            app.repository.io.execute(()->{String message;try{PngExport.write(app,png,destination);message="PNG saved";}catch(Exception e){message="Could not save PNG: "+e.getMessage();}final String text=message;app.repository.main.post(()->Toast.makeText(app,text,Toast.LENGTH_LONG).show());});
        }
        finishAndRemoveTask();
    }
    void cancel(){finishActivity(SAVE);finishAndRemoveTask();}
    @Override protected void onDestroy(){
        if(app!=null&&app.session.exportActivity==this){app.session.exportActivity=null;app.session.external=false;if(app.session.host!=null)app.session.host.scheduleRestore(true);app.session.show();}
        super.onDestroy();
    }
}
