package io.toduo;

import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Versioned, atomic storage; called only by the repository's single IO executor. */
public final class PageStore {
    private final AtomicFile file;
    public static final class Snapshot {
        public final PageDocument document; public final EditorSettings settings;
        public final boolean migrated;
        public Snapshot(PageDocument d,EditorSettings s) { this(d,s,false); }
        Snapshot(PageDocument d,EditorSettings s,boolean migrated) { document=d;settings=s.copy();this.migrated=migrated; }
    }
    public PageStore(File directory) { file=new AtomicFile(new File(directory,"page.json")); }
    public Snapshot read() throws IOException {
        if(!file.getBaseFile().exists() && !new File(file.getBaseFile()+".bak").exists()) return new Snapshot(new PageDocument(),new EditorSettings());
        try(InputStream in=file.openRead(); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] b=new byte[8192]; int n;
            while((n=in.read(b))!=-1) { out.write(b,0,n); if(out.size()>32*1024*1024) throw new IOException("Saved page is too large"); }
            return decode(new String(out.toByteArray(),StandardCharsets.UTF_8));
        } catch(JSONException|IllegalArgumentException e) { throw new IOException("Saved page is invalid; the original file has been preserved",e); }
    }
    public void write(Snapshot snapshot) throws IOException {
        FileOutputStream stream=null;
        try { byte[] bytes=encode(snapshot).toString().getBytes(StandardCharsets.UTF_8);if(bytes.length>32*1024*1024)throw new IOException("Page exceeds the storage limit");stream=file.startWrite();stream.write(bytes);file.finishWrite(stream); }
        catch(Exception e) { if(stream!=null) file.failWrite(stream); throw new IOException("Could not save the page",e); }
    }
    static JSONArray floats(float[] values) throws JSONException { JSONArray a=new JSONArray();for(float v:values)a.put((double)v);return a; }
    static float[] points(JSONArray a,int[] budget) throws JSONException {
        int count=a.length();budget[0]+=count;
        if(count<2 || count%2!=0 || budget[0]>2000000) throw new JSONException("Invalid point count");
        float[] p=new float[count];for(int i=0;i<count;i++) { p[i]=(float)a.getDouble(i);if(!Float.isFinite(p[i])||Math.abs(p[i])>100000)throw new JSONException("Invalid coordinate"); }return p;
    }
    static JSONObject encode(Snapshot s) throws JSONException {
        JSONObject root=new JSONObject().put("version",3).put("width",(int)PageDocument.WIDTH).put("height",(int)PageDocument.HEIGHT).put("unitsPerInch",PageDocument.DPI).put("paper",s.document.paper).put("pattern",s.document.pattern);
        JSONArray items=new JSONArray();
        for(PageDocument.Item i:s.document.items) {
            JSONArray masks=new JSONArray();for(PageDocument.Mask m:i.masks)masks.put(new JSONObject().put("width",m.width).put("points",floats(m.points)));
            items.put(new JSONObject().put("id",i.id).put("kind",i.kind).put("color",i.color).put("width",i.width).put("points",floats(i.points)).put("masks",masks).put("smoothed",i.smoothed));
        }
        EditorSettings e=s.settings;
        root.put("items",items).put("editor",new JSONObject().put("tool",e.tool).put("penColor",e.penColor).put("highlightColor",e.highlightColor)
            .put("penWidth",e.penWidth).put("highlightWidth",e.highlightWidth).put("eraserWidth",e.eraserWidth).put("symbolSize",e.symbolSize).put("areaEraser",e.areaEraser)
            .put("theme",e.theme).put("viewport",e.viewport).put("zoom",e.zoom).put("x",e.scrollX).put("y",e.scrollY));
        return root;
    }
    static float number(JSONObject o,String key,float fallback,float min,float max) {
        double v=o.optDouble(key,fallback);return Double.isFinite(v)?(float)Math.max(min,Math.min(max,v)):fallback;
    }
    static Snapshot decode(String json) throws JSONException {
        JSONObject r=new JSONObject(json);int version=r.getInt("version");if(version<1||version>3) throw new JSONException("Unsupported document version");
        if(version==2&&(r.getInt("width")!=1920||r.getInt("height")!=1080))throw new JSONException("Unsupported legacy page dimensions");
        if(version==3&&(r.getInt("width")!=(int)PageDocument.WIDTH||r.getInt("height")!=(int)PageDocument.HEIGHT))throw new JSONException("Unsupported page dimensions");
        List<PageDocument.Item> items=new ArrayList<>();JSONArray a=r.getJSONArray("items");if(a.length()>20000)throw new JSONException("Too many strokes");int[] budget={0};Set<Long> ids=new HashSet<>();
        for(int n=0;n<a.length();n++) {
            JSONObject o=a.getJSONObject(n);int kind=o.getInt("kind");if(kind<0||kind>4)throw new JSONException("Invalid tool");
            long id=o.getLong("id");if(!ids.add(id))throw new JSONException("Duplicate ink ID");
            List<PageDocument.Mask> masks=new ArrayList<>();JSONArray ms=o.optJSONArray("masks");
            if(ms!=null)for(int j=0;j<ms.length();j++){ JSONObject m=ms.getJSONObject(j);masks.add(new PageDocument.Mask(points(m.getJSONArray("points"),budget),number(m,"width",52,1,500))); }
            items.add(new PageDocument.Item(id,kind,o.getInt("color"),number(o,"width",4,0.5f,500),points(o.getJSONArray("points"),budget),masks,o.optBoolean("smoothed",true)));
        }
        EditorSettings s=new EditorSettings();JSONObject e=r.optJSONObject("editor");
        if(e!=null) {
            s.tool=Math.max(0,Math.min(5,e.optInt("tool",0)));s.penColor=e.optInt("penColor",s.penColor)|0xff000000;s.highlightColor=e.optInt("highlightColor",s.highlightColor)|0xff000000;
            s.penWidth=number(e,"penWidth",4,1,24);s.highlightWidth=number(e,"highlightWidth",28,8,100);s.eraserWidth=number(e,"eraserWidth",52,12,180);
            s.symbolSize=number(e,"symbolSize",48,12,288);
            s.theme=Math.max(0,Math.min(4,e.optInt("theme",1)));s.areaEraser=e.optBoolean("areaEraser",false);s.viewport=e.optBoolean("viewport",true);
            s.zoom=number(e,"zoom",1.28f,1,4);s.scrollX=number(e,"x",0,0,PageDocument.WIDTH);s.scrollY=number(e,"y",0,0,PageDocument.HEIGHT);
        }
        if(version<3){
            float oldWidth=version==1?1080:1920,oldHeight=version==1?1920:1080;
            List<PageDocument.Item> letter=new ArrayList<>();float scale=Math.min(PageDocument.WIDTH/oldWidth,PageDocument.HEIGHT/oldHeight),offsetX=(PageDocument.WIDTH-oldWidth*scale)/2,offsetY=(PageDocument.HEIGHT-oldHeight*scale)/2;
            for(PageDocument.Item item:items){List<PageDocument.Mask> masks=new ArrayList<>();for(PageDocument.Mask mask:item.masks)masks.add(new PageDocument.Mask(fitPoints(mask.points,scale,offsetX,offsetY),mask.width*scale));letter.add(new PageDocument.Item(item.id,item.kind,item.color,item.width*scale,fitPoints(item.points,scale,offsetX,offsetY),masks,item.smoothed));}
            items=letter;s.scrollX=0;s.scrollY=0;
        }
        return new Snapshot(new PageDocument(items,r.getInt("paper"),r.optString("pattern","Plain")),s,version<3);
    }
    static float[] fitPoints(float[] original,float scale,float offsetX,float offsetY){float[] points=original.clone();for(int n=0;n<points.length;n+=2){points[n]=points[n]*scale+offsetX;points[n+1]=points[n+1]*scale+offsetY;}return points;}
}
