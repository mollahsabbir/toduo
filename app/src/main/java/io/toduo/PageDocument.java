package io.toduo;

import java.util.*;

public final class PageDocument {
    public static final int DPI=200;
    public static final float WIDTH = 2200, HEIGHT = 1700;
    public static final int PEN = 0, HIGHLIGHT = 1, BOX = 2, TICK = 3, CROSS = 4;
    public final List<Item> items;
    public final int paper;
    public final String pattern;

    public PageDocument() { this(Collections.emptyList(), 0xfffffef9, "Plain"); }
    public PageDocument(List<Item> items, int paper, String pattern) {
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
        this.paper = paper | 0xff000000;
        this.pattern = Arrays.asList("Plain", "Ruled", "Vertical ruled", "Grid").contains(pattern) ? pattern : "Plain";
    }
    public PageDocument add(Item item) {
        List<Item> result = new ArrayList<>(items); result.add(item);
        return new PageDocument(result, paper, pattern);
    }
    public PageDocument remove(Set<Long> ids) {
        List<Item> result = new ArrayList<>();
        for (Item i : items) if (!ids.contains(i.id)) result.add(i);
        return result.size() == items.size() ? this : new PageDocument(result, paper, pattern);
    }
    public PageDocument erase(float[] points, float diameter) {
        List<Item> result = new ArrayList<>(); boolean changed = false;
        Mask mask = new Mask(points, diameter);
        for (Item i : items) {
            if (i.intersects(points, diameter / 2)) { result.add(i.masked(mask)); changed = true; }
            else result.add(i);
        }
        return changed ? new PageDocument(result, paper, pattern) : this;
    }
    public PageDocument style(int color, String lines) {
        return paper == color && pattern.equals(lines) ? this : new PageDocument(items, color, lines);
    }
    public PageDocument clear() { return items.isEmpty() ? this : new PageDocument(Collections.emptyList(), paper, pattern); }

    public static final class Mask {
        public final float[] points;
        public final float width;
        public Mask(float[] p, float w) { points = p.clone(); width = w; }
    }
    public static final class Item {
        public final long id;
        public final int kind, color;
        public final float width;
        public final boolean smoothed;
        public final float[] points;
        public final float[] pathPoints;
        public final List<Mask> masks;
        public final float left, top, right, bottom;
        public Item(long id, int kind, int color, float width, float[] points) {
            this(id, kind, color, width, points, Collections.emptyList());
        }
        public Item(long id, int kind, int color, float width, float[] p, List<Mask> masks) {
            this(id,kind,color,width,p,masks,true);
        }
        public Item(long id, int kind, int color, float width, float[] p, List<Mask> masks,boolean smoothed) {
            if (p.length < 2 || p.length % 2 != 0 || width <= 0 || !Float.isFinite(width)) throw new IllegalArgumentException("Invalid ink");
            this.id = id; this.kind = kind; this.color = color; this.width = width;
            this.smoothed=smoothed;this.points = p.clone(); this.pathPoints=smoothed&&kind<BOX?smooth(p):this.points;this.masks = Collections.unmodifiableList(new ArrayList<>(masks));
            float l = p[0], r = l, t = p[1], b = t;
            for (int n = 0; n < p.length; n += 2) {
                if (!Float.isFinite(p[n]) || !Float.isFinite(p[n + 1])) throw new IllegalArgumentException("Invalid point");
                l = Math.min(l, p[n]); r = Math.max(r, p[n]); t = Math.min(t, p[n + 1]); b = Math.max(b, p[n + 1]);
            }
            float padding = (kind >= BOX ? width / 2 : width / 2 + 2);
            left = l - padding; right = r + padding; top = t - padding; bottom = b + padding;
        }
        Item masked(Mask mask) { List<Mask> m = new ArrayList<>(masks); m.add(mask); return new Item(id, kind, color, width, points, m,smoothed); }
        public boolean hit(float x, float y, float radius) {
            if (x + radius < left || x - radius > right || y + radius < top || y - radius > bottom) return false;
            float reach = radius + width / 2;
            if (kind >= BOX) return true;
            boolean touched = pathPoints.length == 2 && distance2(x, y, pathPoints[0], pathPoints[1]) <= reach * reach;
            for (int n = 2; n < pathPoints.length && !touched; n += 2)
                touched = segmentDistance2(x, y, pathPoints[n - 2], pathPoints[n - 1], pathPoints[n], pathPoints[n + 1]) <= reach * reach;
            if (!touched) return false;
            for (Mask mask : masks) if (onPath(x, y, mask.points, Math.max(0, mask.width / 2 - radius))) return false;
            return true;
        }
        boolean intersects(float[] p, float radius) {
            for (int n = 0; n < p.length; n += 2) {
                if (hit(p[n], p[n + 1], radius)) return true;
                if (n >= 2 && segmentTouchesRect(p[n-2], p[n-1], p[n], p[n+1], left-radius, top-radius, right+radius, bottom+radius)) {
                    if(kind>=BOX)return true;
                    float reach=radius+width/2;
                    if(pathPoints.length==2 && segmentDistance2(pathPoints[0],pathPoints[1],p[n-2],p[n-1],p[n],p[n+1])<=reach*reach)return true;
                    for(int j=2;j<pathPoints.length;j+=2)
                        if(segmentsDistance2(p[n-2],p[n-1],p[n],p[n+1],pathPoints[j-2],pathPoints[j-1],pathPoints[j],pathPoints[j+1])<=reach*reach)return true;
                }
            }
            return false;
        }
        boolean touchesVisibleInk(float[] p,float radius) {
            if(masks.isEmpty())return intersects(p,radius);
            for(int n=0;n<p.length;n+=2){
                if(hit(p[n],p[n+1],radius))return true;
                if(n>=2){float dx=p[n]-p[n-2],dy=p[n+1]-p[n-1];int steps=(int)Math.ceil(Math.hypot(dx,dy)/Math.max(1,radius/2));
                    for(int step=1;step<steps;step++){float t=step/(float)steps;if(hit(p[n-2]+t*dx,p[n-1]+t*dy,radius))return true;}}
            }
            return false;
        }
    }
    // Preserve legacy curve geometry for rendering and erasing.
    static float[] smooth(float[] p) {
        if(p.length<=4)return p.clone();
        ArrayList<Float> out=new ArrayList<>();float x=p[0],y=p[1];out.add(x);out.add(y);
        for(int n=2;n<p.length-2;n+=2){
            float cx=p[n],cy=p[n+1],ex=(cx+p[n+2])/2,ey=(cy+p[n+3])/2;
            double bend=Math.hypot(x-2*cx+ex,y-2*cy+ey)/4;
            int steps=Math.max(1,Math.min(64,(int)Math.ceil(Math.sqrt(bend/.25))));
            for(int step=1;step<=steps;step++){float t=step/(float)steps,u=1-t;out.add(u*u*x+2*u*t*cx+t*t*ex);out.add(u*u*y+2*u*t*cy+t*t*ey);}
            x=ex;y=ey;
        }
        out.add(p[p.length-2]);out.add(p[p.length-1]);float[] result=new float[out.size()];for(int n=0;n<result.length;n++)result[n]=out.get(n);return result;
    }
    public static boolean onPath(float x, float y, float[] p, float radius) {
        if (p.length == 2) return distance2(x,y,p[0],p[1]) <= radius*radius;
        for (int n = 2; n < p.length; n += 2) if (segmentDistance2(x,y,p[n-2],p[n-1],p[n],p[n+1]) <= radius*radius) return true;
        return false;
    }
    static boolean segmentTouchesRect(float x1, float y1, float x2, float y2, float l, float t, float r, float b) {
        float[] p = {-(x2-x1), x2-x1, -(y2-y1), y2-y1};
        float[] q = {x1-l, r-x1, y1-t, b-y1}; float lo=0, hi=1;
        for(int i=0;i<4;i++) { if(p[i]==0) { if(q[i]<0) return false; } else { float z=q[i]/p[i]; if(p[i]<0) lo=Math.max(lo,z); else hi=Math.min(hi,z); if(lo>hi) return false; } }
        return true;
    }
    static float distance2(float x,float y,float a,float b) { return (x-a)*(x-a)+(y-b)*(y-b); }
    static float segmentDistance2(float x,float y,float ax,float ay,float bx,float by) {
        float dx=bx-ax,dy=by-ay,d=dx*dx+dy*dy;
        float f=d==0?0:Math.max(0,Math.min(1,((x-ax)*dx+(y-ay)*dy)/d));
        return distance2(x,y,ax+f*dx,ay+f*dy);
    }
    static float segmentsDistance2(float ax,float ay,float bx,float by,float cx,float cy,float dx,float dy) {
        float abx=bx-ax,aby=by-ay,cdx=dx-cx,cdy=dy-cy,den=abx*cdy-aby*cdx;
        if(Math.abs(den)>0.00001f){float t=((cx-ax)*cdy-(cy-ay)*cdx)/den,u=((cx-ax)*aby-(cy-ay)*abx)/den;if(t>=0&&t<=1&&u>=0&&u<=1)return 0;}
        return Math.min(Math.min(segmentDistance2(ax,ay,cx,cy,dx,dy),segmentDistance2(bx,by,cx,cy,dx,dy)),Math.min(segmentDistance2(cx,cy,ax,ay,bx,by),segmentDistance2(dx,dy,ax,ay,bx,by)));
    }

    public static final class History {
        public PageDocument current;
        private final Deque<PageDocument> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
        public History(PageDocument page) { current = page; }
        public boolean commit(PageDocument next) {
            if (next == current) return false;
            undo.addLast(current); while(undo.size()>64) undo.removeFirst(); redo.clear(); current=next; return true;
        }
        public boolean undo() { if(undo.isEmpty()) return false; redo.addLast(current); current=undo.removeLast(); return true; }
        public boolean redo() { if(redo.isEmpty()) return false; undo.addLast(current); current=redo.removeLast(); return true; }
        public boolean canUndo() { return !undo.isEmpty(); }
        public boolean canRedo() { return !redo.isEmpty(); }
        public int undoCount() { return undo.size(); }
    }
}
