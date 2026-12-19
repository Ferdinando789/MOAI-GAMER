package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.*;
import android.widget.ScrollView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w960dp-h540dp-land-mdpi")
public class ReportScrollTest {
    private ScrollView find(View v) {
        if(v instanceof ScrollView && v.getVisibility()==View.VISIBLE && v.canScrollVertically(1))
            return (ScrollView)v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                ScrollView result=find(g.getChildAt(i));
                if(result!=null)return result;
            }
        }
        return null;
    }
    @Test public void readFromCloseButton(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        StringBuilder body=new StringBuilder();
        for(int i=0;i<150;i++)body.append("Canal ").append(i).append('\n');
        AlertDialog d=ReportScroll.attach(new MoaiPremiumDialog.Builder(a),body.toString())
            .setPositiveButton("Cerrar",null).setNeutralButton("Borrar",null).show();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(100,java.util.concurrent.TimeUnit.MILLISECONDS);
        View close=d.getButton(AlertDialog.BUTTON_POSITIVE);
        close.requestFocusFromTouch();
        ScrollView scroll=find(d.getWindow().getDecorView());
        assertNotNull(scroll);
        d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_DOWN));
        int y=scroll.getScrollY();
        assertTrue(y>0);
        d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_DOWN));
        assertEquals(y,scroll.getScrollY());
        for(int i=0;i<200;i++)d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_DOWN));
        assertFalse(scroll.canScrollVertically(1));
        assertTrue(close.hasFocus());
        d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_UP));
        assertTrue(scroll.canScrollVertically(1));
        assertTrue(d.isShowing());
        d.dismiss();
    }
}
