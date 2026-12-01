package io.toduo;

import java.util.*;

public final class ModelTests {
    static int checks;
    static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    static void near(float a,float b,String message){check(Math.abs(a-b)<.02f,message+" ("+a+" vs "+b+")");}
    public static void main(String[] args){
        PageDocument p=new PageDocument();PageDocument.History h=new PageDocument.History(p);
        PageDocument.Item line=new PageDocument.Item(1,0,0xff262629,8,new float[]{100,100,300,300});
        h.commit(p.add(line));check(h.current.items.size()==1,"commit stroke");check(p.items.isEmpty(),"immutable previous page");
        check(line.hit(200,200,2),"hit segment middle");check(!line.hit(200,100,2),"do not erase diagonal bounding box");
        check(!line.intersects(new float[]{200,90,250,90},5),"swept eraser avoids diagonal bounding box");
        check(line.intersects(new float[]{200,0,200,400},5),"fast sweep hits segment crossing");
        PageDocument.Item curve=new PageDocument.Item(90,0,0xff000000,8,new float[]{100,100,300,400,500,100});
        check(curve.hit(275,287.5f,2),"eraser follows the rendered quadratic curve");
        check(!curve.hit(300,400,2),"eraser avoids a smoothed-away control point");
        float[] loop={100,100,100.1f,99.9f,104,96,108,100,104,104,100,100};
        PageDocument.Item direct=new PageDocument.Item(91,0,0xff000000,1,loop,Collections.emptyList(),false);
        check(Arrays.equals(direct.pathPoints,loop)&&direct.hit(104,96,0),"direct small loop keeps every sample and reaches its extrema");
        check(!direct.hit(104,100,0),"direct small loop retains its open center");
        PageDocument maskedLoop=new PageDocument().add(direct).erase(new float[]{108,100},2);check(!maskedLoop.items.get(0).smoothed&&Arrays.equals(maskedLoop.items.get(0).pathPoints,loop),"masking direct ink does not round its geometry");
        check(h.undo()&&h.current==p,"undo stroke");check(h.redo()&&h.current.items.size()==1,"redo stroke");
        PageDocument erased=h.current.erase(new float[]{200,190,200,210},20);check(erased.items.size()==1,"area erase preserves vector element");
        check(erased.items.get(0).masks.size()==1,"area erase records bounded mask");check(line.masks.isEmpty(),"area erase preserves history");
        check(!erased.items.get(0).hit(200,200,0),"area-erased point no longer hits ink");
        check(erased.items.get(0).hit(110,110,0),"area eraser preserves distant ink");
        check(!erased.items.get(0).touchesVisibleInk(new float[]{200,199,200,201},1),"stroke eraser ignores area-erased ink");
        PageDocument styled=erased.style(0xffe5efea,"Grid");h.commit(styled);h.commit(styled.clear());
        check(h.current.items.isEmpty()&&h.current.pattern.equals("Grid")&&h.current.paper==0xffe5efea,"clear preserves paper settings");
        check(h.undo()&&h.current==styled,"clear is undoable");h.undo();check(h.current.items.get(0).masks.isEmpty(),"undo style and area edit");
        h.commit(h.current.add(new PageDocument.Item(2,2,0xff262629,48,new float[]{500,500})));check(!h.canRedo(),"new edit discards redo");
        check(h.current.remove(Collections.singleton(2L)).items.size()==1,"stamp erased as whole item");
        for(int i=0;i<90;i++)h.commit(h.current.style(0xff000000+i,"Plain"));check(h.undoCount()==64,"history is bounded");
        try{new PageDocument.Item(3,0,0,4,new float[]{Float.NaN,1});throw new AssertionError("NaN accepted");}catch(IllegalArgumentException expected){checks++;}
        Viewport v=new Viewport();v.width=1200;v.height=600;v.clamp();float x=v.pageX(380),y=v.pageY(410);v.zoomAt(1.5f,380,410);
        near(v.pageX(380),x,"pinch anchor x");near(v.pageY(410),y,"pinch anchor y");
        float oldX=v.x,oldY=v.y,scale=v.scale();v.pan(-40,-70);near(v.x,oldX+40/scale,"pan x in page units");near(v.y,oldY+70/scale,"pan y in page units");
        v.x=9999;v.y=9999;v.clamp();near(v.x,PageDocument.WIDTH-v.pageWidth(),"horizontal crop clamp");near(v.y,PageDocument.HEIGHT-v.pageHeight(),"vertical clamp");
        v.zoom=1;v.clamp();near(v.x,0,"fit width clears horizontal crop");
        Viewport tall=new Viewport();tall.width=100;tall.height=1000;tall.zoom=1;tall.clamp();check(tall.offsetY()>0,"short page centers on tall viewport");near(tall.pageY(tall.offsetY()),0,"centered page inverse transform");
        v.zoomAt(100,400,300);near(v.zoom,4,"pinch stops at maximum zoom");v.zoomAt(.01f,400,300);near(v.zoom,1,"pinch stops at fit width");
        System.out.println("PASS: "+checks+" document, eraser, history and transform assertions");
    }
}
