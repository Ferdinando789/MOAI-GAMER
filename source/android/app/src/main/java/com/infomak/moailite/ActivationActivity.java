package com.infomak.moailite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

/** One-time password screen, usable with touch, a keyboard, or the TV remote. */
public final class ActivationActivity extends Activity {
    private EditText password;
    private TextView error;
    private Button enter;
    private boolean saving,entered;
    static void open(Activity from){
        from.startActivity(new Intent(from,ActivationActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
        from.finish();
    }
    @Override protected void onCreate(Bundle state){
        Appearance.theme(this);super.onCreate(state);ScreenCalibration.fullscreen(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        if(ActivationState.activated(this)){enterApp();return;}
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(Appearance.background(this));
        LinearLayout center=new LinearLayout(this);center.setOrientation(LinearLayout.VERTICAL);center.setGravity(Gravity.CENTER);center.setPadding(dp(24),dp(16),dp(24),dp(16));
        scroll.addView(center,new ScrollView.LayoutParams(-1,-1));
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(24),dp(18),dp(24),dp(18));
        GradientDrawable bg=new GradientDrawable();bg.setColor(Appearance.surface(this));bg.setCornerRadius(dp(20));bg.setStroke(dp(1),Appearance.dark(this)?0xff4677be:0xffd8e1ee);card.setBackground(bg);
        int width=Math.min(dp(460),getResources().getDisplayMetrics().widthPixels-dp(48));center.addView(card,new LinearLayout.LayoutParams(width,-2));
        TextView title=text("MOAI Lite Deluxe",24,Appearance.text(this));card.addView(title);
        TextView subtitle=text("Activación inicial",18,Appearance.dark(this)?0xff87e5ff:Appearance.accent(this));LinearLayout.LayoutParams sub=new LinearLayout.LayoutParams(-1,-2);sub.topMargin=dp(5);card.addView(subtitle,sub);
        TextView description=text("Ingresá la clave para empezar. Se solicita una sola vez en este dispositivo.",14,Appearance.text(this));LinearLayout.LayoutParams desc=new LinearLayout.LayoutParams(-1,-2);desc.topMargin=dp(12);card.addView(description,desc);
        password=new EditText(this);password.setId(R.id.activationPassword);password.setHint("Clave de activación");password.setHintTextColor(Appearance.dark(this)?0xffb7cae7:0xff65738a);password.setTextColor(Appearance.text(this));password.setTextSize(18);password.setSingleLine(true);
        password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        password.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);password.setSaveEnabled(false);password.setSelectAllOnFocus(true);password.setMinHeight(dp(48));
        password.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(64)});
        LinearLayout.LayoutParams input=new LinearLayout.LayoutParams(-1,-2);input.topMargin=dp(14);card.addView(password,input);
        error=text("",14,Appearance.dark(this)?0xffffc3b8:0xffb3261e);error.setId(R.id.activationError);error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);card.addView(error,new LinearLayout.LayoutParams(-1,-2));
        enter=new Button(this);enter.setId(R.id.activationEnter);enter.setText("Activar y entrar");enter.setAllCaps(false);enter.setTextSize(17);Appearance.card(enter);enter.setMinHeight(dp(48));card.addView(enter,new LinearLayout.LayoutParams(-1,-2));
        password.setNextFocusDownId(enter.getId());password.setNextFocusForwardId(enter.getId());enter.setNextFocusUpId(password.getId());
        enter.setOnClickListener(v->activate());
        password.setOnEditorActionListener((v,action,event)->{
            if(action==EditorInfo.IME_ACTION_DONE||(event!=null&&event.getAction()==KeyEvent.ACTION_UP&&(event.getKeyCode()==KeyEvent.KEYCODE_ENTER||event.getKeyCode()==KeyEvent.KEYCODE_NUMPAD_ENTER))){activate();return true;}return false;
        });
        setContentView(scroll);password.requestFocus();Typography.apply(scroll);
    }
    private void activate(){
        if(saving||entered)return;
        if(!ActivationState.accepts(password.getText().toString())){
            error.setText("Clave incorrecta. Volvé a intentarlo.");password.setText("");password.requestFocus();return;
        }
        saving=true;enter.setEnabled(false);error.setText("Activando…");
        new Thread(()->{
            boolean ok;
            try{ActivationState.save(getApplicationContext());ok=true;}catch(java.io.IOException e){ok=false;}
            final boolean saved=ok;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                saving=false;
                if(saved){password.setText("");InputMethodManager ime=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(password.getWindowToken(),0);enterApp();}
                else{enter.setEnabled(true);error.setText("No se pudo guardar la activación. Reintentá.");}
            });
        },"moai-activation").start();
    }
    private void enterApp(){
        if(entered)return;entered=true;
        startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));finish();
    }
    private TextView text(String value,int size,int color){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);return v;}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
}
