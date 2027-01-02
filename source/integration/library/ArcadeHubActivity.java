package com.infomak.moailite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

/** Equal-weight TV Arcade tiles.
 * Same card hierarchy, typography, accent and focus on every engine/tool.
 */
public final class ArcadeHubActivity extends Activity {
    private static final int WHITE=0xfff4f9ff, MUTED=0xffb3c9de, CYAN=0xff55d5f2;
    private int u(float n){return MoaiArcadeUi.u(this,n);}
    private GradientDrawable panel(boolean selected){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            selected?new int[]{0xff124a6d,0xff092039}:new int[]{0xff102a43,0xff071a2d});
        d.setCornerRadius(u(15));d.setStroke(u(selected?3:1),selected?0xff6ae5fb:0xff2a4e6a);
        return d;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);Appearance.theme(this);ScreenCalibration.fullscreen(this);
        LinearLayout root=MoaiArcadeUi.screen(this);
        root.setPadding(u(31),u(12),u(31),u(12));
        root.addView(MoaiArcadeUi.brand(this,"ARCADE",null),new LinearLayout.LayoutParams(-1,u(51)));
        View divider=new View(this);divider.setBackgroundColor(0xff199ac0);
        LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(-1,u(1));dl.topMargin=u(2);root.addView(divider,dl);
        TextView title=MoaiArcadeUi.text(this,"Elegí cómo jugar",36,WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        LinearLayout.LayoutParams th=new LinearLayout.LayoutParams(-1,-2);th.topMargin=u(12);root.addView(title,th);
        TextView subtitle=MoaiArcadeUi.text(this,"Juegos clásicos y herramientas de Arcade",17,MUTED);
        root.addView(subtitle);

        LinearLayout cards=new LinearLayout(this);cards.setClipChildren(false);cards.setClipToPadding(false);
        LinearLayout.LayoutParams cr=new LinearLayout.LayoutParams(-1,0,1);
        cr.topMargin=u(14);cr.bottomMargin=u(13);root.addView(cards,cr);

        View fb=engineCard("FinalBurn Neo","Arcade clásico · ROMs GitHub","Abrir biblioteca",4,
            ()->startActivity(new Intent(this,ArcadeActivity.class)));
        View fly=engineCard("Flycast","Dreamcast · NAOMI · Atomiswave","Abrir biblioteca",5,
            ()->startActivity(new Intent(this,MoaiFlycastNativeActivity.class)));
        View psp=engineCard("PPSSPP","Juegos de PSP","Abrir PPSSPP",-2,
            ()->startActivity(new Intent(this,MoaiPspActivity.class)));
        View pad=engineCard("Probar Gamepad","Botones · sticks · gatillos","Iniciar diagnóstico",-1,
            ()->startActivity(new Intent(this,GamepadTestActivity.class)));

        View[] choices={fb,fly,psp,pad};
        for(int i=0;i<choices.length;i++){
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-1,1);
            if(i+1<choices.length)params.setMarginEnd(u(12));
            cards.addView(choices[i],params);
        }

        LinearLayout footer=new LinearLayout(this);footer.setGravity(Gravity.CENTER_VERTICAL);
        Button back=MoaiArcadeUi.button(this,"‹  Volver a MOAI");
        back.setOnClickListener(v->finish());back.setTextSize(16);
        footer.addView(back,new LinearLayout.LayoutParams(u(187),u(38)));
        TextView help=MoaiArcadeUi.text(this,"← →  Elegir       OK  Abrir       Atrás  Volver",15,MUTED);
        help.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        footer.addView(help,new LinearLayout.LayoutParams(0,-1,1));
        root.addView(footer,new LinearLayout.LayoutParams(-1,u(40)));

        for(int i=0;i<choices.length;i++){
            if(i>0)choices[i].setNextFocusLeftId(choices[i-1].getId());
            if(i+1<choices.length)choices[i].setNextFocusRightId(choices[i+1].getId());
            choices[i].setNextFocusDownId(back.getId());
        }
        back.setNextFocusUpId(fb.getId());
        root.setClipChildren(false);setContentView(root);fb.requestFocus();
    }

    private View engineCard(String name,String desc,String action,int artwork,Runnable open){
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
        card.setId(View.generateViewId());card.setFocusable(true);card.setClickable(true);
        card.setClipToOutline(true);card.setClipChildren(true);
        card.setBackground(panel(false));
        card.setContentDescription(name+", "+desc+", "+action);
        card.setPadding(u(6),u(6),u(6),u(8));

        FrameLayout hero=new FrameLayout(this);
        hero.setBackground(MoaiArcadeUi.panel(this,0xff0b2840,0));
        hero.setClipToOutline(true);
        if(artwork==-1){
            hero.addView(new GamepadCardArt(this),new FrameLayout.LayoutParams(-1,-1));
        }else{
            ImageView image;
            if(artwork==-2){
                image=new ImageView(this);
                image.setImageResource(R.drawable.moai_psp_art);
            }else image=MoaiArcadeUi.cover(this,artwork);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            hero.addView(image,new FrameLayout.LayoutParams(-1,-1));
            View scrim=new View(this);
            scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00091827,0x80091827}));
            hero.addView(scrim,new FrameLayout.LayoutParams(-1,-1));
        }
        card.addView(hero,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout info=new LinearLayout(this);info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(u(14),u(10),u(12),u(5));
        TextView title=MoaiArcadeUi.text(this,name,27,WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        title.setSingleLine(false);title.setMaxLines(2);
        info.addView(title,new LinearLayout.LayoutParams(-1,u(62)));
        TextView details=MoaiArcadeUi.text(this,desc,15,MUTED);
        details.setMaxLines(2);details.setSingleLine(false);
        LinearLayout.LayoutParams dsp=new LinearLayout.LayoutParams(-1,u(36));dsp.topMargin=u(2);info.addView(details,dsp);
        TextView launch=MoaiArcadeUi.text(this,action+"   ›",17,CYAN);
        launch.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        launch.setSingleLine(true);
        launch.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams la=new LinearLayout.LayoutParams(-1,-2);la.topMargin=u(7);info.addView(launch,la);
        card.addView(info,new LinearLayout.LayoutParams(-1,-2));
        card.setOnClickListener(v->open.run());
        card.setOnFocusChangeListener((v,selected)->{
            card.setBackground(panel(selected));
            launch.setTextColor(selected?0xffe0fcff:CYAN);
            v.animate().scaleX(selected?1.017f:1f).scaleY(selected?1.017f:1f).setDuration(130).start();
        });
        return card;
    }

    /** High-detail premium controller artwork, matching the reference: deep-blue
     *  textured shell, glossy analog controls, cyan edge lighting and halo.
     *  Drawn natively, so it scales on Android TV without loading network assets.
     */
    private final class GamepadCardArt extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        GamepadCardArt(android.content.Context context){
            super(context);setLayerType(View.LAYER_TYPE_SOFTWARE,null);
        }
        void solid(int color){p.reset();p.setAntiAlias(true);p.setFilterBitmap(true);
            p.setStyle(Paint.Style.FILL);p.setColor(color);}
        void ring(Canvas c,float x,float y,float radius,int color,float width){
            solid(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);
            c.drawCircle(x,y,radius,p);p.setStyle(Paint.Style.FILL);
        }
        void orb(Canvas c,float x,float y,float radius,int hi,int lo){
            solid(hi);p.setShader(new RadialGradient(x-radius*.28f,y-radius*.37f,radius*1.65f,
                new int[]{hi,lo,0xff071222},new float[]{0,.68f,1},Shader.TileMode.CLAMP));
            c.drawCircle(x,y,radius,p);p.setShader(null);
        }
        void path(Canvas c,Path shape,int first,int second,float x1,float y1,float x2,float y2){
            solid(first);p.setShader(new LinearGradient(x1,y1,x2,y2,first,second,Shader.TileMode.CLAMP));
            c.drawPath(shape,p);p.setShader(null);
        }
        @Override protected void onDraw(Canvas raw){
            super.onDraw(raw);
            int save=raw.save();
            float scale=Math.min(getWidth()/390f,getHeight()/272f);
            raw.translate((getWidth()-390*scale)/2,(getHeight()-272*scale)/2);
            raw.scale(scale,scale);
            Canvas c=raw;

            // Concentric atmospheric backlight, consistent with the other image cards.
            solid(0xff0a2238);
            p.setShader(new RadialGradient(195,134,225,new int[]{
                0xff146a89,0xff0b3d59,0xff071b30,0xff06162a
            },new float[]{0f,.37f,.77f,1f},Shader.TileMode.CLAMP));
            c.drawRect(0,0,390,272,p);p.setShader(null);
            solid(0xff10cffa);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);
            p.setAlpha(135);c.drawArc(40,13,348,252,197,145,false,p);
            p.setAlpha(64);c.drawArc(9,-5,380,270,194,149,false,p);
            p.setStyle(Paint.Style.FILL);
            solid(0xff10d7fa);p.setShader(new RadialGradient(195,254,180,
                new int[]{0x9b1ee9ff,0x273acfff,0x00101e37},null,Shader.TileMode.CLAMP));
            c.drawOval(54,226,342,272,p);p.setShader(null);
            solid(0x9900040c);p.setShadowLayer(20,0,12,0xaa000000);
            c.drawOval(57,215,347,250,p);p.clearShadowLayer();

            // Shoulder housings behind upper controller body.
            solid(0xff03101d);c.drawRoundRect(102,64,175,105,17,17,p);
            c.drawRoundRect(233,64,307,105,17,17,p);
            solid(0xff6388a8);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.2f);
            c.drawRoundRect(105,68,173,104,14,14,p);
            c.drawRoundRect(235,68,305,104,14,14,p);p.setStyle(Paint.Style.FILL);

            // Ergonomic controller body with faceplate and separate textured grips.
            Path shell=new Path();
            shell.moveTo(106,85);
            shell.cubicTo(71,84,48,96,36,128);
            shell.cubicTo(23,162,16,195,19,221);
            shell.cubicTo(23,248,50,255,70,229);
            shell.lineTo(103,194);
            shell.cubicTo(145,222,246,221,290,194);
            shell.lineTo(321,228);
            shell.cubicTo(346,255,370,238,370,216);
            shell.cubicTo(367,168,359,130,342,110);
            shell.cubicTo(324,87,293,80,275,87);
            shell.cubicTo(228,71,152,71,106,85);
            shell.close();
            solid(0xff04101d);p.setShadowLayer(14,0,9,0xff000000);
            c.drawPath(shell,p);p.clearShadowLayer();
            path(c,shell,0xff4c6a83,0xff061322,92,79,308,250);
            solid(0xffa5d7e9);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.1f);
            c.drawPath(shell,p);p.setStyle(Paint.Style.FILL);

            Path leftGrip=new Path();leftGrip.moveTo(73,133);
            leftGrip.cubicTo(55,147,44,175,37,211);
            leftGrip.cubicTo(29,236,54,247,70,224);
            leftGrip.lineTo(104,188);leftGrip.close();
            path(c,leftGrip,0xff253a4e,0xff050d1a,49,144,89,236);
            Path rightGrip=new Path();rightGrip.moveTo(312,136);
            rightGrip.cubicTo(333,145,348,180,352,215);
            rightGrip.cubicTo(352,240,333,239,321,226);
            rightGrip.lineTo(291,187);rightGrip.close();
            path(c,rightGrip,0xff2b4558,0xff030c19,314,136,353,236);
            solid(0xff17cafa);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3.2f);
            p.setShadowLayer(8,0,0,0xff11ccff);
            c.drawArc(26,146,106,245,90,91,false,p);
            c.drawArc(288,146,366,245,-3,91,false,p);
            p.clearShadowLayer();p.setStyle(Paint.Style.FILL);

            // Front fascia, subtle metallic reflection and MOAI emblem.
            Path face=new Path();face.moveTo(117,92);
            face.cubicTo(165,78,236,79,277,92);
            face.cubicTo(292,113,297,163,278,193);
            face.cubicTo(230,218,155,216,105,191);
            face.cubicTo(89,161,96,110,117,92);face.close();
            path(c,face,0xff28475e,0xff09182a,111,86,272,211);
            solid(0xff355874);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);
            c.drawPath(face,p);p.setStyle(Paint.Style.FILL);
            solid(0xff0c2335);c.drawRoundRect(165,92,229,115,9,9,p);
            orb(c,197,105,11,0xff35dded,0xff09556f);
            ring(c,197,105,6,0xffa9fbff,1.4f);
            solid(0xff101e2d);c.drawRoundRect(181,130,191,135,3,3,p);
            c.drawRoundRect(210,130,220,135,3,3,p);

            // Left D-pad: inset, bevelled, non-cartoon appearance.
            orb(c,103,150,35,0xff375169,0xff061120);
            solid(0xff020b16);c.drawRoundRect(92,124,114,176,5,5,p);
            c.drawRoundRect(77,140,129,161,5,5,p);
            solid(0xff465e71);c.drawRoundRect(94,127,112,174,3,3,p);
            c.drawRoundRect(79,143,127,159,3,3,p);
            solid(0xff071221);c.drawRoundRect(97,147,109,155,3,3,p);

            // Twin analog sticks with cyan-lit knurled concentric rings.
            for(int x:new int[]{147,240}){
                orb(c,x,191,35,0xff1a6e88,0xff071426);
                ring(c,x,191,30,0xff18d5fa,4.5f);
                ring(c,x,191,26,0xffa7effd,1.8f);
                orb(c,x,188,23,0xff577f96,0xff101d30);
                ring(c,x,188,19,0xff284d65,2);
            }

            // Small glossy color-coded face buttons.
            int[] xs={315,336,294,315};
            int[] ys={154,133,133,111};
            int[] light={0xff3fe796,0xffff4c67,0xff25bdff,0xffffd648};
            int[] dark={0xff076b4c,0xff9b2138,0xff075a9c,0xffad7713};
            for(int i=0;i<4;i++){
                orb(c,xs[i],ys[i],14,light[i],dark[i]);
                ring(c,xs[i],ys[i],14,0xff111c2d,2.2f);
                solid(0x99ffffff);c.drawOval(xs[i]-6,ys[i]-8,xs[i]+2,ys[i]-4,p);
            }
            raw.restoreToCount(save);
        }
    }
}
