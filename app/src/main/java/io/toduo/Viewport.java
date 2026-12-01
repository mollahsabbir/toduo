package io.toduo;

public final class Viewport {
    public float width=1,height=1,zoom=1.28f,x=0,y=0;
    public float scale() { return width/PageDocument.WIDTH*zoom; }
    public float pageWidth() { return width/scale(); }
    public float pageHeight() { return height/scale(); }
    public float offsetX() { return pageWidth()>PageDocument.WIDTH?(width-PageDocument.WIDTH*scale())/2:0; }
    public float offsetY() { return pageHeight()>PageDocument.HEIGHT?(height-PageDocument.HEIGHT*scale())/2:0; }
    public float pageX(float screenX) { return x+(screenX-offsetX())/scale(); }
    public float pageY(float screenY) { return y+(screenY-offsetY())/scale(); }
    public void clamp() { zoom=Math.max(1,Math.min(4,zoom));x=Math.max(0,Math.min(Math.max(0,PageDocument.WIDTH-pageWidth()),x));y=Math.max(0,Math.min(Math.max(0,PageDocument.HEIGHT-pageHeight()),y)); }
    public void zoomAt(float factor,float sx,float sy) { float px=pageX(sx),py=pageY(sy);zoom*=factor;clamp();x=px-(sx-offsetX())/scale();y=py-(sy-offsetY())/scale();clamp(); }
    public void pan(float dx,float dy) { x-=dx/scale();y-=dy/scale();clamp(); }
}
