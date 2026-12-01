package io.toduo;

public final class EditorSettings {
    public static final int ERASER = 5;
    public int tool=PageDocument.PEN, penColor=0xff262629, highlightColor=0xffeed35b, theme=1;
    public float penWidth=4, highlightWidth=28, eraserWidth=52, symbolSize=48, zoom=1.28f, scrollX=0, scrollY=0;
    public boolean areaEraser=false, viewport=true;
    public EditorSettings copy() {
        EditorSettings s=new EditorSettings(); s.tool=tool; s.penColor=penColor; s.highlightColor=highlightColor; s.theme=theme;
        s.penWidth=penWidth;s.highlightWidth=highlightWidth;s.eraserWidth=eraserWidth;s.symbolSize=symbolSize;s.zoom=zoom;s.scrollX=scrollX;s.scrollY=scrollY;
        s.areaEraser=areaEraser;s.viewport=viewport;return s;
    }
    public int color() { return tool==PageDocument.HIGHLIGHT?highlightColor:tool==PageDocument.TICK?0xff33864c:tool==PageDocument.CROSS?0xffc34040:penColor; }
    public float width() { return tool==PageDocument.HIGHLIGHT?highlightWidth:tool==ERASER?eraserWidth:tool>=PageDocument.BOX?symbolSize:penWidth; }
}
