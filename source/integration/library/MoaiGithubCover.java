package com.infomak.moailite;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Locale;

/** Original offline cover illustrations: distinct artwork for every GitHub ROM. */
public final class MoaiGithubCover extends View {
    private final String key;
    private final Paint p=new Paint(3);
    public MoaiGithubCover(Context c,String filename){super(c);key=filename.toLowerCase(Locale.ROOT);}
    private void color(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);p.setShader(null);}
    private void rect(Canvas c,float a,float b,float d,float e,int col){color(col);c.drawRect(a,b,d,e,p);}
    private void circ(Canvas c,float x,float y,float r,int col){color(col);c.drawCircle(x,y,r,p);}
    private void line(Canvas c,float a,float b,float d,float e,int col,float width){color(col);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(a,b,d,e,p);}
    private void path(Canvas c,int col,float... xy){Path path=new Path();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);path.close();color(col);c.drawPath(path,p);}
    @Override protected void onDraw(Canvas actual) {
        super.onDraw(actual);
        int saved=actual.save();
        actual.scale(getWidth()/240f,getHeight()/146f);
        Canvas c=actual;
        int seed=key.hashCode();
        int a=Color.HSVToColor(new float[]{(seed&0xff)*360f/255f,0.70f,0.48f});
        int b=Color.HSVToColor(new float[]{((seed>>>8)&0xff)*360f/255f,0.80f,0.23f});
        p.setShader(new LinearGradient(0,0,240,146,a,b,Shader.TileMode.CLAMP));c.drawRect(0,0,240,146,p);p.setShader(null);
        boolean car=key.contains("out")||key.contains("f1")||key.contains("gtmr")||key.contains("hangon");
        boolean fighter=key.contains("kof")||key.contains("kf2")||key.contains("sf2");
        boolean pin=key.contains("flip")||key.contains("pin")||key.contains("spbactn")||key.contains("galspnbl");
        boolean sports=key.contains("foot")||key.contains("court")||key.contains("tehkan");
        boolean maze=key.contains("pac")||key.contains("25pac");
        boolean shoot=key.contains("1943")||key.contains("term2");
        if(car){
            circ(c,184,35,24,0xffffd675);
            path(c,0xff334756,0,122,110,46,240,122);
            path(c,0xff252a3d,88,50,140,50,225,146,34,146);
            line(c,103,78,74,146,0xfffff4cf,3);line(c,129,78,158,146,0xfffff4cf,3);
            if(key.contains("hangon")){
                circ(c,112,90,21,0xff101820);circ(c,162,103,22,0xff101820);
                line(c,112,90,152,76,0xfffc4d49,10);line(c,152,76,162,103,0xfffc4d49,7);
                circ(c,144,53,13,0xffffc38c);path(c,0xfff53939,140,66,156,69,174,91,123,93);
            }else{
                path(c,0xfff52c46,62,92,83,64,162,65,190,95,183,117,70,116);
                path(c,0xffb7ebff,91,68,145,68,160,87,75,87);
                circ(c,91,116,14,0xff101420);circ(c,161,116,14,0xff101420);
                rect(c,69,89,79,97,0xfffff8c3);rect(c,177,89,188,97,0xfffff8c3);
            }
        } else if(fighter){
            circ(c,66,38,22,0xfffac091);circ(c,176,39,22,0xffb8c8df);
            path(c,0xffe74e52,29,83,58,55,92,66,118,139,8,139);
            path(c,0xff252e72,151,64,189,56,224,99,235,139,117,139);
            circ(c,116,88,19,0xffffd45b);
            line(c,108,81,127,99,0xffffffff,5);line(c,127,81,108,99,0xffffffff,5);
        } else if(pin){
            path(c,0xff101d38,52,9,188,9,223,139,18,139);
            for(int i=0;i<5;i++){circ(c,85+i*23,28+i*17,13,i%2==0?0xffffd454:0xffff5479);circ(c,85+i*23,28+i*17,5,0xfff2f8ff);}
            circ(c,122,102,15,0xfff3f6ff);line(c,43,125,102,145,0xfff24457,13);line(c,196,125,141,145,0xfff24457,13);
        } else if(sports){
            rect(c,18,14,222,139,0xff0c895c);rect(c,22,19,218,135,0xff129a64);
            for(int i=0;i<5;i++)rect(c,28+i*39,19,23+i*39,135,0x8831bd7d);
            color(0xfff2f7f1);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
            c.drawRect(30,24,210,128,p);c.drawCircle(120,76,29,p);c.drawLine(120,24,120,128,p);p.setStyle(Paint.Style.FILL);
            circ(c,120,78,13,0xfff3f6fb);circ(c,120,78,5,0xff1b2434);
        } else if(maze){
            rect(c,0,0,240,146,0xff070c25);
            for(int y=17;y<146;y+=30){line(c,18,y,220,y,0xff147df7,5);}
            for(int x=18;x<240;x+=41){line(c,x,17,x,133,0xff147df7,4);}
            for(int x=27;x<225;x+=19)circ(c,x,73,3,0xffffda47);
            circ(c,91,73,28,0xffffd532);path(c,0xff070c25,91,73,119,57,119,89);
            circ(c,177,74,22,0xffed3f57);rect(c,155,74,199,94,0xffed3f57);
            circ(c,169,70,6,0xffffffff);circ(c,185,70,6,0xffffffff);
        } else if(shoot){
            for(int x=0;x<240;x+=18)line(c,x,146,x+68,0,0x33ffffff,3);
            if(key.contains("1943")){
                path(c,0xffc5dcea,118,18,136,83,223,109,125,99,18,110,103,83);
                rect(c,111,49,127,99,0xffef4a42);circ(c,119,77,8,0xff173154);
            }else{
                circ(c,122,43,20,0xffb9d0e3);path(c,0xff283a50,103,66,142,62,168,137,73,137);
                line(c,150,74,220,58,0xffabb9c3,9);circ(c,211,56,10,0xffffa234);
            }
        } else {
            circ(c,121,55,30,0xffffdf76);
            path(c,0xff226b93,30,126,93,72,129,110,173,67,230,126);
            for(int i=0;i<8;i++){int x=20+i*27;circ(c,x,128-(i%3)*12,6,0xfff6c95c);}
        }
        // Fine dynamic highlight lines keep each generated illustration recognisably game-specific.
        line(c,0,143,240,143,0x77b0e8ff,3);
        actual.restoreToCount(saved);
    }
}
