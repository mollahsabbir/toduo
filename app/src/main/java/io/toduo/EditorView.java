package io.toduo;

import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;

public final class EditorView extends LinearLayout {
    final ToDuoApp.Repository repo;
    public final InkView ink;
    final LinearLayout toolbar,footer,workArea;
    final TextView zoomLabel;
    final ArrayList<IconButton> buttons=new ArrayList<>();
    PopupWindow popup;
    private String lastError;
    private boolean arranged,landscape;
    final Runnable update=()->refresh();
    public EditorView(Context c,ToDuoApp.Repository repo) {
        super(c);this.repo=repo;setOrientation(VERTICAL);
        toolbar=new LinearLayout(c);toolbar.setGravity(Gravity.CENTER);
        tool("pen","Pen",()->tool(PageDocument.PEN));tool("highlight","Highlighter",()->tool(PageDocument.HIGHLIGHT));
        tool("eraser","Eraser",()->tool(EditorSettings.ERASER));tool("symbols","Symbols",()->symbols());
        tool("undo","Undo",()->{inkCancel();repo.undo();});tool("redo","Redo",()->{inkCancel();repo.redo();});tool("more","More",()->more());
        workArea=new LinearLayout(c);workArea.setOrientation(VERTICAL);
        ink=new InkView(c,repo,true);workArea.addView(ink,new LayoutParams(-1,0,1));
        footer=new LinearLayout(c);footer.setGravity(Gravity.CENTER_VERTICAL);footer.setPadding(dp(8),0,dp(8),0);workArea.addView(footer,new LayoutParams(-1,dp(48)));
        footer.addView(icon("viewport","Hide editor viewport",()->{repo.settings.viewport=!repo.settings.viewport;repo.settingsChanged();}),new LayoutParams(dp(48),dp(48)));
        footer.addView(icon("topLeft","Go to top-left corner",()->ink.topLeft()),new LayoutParams(dp(48),dp(48)));
        IconButton fit=icon("fit","Fit width",()->ink.fitWidth());footer.addView(fit,new LayoutParams(dp(48),dp(48)));
        zoomLabel=label("",13);zoomLabel.setGravity(Gravity.CENTER);zoomLabel.setContentDescription("Editor zoom");footer.addView(zoomLabel,new LayoutParams(0,-1,1));
        footer.addView(icon("minus","Zoom out",()->ink.zoom(1/1.2f)),new LayoutParams(dp(48),dp(48)));
        footer.addView(icon("plus","Zoom in",()->ink.zoom(1.2f)),new LayoutParams(dp(48),dp(48)));
        arrange(false);refresh();
    }
    void arrange(boolean wide){
        if(arranged&&landscape==wide)return;arranged=true;landscape=wide;if(popup!=null)popup.dismiss();
        removeAllViews();setOrientation(wide?HORIZONTAL:VERTICAL);toolbar.setOrientation(wide?VERTICAL:HORIZONTAL);
        for(int n=0;n<toolbar.getChildCount();n++)toolbar.getChildAt(n).setLayoutParams(new LayoutParams(wide?dp(48):0,wide?0:dp(48),1));
        if(wide){addView(toolbar,new LayoutParams(dp(56),-1));addView(workArea,new LayoutParams(0,-1,1));}
        else{addView(toolbar,new LayoutParams(-1,dp(56)));addView(workArea,new LayoutParams(-1,0,1));}
    }
    @Override protected void onMeasure(int ws,int hs){arrange(MeasureSpec.getSize(ws)>MeasureSpec.getSize(hs));super.onMeasure(ws,hs);}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);if(w!=ow||h!=oh)ink.cancelDraft();}
    private void inkCancel() {if(ink!=null)ink.cancelDraft();}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView label(String text,int sp) {TextView v=new TextView(getContext());v.setText(text);v.setTextSize(sp);v.setTextColor(Theme.of(repo.settings).ink);return v;}
    IconButton icon(String name,String label,Runnable action) {IconButton b=new IconButton(getContext(),name,label);b.setOnClickListener(v->action.run());buttons.add(b);return b;}
    void tool(String icon,String label,Runnable action) {toolbar.addView(icon(icon,label,action),new LayoutParams(0,dp(48),1));}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();repo.observe(update);refresh();}
    @Override protected void onDetachedFromWindow(){repo.unobserve(update);if(popup!=null)popup.dismiss();super.onDetachedFromWindow();}
    void refresh(){
        Theme t=Theme.of(repo.settings);setBackgroundColor(t.shell);toolbar.setBackgroundColor(t.toolbar);footer.setBackgroundColor(t.toolbar);zoomLabel.setTextColor(t.ink);
        zoomLabel.setText(Math.round(repo.settings.zoom*100)+"%");
        int active=repo.settings.tool;
        for(IconButton b:buttons){b.theme=t;b.setSelected(b.icon.equals("pen")&&active==0||b.icon.equals("highlight")&&active==1||b.icon.equals("eraser")&&active==5||b.icon.equals("symbols")&&active>=2&&active<=4||b.icon.equals("viewport")&&repo.settings.viewport);
            if(b.icon.equals("viewport")){String label=repo.settings.viewport?"Hide editor viewport":"Show editor viewport";b.setContentDescription(label);b.setTooltipText(label);}
            b.setEnabled(repo.ready&&(!b.icon.equals("undo")||repo.history.canUndo())&&(!b.icon.equals("redo")||repo.history.canRedo()));b.invalidate();}
        if(repo.error!=null&&!repo.error.equals(lastError)&&isAttachedToWindow()) {lastError=repo.error;menu("Storage",body->{TextView error=label(repo.error+". Your existing saved file is preserved.",16);error.setPadding(dp(12),dp(12),dp(12),dp(20));body.addView(error);row(body,"Close",()->popup.dismiss());});}
    }
    void tool(int tool) {inkCancel();if(repo.settings.tool==tool)options(tool);else{repo.settings.tool=tool;repo.settingsChanged();}}
    void menu(String title,Consumer<LinearLayout> content) {
        if(popup!=null)popup.dismiss();
        Theme theme=Theme.of(repo.settings);LinearLayout outer=new LinearLayout(getContext());outer.setOrientation(VERTICAL);outer.setPadding(dp(12),dp(12),dp(12),dp(12));
        GradientDrawable bg=new GradientDrawable();bg.setColor(theme.toolbar);bg.setCornerRadius(dp(16));outer.setBackground(bg);
        TextView heading=label(title,20);heading.setTypeface(null,Typeface.BOLD);heading.setPadding(dp(12),dp(8),dp(12),dp(12));outer.addView(heading);
        ScrollView scroll=new ScrollView(getContext());GradientDrawable thumb=new GradientDrawable();thumb.setColor(theme.accent);thumb.setCornerRadius(dp(4));scroll.setVerticalScrollbarThumbDrawable(thumb);scroll.setEdgeEffectColor(theme.accent);
        LinearLayout body=new LinearLayout(getContext());body.setOrientation(VERTICAL);scroll.addView(body);outer.addView(scroll,new LayoutParams(-1,-2));content.accept(body);
        int width=Math.min(dp(360),Math.max(dp(220),getWidth()-dp(32)));int max=Math.max(dp(180),getHeight()-dp(40));
        outer.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(max,MeasureSpec.AT_MOST));
        int height=Math.min(max,outer.getMeasuredHeight());boolean swap=((ToDuoApp)getContext().getApplicationContext()).orientation.degrees%180!=0;
        popup=new PopupWindow(new RotationFrame(getContext(),outer),swap?height:width,swap?width:height,true);popup.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));popup.setElevation(dp(12));popup.setOutsideTouchable(true);popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);popup.showAtLocation(this,Gravity.CENTER,0,0);
    }
    TextView row(LinearLayout body,String title,Runnable action) {
        TextView v=label(title,16);v.setGravity(Gravity.CENTER_VERTICAL);v.setPadding(dp(12),0,dp(12),0);v.setMinHeight(dp(48));v.setContentDescription(title);v.setFocusable(true);v.setBackground(new RippleDrawable(ColorStateList.valueOf((Theme.of(repo.settings).accent&0xffffff)|0x44000000),null,new ColorDrawable(Color.WHITE)));v.setOnClickListener(w->action.run());body.addView(v,new LayoutParams(-1,-2));return v;
    }
    void caption(LinearLayout body,String text) {TextView l=label(text,12);l.setAlpha(.7f);l.setPadding(dp(12),dp(12),dp(12),dp(4));body.addView(l);}
    void options(int tool) {
        menu(tool==0?"Pen":tool==1?"Highlighter":"Eraser",body->{
            if(tool==5) {
                row(body,(repo.settings.areaEraser?"":"✓  ")+"Stroke eraser",()->{repo.settings.areaEraser=false;repo.settingsChanged();popup.dismiss();});
                row(body,(repo.settings.areaEraser?"✓  ":"")+"Area eraser",()->{repo.settings.areaEraser=true;repo.settingsChanged();popup.dismiss();});
            } else {
                caption(body,tool==0?"Ink":"Highlight");
                colors(body,tool==0?new int[]{0xff262629,0xff437fb4,0xff33864c,0xffc34040,0xff8969b5,0xffffffff}:new int[]{0xffeed35b,0xff9cd99b,0xff8fcde3,0xffe7a0bd,0xffc4abe8},tool==0?new String[]{"Graphite","Blue","Green","Red","Purple","White"}:new String[]{"Yellow","Green","Blue","Pink","Purple"},tool==0?repo.settings.penColor:repo.settings.highlightColor,color->{if(tool==0)repo.settings.penColor=color;else repo.settings.highlightColor=color;repo.settingsChanged();popup.dismiss();});
            }
            caption(body,tool==EditorSettings.ERASER?"Size":"Thickness");sizeChoices(body,tool,false);
        });
    }
    void sizeChoices(LinearLayout body,int tool,boolean symbols){
        float[] widths=symbols?new float[]{24,48,84,144}:tool==0?new float[]{2,4,7,12}:tool==1?new float[]{16,28,44,64}:new float[]{24,52,88,140};
        LinearLayout line=new LinearLayout(getContext());body.addView(line);
        for(float w:widths){TextView choice=label(""+(int)w,16);choice.setGravity(Gravity.CENTER);choice.setContentDescription((symbols?"Size ":"Width ")+(int)w);choice.setMinHeight(dp(48));float selected=symbols?repo.settings.symbolSize:tool==0?repo.settings.penWidth:tool==1?repo.settings.highlightWidth:repo.settings.eraserWidth;
            if(selected==w){choice.setBackgroundColor(Theme.of(repo.settings).selected);choice.setTextColor(Theme.of(repo.settings).accent);}line.addView(choice,new LayoutParams(0,dp(48),1));choice.setOnClickListener(v->{if(symbols)repo.settings.symbolSize=w;else if(tool==0)repo.settings.penWidth=w;else if(tool==1)repo.settings.highlightWidth=w;else repo.settings.eraserWidth=w;repo.settingsChanged();if(symbols)symbols();else popup.dismiss();});}
    }
    interface ColorPicked{void accept(int color);}
    void colors(LinearLayout body,int[] palette,String[] names,int selected,ColorPicked pick) {
        LinearLayout line=new LinearLayout(getContext());body.addView(line,new LayoutParams(-1,dp(52)));
        for(int n=0;n<palette.length;n++){final int color=palette[n];TextView v=label(selected==color?"✓":"",18);v.setGravity(Gravity.CENTER);v.setTextColor(Color.luminance(color)>.45?0xff262629:Color.WHITE);v.setContentDescription(names[n]+(selected==color?", selected":""));v.setTooltipText(names[n]);v.setFocusable(true);
            GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(22));bg.setStroke(dp(selected==color?3:1),selected==color?Theme.of(repo.settings).accent:(Theme.of(repo.settings).ink&0xffffff)|0x66000000);v.setBackground(bg);
            LayoutParams p=new LayoutParams(0,dp(44),1);p.setMargins(dp(3),dp(4),dp(3),dp(4));line.addView(v,p);v.setOnClickListener(w->pick.accept(color));}
    }
    void symbols(){inkCancel();menu("Symbols",body->{LinearLayout previews=new LinearLayout(getContext());body.addView(previews);for(int kind=PageDocument.BOX;kind<=PageDocument.CROSS;kind++){final int symbol=kind;SymbolButton button=new SymbolButton(getContext(),repo,kind);previews.addView(button,new LayoutParams(0,dp(104),1));button.setOnClickListener(v->{repo.settings.tool=symbol;repo.settingsChanged();popup.dismiss();});}caption(body,"Size");sizeChoices(body,0,true);});}
    void more(){inkCancel();menu("More",body->{
        caption(body,"Paper pattern");LinearLayout patterns=new LinearLayout(getContext());body.addView(patterns);
        for(String name:new String[]{"Plain","Ruled","Vertical ruled","Grid"}){TextView v=label(name.equals("Vertical ruled")?"Vertical":name,15);v.setContentDescription(name.equals("Ruled")?"Horizontal ruled":name);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(48));if(repo.history.current.pattern.equals(name))v.setBackgroundColor(Theme.of(repo.settings).selected);patterns.addView(v,new LayoutParams(0,dp(48),1));v.setOnClickListener(w->{repo.commit(repo.history.current.style(repo.history.current.paper,name));popup.dismiss();});}
        caption(body,"Page color");colors(body,new int[]{0xfffffef9,0xfff5ecd7,0xffffffff,0xffe5efea,0xff292d32},new String[]{"Warm white","Cream","White","Sage","Charcoal"},repo.history.current.paper,color->{repo.commit(repo.history.current.style(color,repo.history.current.pattern));popup.dismiss();});
        row(body,"Theme · "+Theme.of(repo.settings).name,()->themes());
        row(body,(repo.settings.viewport?"✓  ":"")+"Show editor viewport",()->{repo.settings.viewport=!repo.settings.viewport;repo.settingsChanged();popup.dismiss();});
        row(body,"Export PNG",()->{popup.dismiss();PngExport.export(repo);});
        if(AppWidgetManager.getInstance(getContext()).isRequestPinAppWidgetSupported())row(body,"Add page widget",()->{popup.dismiss();AppWidgetManager.getInstance(getContext()).requestPinAppWidget(new ComponentName(getContext(),PageWidget.class),null,null);});
        row(body,"Clear page…",()->confirmClear()).setTextColor(0xffc34040);
    });}
    void themes(){menu("Theme",body->{for(int n=0;n<Theme.ALL.length;n++){final int index=n;Theme t=Theme.ALL[n];TextView tile=row(body,(repo.settings.theme==n?"✓  ":"")+t.name,()->{repo.settings.theme=index;repo.settingsChanged();popup.dismiss();});tile.setTextColor(t.ink);GradientDrawable bg=new GradientDrawable();bg.setColor(t.toolbar);bg.setCornerRadius(dp(8));bg.setStroke(dp(2),t.accent);tile.setBackground(bg);LayoutParams p=(LayoutParams)tile.getLayoutParams();p.setMargins(dp(4),dp(4),dp(4),dp(4));tile.setLayoutParams(p);}});}
    void confirmClear(){menu("Clear page?",body->{TextView info=label("Remove all ink and symbols. Paper settings stay. You can undo this.",15);info.setPadding(dp(12),dp(8),dp(12),dp(16));body.addView(info);row(body,"Cancel",()->popup.dismiss());row(body,"Clear page",()->{repo.commit(repo.history.current.clear());popup.dismiss();}).setTextColor(0xffc34040);});}
}
