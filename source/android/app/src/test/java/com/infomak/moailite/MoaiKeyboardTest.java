package com.infomak.moailite;

import android.app.*;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w960dp-h540dp-land-mdpi")
public class MoaiKeyboardTest {
    private final Activity host=Robolectric.buildActivity(Activity.class).setup().get();
    private String result;
    private View find(View v,String name){
        if(v instanceof TextView&&name.contentEquals(((TextView)v).getText()))return v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                View hit=find(g.getChildAt(i),name);
                if(hit!=null)return hit;
            }
        }
        return null;
    }
    private void tap(Dialog d,String... keys){
        for(String s:keys){
            View v=find(d.getWindow().getDecorView(),s);
            assertNotNull(s,v);assertTrue(v.performClick());
        }
    }
    private void press(Dialog d,int key){
        d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,key));
        d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,key));
    }
    private void idle(){
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(100,java.util.concurrent.TimeUnit.MILLISECONDS);
    }
    @Test public void spanish(){
        Dialog d=MoaiKeyboard.search(host,"Buscar canales","viejo",()->{},s->result=s);
        idle();
        assertEquals("q",((TextView)d.getCurrentFocus()).getText().toString());
        tap(d,"Borrar todo","↑ abc","Ñ","↑ ABC","a","Espacio","á # ?","é","?","Borrar","Buscar");
        assertEquals("Ña é",result);
    }
    @Test public void moaiTokKeyboardFitsBelowToolbarAndSubmitsWithOk() {
        FrameLayout root = new FrameLayout(host);
        View toolbar = new View(host);
        FrameLayout.LayoutParams placement = new FrameLayout.LayoutParams(600, 60);
        placement.topMargin = 30;
        root.addView(toolbar, placement);
        host.setContentView(root);
        View decor = host.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 960, 320);
        int[] location = new int[2];
        toolbar.getLocationInWindow(location);

        Dialog dialog = MoaiKeyboard.searchBelow(host, toolbar, "Buscar en MoaiTok", "", s -> result = s);
        idle();
        WindowManager.LayoutParams window = dialog.getWindow().getAttributes();
        View panel = (View) find(dialog.getWindow().getDecorView(), "Buscar en MoaiTok").getParent();
        panel.measure(View.MeasureSpec.makeMeasureSpec(window.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertEquals(Gravity.TOP, window.gravity & Gravity.VERTICAL_GRAVITY_MASK);
        assertTrue(window.y > location[1] + toolbar.getHeight());
        assertTrue(window.y + panel.getMeasuredHeight() < decor.getHeight());
        assertEquals("q", ((TextView) dialog.getCurrentFocus()).getText().toString());
        tap(dialog, "Buscar");
        assertTrue(dialog.isShowing());
        press(dialog, KeyEvent.KEYCODE_DPAD_CENTER);
        tap(dialog, "Buscar");
        assertEquals("q", result);
    }
    @Test public void pinEntry(){
        Dialog d=MoaiKeyboard.pin(host,"PIN de adultos",s->result=s);
        idle();
        assertTrue((d.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
        press(d,KeyEvent.KEYCODE_BUTTON_A);
        tap(d,"2","3","4","5","6","7","8","9");
        assertNotNull(find(d.getWindow().getDecorView(),"● ● ● ● ● ● ● ●"));
        assertNull(find(d.getWindow().getDecorView(),"12345678"));
        assertNull(find(d.getWindow().getDecorView(),"Buscar por voz"));
        tap(d,"Aceptar");assertEquals("12345678",result);
    }
    @Test public void cancelAndVoice(){
        Dialog d=MoaiKeyboard.search(host,"Buscar","",()->result="voz",s->result=s);
        idle();press(d,KeyEvent.KEYCODE_BUTTON_B);
        assertFalse(d.isShowing());assertNull(result);
        tap(MoaiKeyboard.search(host,"Buscar","",()->result="voz",s->result=s),"Buscar por voz");
        assertEquals("voz",result);
    }
    @Test public void mode(){
        Shadows.shadowOf(host.getPackageManager()).setSystemFeature("android.software.leanback",true);
        assertTrue(MoaiKeyboard.enabled(host));
        host.getSharedPreferences("keyboard",0).edit().putInt("mode",2).apply();
        assertFalse(MoaiKeyboard.enabled(host));
    }
}
