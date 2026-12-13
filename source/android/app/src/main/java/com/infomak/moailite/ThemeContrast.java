package com.infomak.moailite;
public final class ThemeContrast {
    private ThemeContrast(){}
    private static double linear(int n){double s=n/255.0;return s<=0.04045?s/12.92:Math.pow((s+0.055)/1.055,2.4);}
    public static int foreground(int rgb){double l=.2126*linear((rgb>>16)&255)+.7152*linear((rgb>>8)&255)+.0722*linear(rgb&255);return (l+.05)/.05>=1.05/(l+.05)?0xff000000:0xffffffff;}
}
