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
    private static final int SEARCH_HEIGHT = 333;
    private static final int BLUE=0xff0067b9, WHITE=0xffffffff, INK=0xff142a40;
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
    static Dialog searchBelow(Activity a, View toolbar, String title, String value, Consumer<String> submit) {
        int[] position = new int[2];
        toolbar.getLocationInWindow(position);
        int gap = Math.round(12 * a.getResources().getDisplayMetrics().density);
        int top = position[1] + toolbar.getHeight() + gap;
        int height = toolbar.getRootView().getHeight() - top - gap;
        MoaiKeyboard keyboard = new MoaiKeyboard(a, false, height);
        Window window = keyboard.dialog.getWindow();
        window.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        WindowManager.LayoutParams params = window.getAttributes();
        params.y = top;
        window.setAttributes(params);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        return keyboard.show(title, value, null, submit, true);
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
        this(a, secure, Integer.MAX_VALUE);
    }
    private MoaiKeyboard(Activity a, boolean secure, int availableHeight){
        host=a;
        pin=secure;
        DisplayMetrics m=a.getResources().getDisplayMetrics();
        // On 16:9 televisions the search panel occupies 59% of the width.
        // Keep a wider relative layout on narrow touch screens.
        float compactScale = Math.min(m.widthPixels / (pin ? 350f : 562f), m.heightPixels / 510f);
        // Reserve room for rounding the individual row heights to device pixels.
        scale = Math.min(compactScale, Math.max(1, availableHeight - 8) / (float) SEARCH_HEIGHT);
        dialog=new Dialog(a,android.R.style.Theme_Material_Dialog_NoActionBar);
        Window w=dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(.48f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        if(pin)w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        panel=new LinearLayout(a);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(u(14),u(13),u(14),u(13));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xfaf8fbff,0xf5e6edf7,0xf5ccedef});
        bg.setCornerRadius(u(24));
        bg.setStroke(1,0xdaffffff);
        panel.setBackground(bg);
    }
    private int u(int n){return Math.max(1,Math.round(n*scale));}
    private GradientDrawable tile(int color,int border){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);d.setStroke(1,border);d.setCornerRadius(u(13));
        return d;
    }
    private TextView label(String text,int size,int color){
        TextView t=new TextView(host);
        t.setSingleLine(true);t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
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
        boolean letter=weight==1&&name.length()<=1;
        TextView t=label(name,letter?16:13,INK);
        if(primary)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        int[] focus={android.R.attr.state_focused},press={android.R.attr.state_pressed},normal={};
        StateListDrawable states=new StateListDrawable();
        states.addState(press,tile(0xff004887,BLUE));
        states.addState(focus,tile(BLUE,0xff0056a8));
        states.addState(normal,tile(primary?0xd9ffffff:0x70ffffff,0xaaffffff));
        t.setBackground(states);
        t.setTextColor(new ColorStateList(new int[][]{press,focus,normal},new int[]{WHITE,WHITE,primary?0xff00509a:INK}));
        t.setFocusable(true);t.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,weight);
        int g=u(2);p.setMargins(g,g,g,g);r.addView(t,p);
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
        }else field.setText(buffer.length()==0?"":buffer.toString()+"│");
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
            LinearLayout r=row(42);
            for(char c:line.toCharArray()){
                String value=String.valueOf(c);
                TextView k=key(r,value,1,false,()->add(value));
                if(first==null)first=k;
            }
        }
        LinearLayout r=row(42);
        key(r,"Limpiar",1,false,()->{buffer.setLength(0);refresh();});
        key(r,"0",1,false,()->add("0"));
        key(r,"Borrar",1,false,this::erase);
    }
    private void alphabet(){
        for(int i=0;i<LETTERS.length;i++){
            LinearLayout r=row(38);
            if(i==3)shift=key(r,"",1.5f,false,()->{caps=!caps;labels();});
            for(int n=0;n<LETTERS[i].length();n++){
                int index=chars.size();
                chars.add(key(r,"",1,false,()->add(chars.get(index).getText().toString())));
            }
            if(i==3)key(r,"Borrar",1.5f,false,this::erase);
        }
        first=chars.get(10);
        LinearLayout r=row(38);
        layer=key(r,"",2,false,()->{symbols=!symbols;labels();});
        key(r,"Espacio",5,false,()->add(" "));
        key(r,"Borrar todo",3,false,()->{buffer.setLength(0);refresh();});
        labels();
    }
    private Dialog show(String title,String value,Runnable voice,Consumer<String> submit){
        return show(title, value, voice, submit, false);
    }
    private Dialog show(String title, String value, Runnable voice, Consumer<String> submit, boolean searchBelow){
        panel.addView(label(title,13,0xff41556c),-1,u(22));
        field=label("",19,INK);
        field.setBackground(tile(0x66ffffff,0x99ffffff));
        field.setHint(pin?"4 a 8 dígitos":searchBelow?"Nombre, tema o cuenta":voice==null?"Escribí acá":
                title.contains("YouTube")?"Video o canal":"Nombre del canal");
        field.setHintTextColor(0xff374e65);
        field.setPadding(u(14),0,u(14),0);
        if(!pin){
            field.setGravity(Gravity.CENTER);
            field.setEllipsize(android.text.TextUtils.TruncateAt.START);
            buffer.append(value);
        }
        panel.addView(field,-1,u(39));
        refresh();
        row(8);
        if(pin)digits();else alphabet();
        row(6);
        LinearLayout actions=row(42);
        key(actions,"Cancelar",2,false,dialog::cancel);
        if(voice!=null)key(actions,"Buscar por voz",3,false,()->{dialog.dismiss();voice.run();});
        key(actions,voice==null && !searchBelow?"Aceptar":"Buscar",3,true,()->{
            String result=buffer.toString();
            if (searchBelow && result.trim().isEmpty()) {
                buffer.setLength(0);
                field.setHint("Escribí algo para buscar");
                refresh();
                return;
            }
            dialog.dismiss();submit.accept(result);
        });
        dialog.setContentView(panel);
        dialog.setOnKeyListener((d,code,event)->handle(code,event));
        dialog.show();
        Window w=dialog.getWindow();
        w.setLayout(u(pin?310:532),WindowManager.LayoutParams.WRAP_CONTENT);
        w.getDecorView().setSystemUiVisibility(host.getWindow().getDecorView().getSystemUiVisibility());
        first.requestFocusFromTouch();
        first.post(()->{if(dialog.isShowing())first.requestFocusFromTouch();});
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
