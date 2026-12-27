package com.infomak.moailite;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Native TV settings with original actions and a dedicated D-pad focus path. */
public final class MoaiSettingsDialog {
    public interface Actions { void open(String key); void adult(Switch control, boolean checked); }
    private final Activity activity;
    private final Dialog dialog;
    private final Actions actions;
    private final ArrayList<View> leftRows=new ArrayList<>(),rightRows=new ArrayList<>();
    private static final int WHITE=0xfff2f6ff,MUTED=0xff9aafcb,ACCENT=0xff58d8f1;
    private int u(float value){return MoaiArcadeUi.u(activity,value);}
    public static void show(Activity a,boolean adult,Actions actions,Runnable dismissed){new MoaiSettingsDialog(a,adult,actions,dismissed);}
    private MoaiSettingsDialog(Activity a,boolean adult,Actions callbacks,Runnable dismissed){
        activity=a;actions=callbacks;dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root=new LinearLayout(a);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(u(23),u(18),u(23),u(16));
        root.setBackground(shape(0xff091a30,0xff294462,20));
        LinearLayout heading=new LinearLayout(a);heading.setGravity(Gravity.CENTER_VERTICAL);
        ImageView gear=new ImageView(a);gear.setImageDrawable(new Symbol("settings",ACCENT));heading.addView(gear,new LinearLayout.LayoutParams(u(30),u(30)));
        LinearLayout words=new LinearLayout(a);words.setOrientation(LinearLayout.VERTICAL);words.setPadding(u(12),0,0,0);
        words.addView(text("Configuración",26,WHITE));words.addView(text("Personalizá tu experiencia en MOAI",12,MUTED));
        heading.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        TextView edition=text("MOAI  /  LITE DELUXE",10,MUTED);heading.addView(edition);
        root.addView(heading,new LinearLayout.LayoutParams(-1,u(49)));
        View rule=new View(a);rule.setBackgroundColor(0xff233b57);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,u(1));rp.topMargin=u(10);rp.bottomMargin=u(12);root.addView(rule,rp);
        LinearLayout columns=new LinearLayout(a);columns.setClipChildren(false);
        LinearLayout left=column(columns,"IMAGEN Y PREFERENCIAS",true),right=column(columns,"BIBLIOTECA Y SISTEMA",false);
        row(left,leftRows,"appearance","Pantalla y apariencia","Colores, diseño y ajuste de pantalla",0xff71d1ff);
        row(left,leftRows,"weather","Hora y clima","Reloj y pronóstico en la pantalla principal",0xffffcc75);
        row(left,leftRows,"guide","Guía de programación","Consultá la programación de tus canales",0xffa395ff);
        row(left,leftRows,"keyboard","Teclado","Automático, MOAI Gamer o Android",0xff52f6da);
        View adultRow=row(left,leftRows,"adult","Canales para adultos","Elegí qué contenido se muestra",0xff72dcbd);
        LinearLayout adultContent=(LinearLayout)adultRow;
        adultContent.removeViewAt(adultContent.getChildCount()-1);
        Switch toggle=new Switch(a);toggle.setChecked(adult);toggle.setFocusable(false);toggle.setClickable(false);toggle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        toggle.setThumbTintList(android.content.res.ColorStateList.valueOf(0xffeffaff));
        toggle.setTrackTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{0xff28adbd,0xff41536a}));
        adultContent.addView(toggle,new LinearLayout.LayoutParams(u(56),u(30)));
        toggle.setOnCheckedChangeListener((button,checked)->{actions.adult(toggle,checked);adultRow.setContentDescription("Canales para adultos · "+(toggle.isChecked()?"Activado":"Desactivado"));});
        adultRow.setContentDescription("Canales para adultos · "+(adult?"Activado":"Desactivado"));adultRow.setOnClickListener(v->toggle.setChecked(!toggle.isChecked()));
        row(right,rightRows,"favorites","Favoritos","Volvé a los canales que guardaste",0xffff7f9b);
        row(right,rightRows,"recent","Últimos vistos","Continuá desde tus canales recientes",0xff70c8ff);
        row(right,rightRows,"tools","Canales, extensiones y copias","Administrá las fuentes y tus respaldos",0xff8cbaff);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            row(right,rightRows,"opentiktok","OpenTikTok","Ver videos de TikTok con el control",0xff71d1ff);
        }
        row(right,rightRows,"updates","Actualizaciones de MOAI","Buscá e instalá una nueva versión",0xff79dfb2);
        row(right,rightRows,"report","Informe del último cierre","Consultá el diagnóstico de la aplicación",0xffb7a2ff);
        root.addView(columns,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=new LinearLayout(a);footer.setGravity(Gravity.CENTER_VERTICAL);footer.setPadding(0,u(10),0,0);
        footer.addView(text("↑ ↓  Navegar     OK  Elegir     Atrás  Cerrar",11,MUTED),new LinearLayout.LayoutParams(0,-2,1));
        Button close=new Button(a);close.setText("Cerrar");close.setAllCaps(false);close.setBackgroundTintList(null);close.setTextColor(WHITE);close.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u(14));close.setMinHeight(0);close.setMinimumHeight(0);close.setPadding(u(14),0,u(14),0);style(close);close.setContentDescription("Cerrar configuración");close.setOnClickListener(v->dialog.dismiss());
        footer.addView(close,new LinearLayout.LayoutParams(u(100),u(34)));root.addView(footer,new LinearLayout.LayoutParams(-1,u(46)));
        for(int i=0;i<leftRows.size();i++){View v=leftRows.get(i);v.setNextFocusRightId(rightRows.get(Math.min(i,rightRows.size()-1)).getId());v.setNextFocusDownId(i+1<leftRows.size()?leftRows.get(i+1).getId():close.getId());v.setNextFocusUpId(i>0?leftRows.get(i-1).getId():v.getId());}
        for(int i=0;i<rightRows.size();i++){View v=rightRows.get(i);v.setNextFocusLeftId(leftRows.get(Math.min(i,leftRows.size()-1)).getId());v.setNextFocusDownId(i+1<rightRows.size()?rightRows.get(i+1).getId():close.getId());v.setNextFocusUpId(i>0?rightRows.get(i-1).getId():v.getId());}
        close.setNextFocusUpId(rightRows.get(rightRows.size()-1).getId());close.setNextFocusLeftId(leftRows.get(leftRows.size()-1).getId());
        dialog.setContentView(root);dialog.setOnDismissListener(d->a.getWindow().getDecorView().postDelayed(dismissed,150));dialog.show();
        Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams lp=window.getAttributes();lp.dimAmount=.66f;lp.width=Math.min(u(880),a.getResources().getDisplayMetrics().widthPixels-u(40));lp.height=Math.min(u(488),a.getResources().getDisplayMetrics().heightPixels-u(30));lp.gravity=Gravity.CENTER;window.setAttributes(lp);window.getDecorView().setSystemUiVisibility(a.getWindow().getDecorView().getSystemUiVisibility());}
        leftRows.get(0).requestFocus();
    }
    private LinearLayout column(LinearLayout parent,String title,boolean left){
        ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(false);scroll.setPadding(u(3),u(2),u(3),u(2));
        LinearLayout content=new LinearLayout(activity);content.setOrientation(LinearLayout.VERTICAL);content.setClipChildren(false);
        TextView label=text(title,10,MUTED);label.setPadding(u(4),0,0,u(8));content.addView(label);scroll.addView(content,new ScrollView.LayoutParams(-1,-2));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);if(left)p.rightMargin=u(12);parent.addView(scroll,p);return content;
    }
    private View row(LinearLayout column,ArrayList<View> rows,String key,String title,String description,int color){
        LinearLayout row=new LinearLayout(activity);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(u(11),u(7),u(11),u(7));style(row);row.setContentDescription(title+" · "+description);
        ImageView icon=new ImageView(activity);icon.setImageDrawable(new Symbol(key,color));icon.setPadding(u(7),u(7),u(7),u(7));icon.setBackground(shape(0xff1b3048,0,10));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(icon,new LinearLayout.LayoutParams(u(34),u(34)));
        LinearLayout labels=new LinearLayout(activity);labels.setOrientation(LinearLayout.VERTICAL);labels.setPadding(u(11),0,u(6),0);
        TextView name=text(title,14,WHITE);name.setMaxLines(1);name.setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(name);
        TextView hint=text(description,10,MUTED);hint.setMaxLines(1);hint.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.topMargin=u(4);labels.addView(hint,hp);
        row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=text("›",23,MUTED);arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(arrow);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,u(53));p.bottomMargin=u(7);column.addView(row,p);rows.add(row);
        row.setOnClickListener(v->{dialog.dismiss();actions.open(key);});return row;
    }
    private TextView text(String value,int size,int color){TextView t=new TextView(activity);t.setText(value);t.setTextColor(color);t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u(size));t.setIncludeFontPadding(false);t.setTypeface(Typography.face(activity,size>=20,size>=14));return t;}
    private GradientDrawable shape(int fill,int border,int radius){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(u(radius));if(border!=0)d.setStroke(Math.max(1,u(1)),border);return d;}
    private void style(View v){v.setId(View.generateViewId());v.setFocusable(true);v.setClickable(true);v.setBackground(shape(0xff10263e,0xff243d58,12));v.setOnFocusChangeListener((view,focused)->view.setBackground(shape(focused?0xff17445b:0xff10263e,focused?ACCENT:0xff243d58,12)));}
    /** Small code-native vector symbols remain sharp at every TV resolution. */
    static final class Symbol extends Drawable {
        private final String kind;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final int color;
        Symbol(String name,int tint){kind=name;color=tint;}
        @Override public void draw(Canvas c){int save=c.save();android.graphics.Rect b=getBounds();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            if(kind.equals("appearance")){c.drawRoundRect(2,3,22,17,2,2,p);c.drawLine(12,17,12,21,p);c.drawLine(7,21,17,21,p);}
            else if(kind.equals("favorites")){Path path=new Path();path.moveTo(12,21);path.cubicTo(-5,10,5,-1,12,6);path.cubicTo(19,-1,29,10,12,21);c.drawPath(path,p);}
            else if(kind.equals("weather")||kind.equals("recent")){c.drawCircle(12,12,9,p);c.drawLine(12,6,12,12,p);c.drawLine(12,12,16,14,p);}
            else if(kind.equals("keyboard")){c.drawRoundRect(1,5,23,19,2,2,p);for(int y=9;y<=12;y+=3)for(int x=5;x<21;x+=4)c.drawPoint(x,y,p);c.drawLine(8,16,16,16,p);}
            else if(kind.equals("adult")){c.drawRoundRect(5,10,19,22,2,2,p);c.drawArc(8,2,16,15,180,180,false,p);c.drawCircle(12,15,1,p);c.drawLine(12,16,12,18,p);}
            else if(kind.equals("updates")){c.drawArc(3,3,21,21,40,285,false,p);c.drawLine(20,3,20,9,p);c.drawLine(20,9,14,9,p);c.drawLine(12,7,12,16,p);c.drawLine(9,13,12,16,p);c.drawLine(15,13,12,16,p);}
            else if(kind.equals("guide")||kind.equals("report")){c.drawRoundRect(4,2,20,22,2,2,p);for(int y=7;y<=17;y+=5)c.drawLine(8,y,16,y,p);}
            else if(kind.equals("tools")){c.drawRoundRect(2,7,22,21,2,2,p);c.drawRoundRect(8,2,16,7,1,1,p);c.drawLine(2,12,22,12,p);c.drawLine(12,10,12,15,p);}
            else {c.drawCircle(12,12,6,p);c.drawCircle(12,12,2,p);for(int i=0;i<8;i++){c.save();c.rotate(i*45,12,12);c.drawLine(12,2,12,5,p);c.restore();}}
            c.restoreToCount(save);
        }
        @Override public void setAlpha(int alpha){p.setAlpha(alpha);invalidateSelf();}@Override public void setColorFilter(ColorFilter filter){p.setColorFilter(filter);invalidateSelf();}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
