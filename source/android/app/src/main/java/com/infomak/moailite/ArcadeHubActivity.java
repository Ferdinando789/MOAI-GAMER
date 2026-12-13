package com.infomak.moailite;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

/** System selector. FBNeo remains untouched; Flycast has independent storage and catalogue. */
public final class ArcadeHubActivity extends Activity {
    @Override protected void onCreate(Bundle saved){
        Appearance.theme(this);super.onCreate(saved);ScreenCalibration.fullscreen(this);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(32),dp(24),dp(32),dp(24));root.setBackgroundColor(Appearance.background(this));setContentView(root);
        TextView title=new TextView(this);title.setText("ARCADE · Elegí un motor");title.setTextSize(30);title.setTextColor(Appearance.text(this));root.addView(title);
        TextView subtitle=new TextView(this);subtitle.setText("Dos emuladores internos y dos catálogos independientes");subtitle.setTextSize(16);subtitle.setTextColor(Appearance.text(this));root.addView(subtitle);
        Button fbneo=button(root,"FinalBurn Neo · Arcade clásico");
        Button flycast=button(root,"Flycast · Dreamcast, Naomi y Atomiswave");
        Button back=button(root,"‹ Volver a MOAI");
        fbneo.setOnClickListener(v->startActivityForResult(new Intent(this,ArcadeActivity.class),70));
        flycast.setOnClickListener(v->startActivity(new Intent(this,FlycastActivity.class)));
        back.setOnClickListener(v->finish());fbneo.requestFocus();
    }
    private Button button(LinearLayout root,String text){Button button=new Button(this);button.setText(text);button.setTextSize(21);button.setAllCaps(false);Appearance.arcadeControl(button);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(76));params.topMargin=dp(20);root.addView(button,params);return button;}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==70&&result==RESULT_OK){setResult(RESULT_OK,data);finish();}}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)ScreenCalibration.fullscreen(this);}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}
