package com.infomak.moailite;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.util.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;

/** In-app TV keyboard. Only the input mode is persisted. */
final class MoaiKeyboard {
    private static final int CYAN=0xff52f6da, WHITE=0xfff3f8ff, INK=0xff081529;
    private static final String[] LETTERS={"1234567890","qwertyuiop","asdfghjklñ","zxcvbnm"};
    private static final String[] SYMBOLS={"áéíóúü¿?¡!",".,:;/@#%&+","()-_=*'$<>","[]{}|~\""};
    private static SharedPreferences prefs(Activity a){
        return a.getSharedPreferences("keyboard",Context.MODE_PRIVATE);
    }
    static boolean enabled(Activity a){
        int mode=prefs(a).getInt("mode",0);
        if(mode!=0)return mode==1;
        PackageManager pm=a.getPackageManager();
        return (a.getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION
            ||pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)||!pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN);
    }
    static void settings(Activity a){
        new AlertDialog.Builder(a).setTitle("Teclado")
            .setSingleChoiceItems(new String[]{"Automático · MOAI en TV","MOAI Gamer","Android"},prefs(a).getInt("mode",0),
                (d,i)->{prefs(a).edit().putInt("mode",i).apply();d.dismiss();})
            .setNegativeButton("Cancelar",null).show();
    }
    static Dialog search(Activity a,String title,String value,Runnable voice,Consumer<String> submit){
        return new MoaiKeyboard(a,false).show(title,value,voice,submit);
    }
    static void bind(Activity a,EditText field,String title){
        if(!enabled(a))return;
        field.setShowSoftInputOnFocus(false);
        field.setOnClickListener(v->new MoaiKeyboard(a,false).show(title,field.getText().toString(),null,value->{
            field.setText(value);
            field.setSelection(field.length());
        }));
    }
    static Dialog pin(Activity a,String title,Consumer<String> submit){
        return new MoaiKeyboard(a,true).show(title,"",null,submit);
    }

    private final Activity host;
    private final boolean pin;
    private final Dialog dialog;
    private final LinearLayout panel;
    private final float scale;
    private final StringBuilder buffer=new StringBuilder();
    private final ArrayList<TextView> chars=new ArrayList<>();
    private TextView field,shift,layer,first;
    private boolean caps,symbols;
    private int held=-1;

    private MoaiKeyboard(Activity a,boolean secure){
        host=a;
        pin=secure;
        DisplayMetrics m=a.getResources().getDisplayMetrics();
        scale=Math.min(m.widthPixels/(pin?420f:860f),m.heightPixels/480f);
        dialog=new Dialog(a,android.R.style.Theme_Material_Dialog_NoActionBar);
        Window w=dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(.78f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        if(pin)w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        panel=new LinearLayout(a);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(u(18),u(14),u(18),u(14));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff142b46,INK,0xff1e183b});
        bg.setCornerRadius(u(20));
        bg.setStroke(u(1),0xff41647e);
        panel.setBackground(bg);
    }
    private int u(int n){return Math.max(1,Math.round(n*scale));}
    private GradientDrawable tile(int color,int border){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);d.setStroke(u(1),border);d.setCornerRadius(u(9));
        return d;
    }
    private TextView label(String text,int size,int color){
        TextView t=new TextView(host);
        t.setSingleLine(true);t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,u(size));t.setTextColor(color);
        t.setText(text);t.setGravity(Gravity.CENTER);
        return t;
    }
    private LinearLayout row(int height){
        LinearLayout r=new LinearLayout(host);
        r.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(r,-1,u(height));
        return r;
    }
    private TextView key(LinearLayout r,String name,float weight,boolean primary,Runnable action){
        TextView t=label(name,weight==1?21:16,WHITE);
        int[] focus={android.R.attr.state_focused},press={android.R.attr.state_pressed},normal={};
        StateListDrawable states=new StateListDrawable();
        states.addState(press,tile(WHITE,CYAN));
        states.addState(focus,tile(CYAN,WHITE));
        states.addState(normal,tile(primary?0xff6542cd:weight==1?0xff20344e:0xff30365a,primary?0xffad97ff:0xff425876));
        t.setBackground(states);
        t.setTextColor(new ColorStateList(new int[][]{press,focus,normal},new int[]{INK,INK,WHITE}));
        t.setFocusable(true);t.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,weight);
        int g=u(3);p.setMargins(g,g,g,g);r.addView(t,p);
        return t;
    }
    private void labels(){
        String all=android.text.TextUtils.join("",symbols?SYMBOLS:LETTERS);
        if(caps)all=all.toUpperCase(Locale.ROOT);
        for(int i=0;i<chars.size();i++)chars.get(i).setText(all.substring(i,i+1));
        shift.setText(caps?"↑ ABC":"↑ abc");
        layer.setText(symbols?"ABC":"á # ?");
    }
    private void refresh(){
        if(pin){
            field.setText("● ● ● ● ● ● ● ●".substring(0,Math.max(0,buffer.length()*2-1)));
        }else field.setText(buffer.toString()+"│");
    }
    private void add(String s){
        if(!pin||buffer.length()<8)buffer.append(s);
        refresh();
    }
    private void erase(){
        if(buffer.length()>0)buffer.setLength(buffer.offsetByCodePoints(buffer.length(),-1));
        refresh();
    }
    private void digits(){
        for(String line:new String[]{"123","456","789"}){
            LinearLayout r=row(54);
            for(char c:line.toCharArray()){
                String value=String.valueOf(c);
                TextView k=key(r,value,1,false,()->add(value));
                if(first==null)first=k;
            }
        }
        LinearLayout r=row(54);
        key(r,"Limpiar",1,false,()->{buffer.setLength(0);refresh();});
        key(r,"0",1,false,()->add("0"));
        key(r,"Borrar",1,false,this::erase);
    }
    private void alphabet(){
        for(int i=0;i<LETTERS.length;i++){
            LinearLayout r=row(49);
            if(i==3)shift=key(r,"",1.5f,false,()->{caps=!caps;labels();});
            for(int n=0;n<LETTERS[i].length();n++){
                int index=chars.size();
                chars.add(key(r,"",1,false,()->add(chars.get(index).getText().toString())));
            }
            if(i==3)key(r,"Borrar",1.5f,false,this::erase);
        }
        first=chars.get(10);
        LinearLayout r=row(49);
        layer=key(r,"",2,false,()->{symbols=!symbols;labels();});
        key(r,"Espacio",5,false,()->add(" "));
        key(r,"Borrar todo",3,false,()->{buffer.setLength(0);refresh();});
        labels();
    }
    private Dialog show(String title,String value,Runnable voice,Consumer<String> submit){
        LinearLayout header=row(37);
        TextView name=label(title,20,WHITE);
        name.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        header.addView(name,new LinearLayout.LayoutParams(0,-1,1));
        TextView brand=label(pin?"PIN":"MOAI  /  GAMER",13,CYAN);
        brand.setLetterSpacing(.12f);header.addView(brand);
        field=label("",23,WHITE);
        field.setBackground(tile(0xff061326,0xff387d95));
        field.setHint(pin?"4 a 8 dígitos":"");
        field.setHintTextColor(0xffa9bdd8);
        field.setPadding(u(14),0,u(14),0);
        if(!pin){
            field.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            field.setEllipsize(android.text.TextUtils.TruncateAt.START);
            buffer.append(value);
        }
        panel.addView(field,-1,u(48));
        refresh();
        row(8);
        if(pin)digits();else alphabet();
        LinearLayout actions=row(53);
        key(actions,"Cancelar",2,false,dialog::cancel);
        if(voice!=null)key(actions,"Buscar por voz",3,false,()->{dialog.dismiss();voice.run();});
        key(actions,voice==null?"Aceptar":"Buscar",3,true,()->{
            String result=buffer.toString();
            dialog.dismiss();submit.accept(result);
        });
        panel.addView(label("Flechas   Mover      OK   Elegir      Atrás   Salir",12,0xffacc3df),-1,u(25));
        dialog.setContentView(panel);
        dialog.setOnKeyListener((d,code,event)->handle(code,event));
        dialog.show();
        Window w=dialog.getWindow();
        w.setLayout(u(pin?378:802),WindowManager.LayoutParams.WRAP_CONTENT);
        w.getDecorView().setSystemUiVisibility(host.getWindow().getDecorView().getSystemUiVisibility());
        first.requestFocus();
        first.post(()->{if(dialog.isShowing()&&dialog.getCurrentFocus()==null)first.requestFocusFromTouch();});
        return dialog;
    }
    private boolean handle(int code,KeyEvent event){
        boolean cancel=code==KeyEvent.KEYCODE_BUTTON_B||code==KeyEvent.KEYCODE_ESCAPE;
        boolean ok=code==KeyEvent.KEYCODE_DPAD_CENTER||code==KeyEvent.KEYCODE_BUTTON_A
            ||code==KeyEvent.KEYCODE_ENTER||code==KeyEvent.KEYCODE_NUMPAD_ENTER;
        if(ok||cancel){
            View selected=dialog.getCurrentFocus();
            if(selected==null){first.requestFocusFromTouch();selected=first;}
            if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0){
                held=code;
                if(ok)selected.setPressed(true);
            }else if(event.getAction()==KeyEvent.ACTION_UP&&held==code){
                held=-1;selected.setPressed(false);
                if(!event.isCanceled()){
                    if(cancel)dialog.cancel();else selected.performClick();
                }
            }
            return true;
        }
        if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;
        if(code==KeyEvent.KEYCODE_DEL){erase();return true;}
        int c=event.getUnicodeChar();
        if((c>='0'&&c<='9')||(!pin&&c>=32&&Character.isValidCodePoint(c)&&!Character.isISOControl(c))){
            add(new String(Character.toChars(c)));return true;
        }
        return false;
    }
}
