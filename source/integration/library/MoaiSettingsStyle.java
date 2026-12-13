package com.infomak.moailite;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Shared native visual language for all MOAI settings and their dialogs. */
public final class MoaiSettingsStyle {
 public static final int WHITE=0xfff2f6ff,MUTED=0xff9aafcb,ACCENT=0xff58d8f1;
 static int u(Context c,float v){return MoaiArcadeUi.u(c,v);}
 static GradientDrawable shape(Context c,int fill,int border,int radius){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(u(c,radius));if(border!=0)d.setStroke(Math.max(1,u(c,1)),border);return d;}
 static StateListDrawable selector(Context c){StateListDrawable s=new StateListDrawable();s.addState(new int[]{-android.R.attr.state_enabled},shape(c,0xff101c2c,0xff223248,10));s.addState(new int[]{android.R.attr.state_focused},shape(c,0xff17445b,ACCENT,10));s.addState(new int[]{android.R.attr.state_pressed},shape(c,0xff17445b,ACCENT,10));s.addState(new int[]{},shape(c,0xff10263e,0xff294462,10));return s;}
 public static void control(View v){Context c=v.getContext();v.setBackgroundTintList(null);v.setBackground(selector(c));v.setPadding(u(c,16),u(c,8),u(c,16),u(c,8));v.setMinimumHeight(u(c,48));v.setFocusable(true);if(v instanceof TextView){TextView t=(TextView)v;t.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xff62748b,WHITE}));t.setTextSize(0,u(c,15));t.setTypeface(Typography.face(c,false,true));}if(v instanceof Button){Button b=(Button)v;b.setAllCaps(false);b.setMinHeight(0);}if(v instanceof Switch){Switch s=(Switch)v;s.setSwitchPadding(u(c,18));s.setThumbTintList(ColorStateList.valueOf(WHITE));s.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{0xff28adbd,0xff41536a}));}if(v instanceof EditText){((EditText)v).setHintTextColor(MUTED);}}
 static void tree(View v){if("moai-color-swatch".equals(v.getTag()))return;Context c=v.getContext();if(v instanceof TextView){TextView t=(TextView)v;t.setTextColor(WHITE);t.setTextSize(0,u(c,14));t.setTypeface(Typography.face(c,false,false));t.setLineSpacing(u(c,3),1);}
 if(v instanceof Button||v instanceof Switch||v instanceof EditText)control(v);
 if(v instanceof ScrollView){v.setBackgroundColor(Color.TRANSPARENT);((ScrollView)v).setFillViewport(false);}
 if(v instanceof LinearLayout && ((LinearLayout)v).getOrientation()==LinearLayout.VERTICAL){v.setPadding(u(c,4),u(c,4),u(c,4),u(c,4));}
 if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View child=g.getChildAt(i);tree(child);if(child instanceof Button||child instanceof Switch||child instanceof EditText){ViewGroup.LayoutParams raw=child.getLayoutParams();if(raw instanceof LinearLayout.LayoutParams){LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)raw;lp.height=-2;lp.topMargin=u(c,8);lp.bottomMargin=u(c,2);child.setLayoutParams(lp);}}}}
 }
 static TextView text(Context c,String value,int size,int color){TextView t=MoaiArcadeUi.text(c,value,size,color);t.setTypeface(Typography.face(c,size>=20,size>=14));return t;}
 public static View screen(Activity a,View body,String title,String subtitle){
  tree(body);if(body instanceof ScrollView){ScrollView scroll=(ScrollView)body;scroll.setPadding(u(a,5),u(a,2),u(a,5),u(a,2));if(scroll.getChildCount()>0&&scroll.getChildAt(0) instanceof LinearLayout){LinearLayout content=(LinearLayout)scroll.getChildAt(0);if(content.getChildCount()>0&&content.getChildAt(0) instanceof TextView&&!(content.getChildAt(0) instanceof Button)){TextView first=(TextView)content.getChildAt(0);if(first.getText().toString().equals(title))content.removeView(first);}}}
  LinearLayout outer=MoaiArcadeUi.screen(a);ScreenCalibration.apply(a,outer);LinearLayout card=new LinearLayout(a);card.setOrientation(1);card.setPadding(u(a,24),u(a,16),u(a,24),u(a,12));card.setBackground(shape(a,0xff091a30,0xff294462,20));outer.addView(card,new LinearLayout.LayoutParams(-1,-1));
  LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);ImageView icon=new ImageView(a);icon.setImageDrawable(new MoaiSettingsDialog.Symbol("settings",ACCENT));head.addView(icon,new LinearLayout.LayoutParams(u(a,30),u(a,30)));LinearLayout labels=new LinearLayout(a);labels.setOrientation(1);labels.setPadding(u(a,12),0,0,0);labels.addView(text(a,title,25,WHITE));labels.addView(text(a,subtitle,12,MUTED));head.addView(labels,new LinearLayout.LayoutParams(0,-2,1));head.addView(text(a,"MOAI / CONFIGURACIÓN",10,MUTED));card.addView(head,new LinearLayout.LayoutParams(-1,u(a,56)));
  View rule=new View(a);rule.setBackgroundColor(0xff294462);card.addView(rule,new LinearLayout.LayoutParams(-1,u(a,1)));LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,0,1);bp.topMargin=u(a,10);card.addView(body,bp);
  TextView footer=text(a,"↑ ↓  Navegar     OK  Elegir     Atrás  Volver",11,MUTED);footer.setPadding(0,u(a,10),0,0);card.addView(footer,new LinearLayout.LayoutParams(-1,u(a,28)));return outer;
 }
 public static void dialog(AlertDialog d){Window w=d.getWindow();if(w==null)return;Context c=d.getContext();w.getDecorView().setSystemUiVisibility(5894);w.setBackgroundDrawable(shape(c,0xff091a30,0xff294462,18));w.setLayout(Math.min(u(c,800),c.getResources().getDisplayMetrics().widthPixels-u(c,48)), -2);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams lp=w.getAttributes();lp.dimAmount=.66f;w.setAttributes(lp);tree(w.getDecorView());ListView list=d.getListView();if(list!=null){list.setSelector(selector(c));list.setDivider(new ColorDrawable(0xff294462));list.setDividerHeight(u(c,1));list.setPadding(u(c,8),0,u(c,8),0);list.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener(){public void onChildViewAdded(View p,View v){tree(v);if(v instanceof TextView){v.setMinimumHeight(u(c,46));v.setPadding(u(c,16),u(c,10),u(c,16),u(c,10));}}public void onChildViewRemoved(View p,View v){}});}}
 private MoaiSettingsStyle(){}
}
