package io.toduo;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.widget.Toast;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

public final class PngExport {
    static void export(ToDuoApp.Repository repo){
        PageDocument snapshot=repo.history.current;
        repo.io.execute(()->{try{
            File folder=new File(repo.app.getCacheDir(),"exports");if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Could not create export folder");
            File file=new File(folder,"ToDuo-"+System.currentTimeMillis()+".png");Bitmap bitmap=PageRenderer.export(snapshot);
            try(OutputStream out=new FileOutputStream(file)){writePng(bitmap,out);}finally{bitmap.recycle();}
            File[] previous=folder.listFiles();if(previous!=null)for(File old:previous)if(old.lastModified()<System.currentTimeMillis()-7L*24*60*60*1000)old.delete();
            repo.main.post(()->{if(repo.app.session.host!=null&&!repo.app.session.host.isFinishing())repo.app.session.host.chooseExportDestination(file);});
        }catch(Exception e){repo.main.post(()->Toast.makeText(repo.app,"Export failed: "+e.getMessage(),Toast.LENGTH_LONG).show());}});
    }
    static void write(Context context,File png,Uri destination)throws IOException{
        try(InputStream in=new FileInputStream(png);OutputStream out=context.getContentResolver().openOutputStream(destination,"wt")){
            if(out==null)throw new IOException("Could not open the selected destination");byte[] buffer=new byte[16384];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
        }
    }
    static void writePng(Bitmap bitmap,OutputStream output)throws IOException{
        ByteArrayOutputStream encoded=new ByteArrayOutputStream();if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,encoded))throw new IOException("PNG encoding failed");byte[] png=encoded.toByteArray();
        if(png.length<33)throw new IOException("PNG header missing");output.write(png,0,33);
        int pixelsPerMeter=(int)Math.round(PageDocument.DPI/0.0254);
        byte[] physical=ByteBuffer.allocate(13).put("pHYs".getBytes(StandardCharsets.US_ASCII)).putInt(pixelsPerMeter).putInt(pixelsPerMeter).put((byte)1).array();
        DataOutputStream out=new DataOutputStream(output);out.writeInt(9);out.write(physical);CRC32 crc=new CRC32();crc.update(physical);out.writeInt((int)crc.getValue());
        int offset=33;while(offset+12<=png.length){int size=ByteBuffer.wrap(png,offset,4).getInt();if(size<0||(long)offset+size+12>png.length)throw new IOException("Invalid encoded PNG");boolean phys=png[offset+4]=='p'&&png[offset+5]=='H'&&png[offset+6]=='Y'&&png[offset+7]=='s';if(!phys)out.write(png,offset,size+12);offset+=size+12;}if(offset!=png.length)throw new IOException("Incomplete encoded PNG");
    }
}
