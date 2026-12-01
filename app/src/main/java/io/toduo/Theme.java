package io.toduo;

import android.graphics.Color;

public final class Theme {
    public final String name; public final int shell,toolbar,accent,ink,selected;
    private Theme(String name,String shell,String bar,String accent,String ink,String selected) {
        this.name=name;this.shell=Color.parseColor(shell);toolbar=Color.parseColor(bar);this.accent=Color.parseColor(accent);this.ink=Color.parseColor(ink);this.selected=Color.parseColor(selected);
    }
    public static final Theme[] ALL={
        new Theme("GC","#4D4B91","#39376E","#E9CA49","#F5F3FF","#555185"),
        new Theme("16Bit","#D9D3C7","#E9E5DD","#437FB4","#343B42","#CCDBE7"),
        new Theme("Black","#242629","#34373B","#BCC0C7","#F3F3F4","#51565E"),
        new Theme("Ice Blue","#357C80","#D5ECE9","#338F8C","#214D50","#B8DAD7"),
        new Theme("Clear Purple","#8C79AD","#E5DDF0","#8969B5","#4E3965","#D3C1E5")};
    public static Theme of(EditorSettings s) { return ALL[Math.max(0,Math.min(4,s.theme))]; }
}
