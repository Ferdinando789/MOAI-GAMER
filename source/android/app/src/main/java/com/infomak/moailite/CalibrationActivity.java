package com.infomak.moailite;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Lightweight native calibration with live corner markers, D-pad and touch. */
public class CalibrationActivity extends Activity {
    private int x, y;
    private FrameView frame;
    private TextView horizontalValue, verticalValue;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScreenCalibration.fullscreen(this);
        x=state==null?ScreenCalibration.horizontal(this):state.getInt("x",20);
        y=state==null?ScreenCalibration.vertical(this):state.getInt("y",20);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(Appearance.background(this));
        frame=new FrameView();
        root.addView(frame,new FrameLayout.LayoutParams(-1,-1));

        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        int width=Math.min(dp(520),getResources().getDisplayMetrics().widthPixels-dp(48));
        FrameLayout.LayoutParams panelParams=new FrameLayout.LayoutParams(width,-2,Gravity.CENTER);
        panelParams.topMargin=dp(24); panelParams.bottomMargin=dp(24);
        root.addView(scroll,panelParams);
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20),dp(16),dp(20),dp(16));
        panel.setBackground(shape(Appearance.surface(this),Appearance.accent(this)));
        scroll.addView(panel);
        panel.addView(label("Calibración de pantalla",23,Color.WHITE));
        TextView hint=label("Ajustá los márgenes hasta ver las cuatro esquinas. Usá ← → para cambiar y ↑ ↓ para moverte.",14,0xffbccfe9);
        hint.setPadding(0,dp(6),0,dp(12)); panel.addView(hint);

        LinearLayout horizontal=adjuster(true);
        LinearLayout vertical=adjuster(false);
        panel.addView(horizontal); panel.addView(vertical);
        Button save=new Button(this);
        save.setId(View.generateViewId());
        save.setText("✓  Guardar y continuar"); save.setAllCaps(false);
        save.setTextColor(Color.WHITE); save.setTextSize(16);
        save.setBackgroundResource(R.drawable.control_selector);
        LinearLayout.LayoutParams saveParams=new LinearLayout.LayoutParams(-1,dp(48));
        saveParams.topMargin=dp(12); panel.addView(save,saveParams);
        save.setOnClickListener(v -> {
            ScreenCalibration.save(this,x,y);
            setResult(RESULT_OK); finish();
        });
        horizontal.setNextFocusUpId(horizontal.getId());
        horizontal.setNextFocusDownId(vertical.getId());
        vertical.setNextFocusUpId(horizontal.getId());
        vertical.setNextFocusDownId(save.getId());
        save.setNextFocusUpId(vertical.getId());
        save.setNextFocusDownId(save.getId());
        Appearance.texts(panel,Appearance.text(this));
        horizontal.setBackground(Appearance.selector(this));vertical.setBackground(Appearance.selector(this));
        for(LinearLayout row:new LinearLayout[]{horizontal,vertical})row.setOnFocusChangeListener((v,has)->Appearance.texts(v,has?Appearance.onAccent(this):Appearance.text(this)));
        Appearance.control(save);
        setContentView(root); horizontal.requestFocus();
    }
    private LinearLayout adjuster(boolean isHorizontal) {
        LinearLayout row=new LinearLayout(this);
        row.setId(View.generateViewId());
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        row.setPadding(dp(12),dp(6),dp(8),dp(6));
        row.setBackgroundResource(R.drawable.control_selector);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(66));
        params.topMargin=dp(8); row.setLayoutParams(params);
        LinearLayout text=new LinearLayout(this); text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(isHorizontal?"Margen horizontal":"Margen vertical",13,0xffccdfff));
        TextView value=label("",19,Color.WHITE); text.addView(value);
        if(isHorizontal)horizontalValue=value;else verticalValue=value;
        value.setText((isHorizontal?x:y)+" px");
        row.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        for(int delta:new int[]{-2,2}) {
            Button button=new Button(this); button.setText(delta<0?"−":"+");
            button.setTextColor(Color.WHITE); button.setTextSize(22);
            button.setBackgroundColor(Color.TRANSPARENT);
            button.setFocusable(false); button.setContentDescription((delta<0?"Reducir ":"Aumentar ")+(isHorizontal?"margen horizontal":"margen vertical"));
            row.addView(button,new LinearLayout.LayoutParams(dp(48),dp(48)));
            button.setOnClickListener(v -> change(isHorizontal,delta));
        }
        row.setOnKeyListener((v,key,event) -> {
            if(key!=KeyEvent.KEYCODE_DPAD_LEFT&&key!=KeyEvent.KEYCODE_DPAD_RIGHT)return false;
            if(event.getAction()==KeyEvent.ACTION_DOWN)change(isHorizontal,key==KeyEvent.KEYCODE_DPAD_LEFT?-2:2);
            return true;
        });
        return row;
    }
    private void change(boolean horizontal,int delta) {
        if(horizontal){x=ScreenCalibration.clamp(x+delta);horizontalValue.setText(x+" px");}
        else{y=ScreenCalibration.clamp(y+delta);verticalValue.setText(y+" px");}
        frame.invalidate();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("x",x);state.putInt("y",y);super.onSaveInstanceState(state);
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);if(focused)ScreenCalibration.fullscreen(this);
    }
    private TextView label(String title,int size,int color) {
        TextView text=new TextView(this);text.setText(title);text.setTextSize(size);text.setTextColor(color);return text;
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int fill,int border) {
        GradientDrawable shape=new GradientDrawable();shape.setColor(fill);shape.setCornerRadius(dp(18));shape.setStroke(dp(1),border);return shape;
    }
    private final class FrameView extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        FrameView(){super(CalibrationActivity.this);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float l=x+2,t=y+2,r=getWidth()-x-2,b=getHeight()-y-2;
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2);paint.setColor(0xff315581);
            canvas.drawRect(l,t,r,b,paint);
            paint.setStrokeWidth(dp(3));paint.setColor(Appearance.accent(CalibrationActivity.this));
            int length=dp(22);
            for(float cx:new float[]{l,r})for(float cy:new float[]{t,b}){
                canvas.drawLine(cx,cy,cx+(cx==l?length:-length),cy,paint);
                canvas.drawLine(cx,cy,cx,cy+(cy==t?length:-length),paint);
            }
        }
    }
}
