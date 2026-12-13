package com.infomak.moailite;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.input.InputManager;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Native diagnostics of the actual Android key, hat, trigger and stick events.
 * Does not alter mappings or settings of Flycast and FinalBurn Neo.
 */
public final class GamepadTestActivity extends Activity implements InputManager.InputDeviceListener {
    private static final int WHITE=0xfff1f7ff,MUTED=0xff9bb5d5,CYAN=0xff3de5f5,GREEN=0xff39f489,BASE=0xff0a1930;
    private final Set<Integer> pressed=new HashSet<>();
    private float lx,ly,rx,ry,lt,rt,hx,hy;
    private int currentDevice=-1;
    private LinearLayout root;
    private TextView connection,last,buttons,axesLeft,axesRight,triggers,dpad;
    private ProgressBar leftTriggerBar,rightTriggerBar;
    private ControllerView drawing;
    private InputManager input;
    private int u(float n){return MoaiArcadeUi.u(this,n);}
    private GradientDrawable shape(int color,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(u(radius));
        if(stroke!=0)d.setStroke(Math.max(1,u(1)),stroke);return d;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);Appearance.theme(this);ScreenCalibration.fullscreen(this);
        input=(InputManager)getSystemService(Context.INPUT_SERVICE);
        if(input!=null)input.registerInputDeviceListener(this,null);
        currentDevice=findController();
        build();
        display();
    }
    @Override protected void onDestroy(){if(input!=null)input.unregisterInputDeviceListener(this);super.onDestroy();}
    @Override public void onInputDeviceAdded(int id){if(currentDevice<0){currentDevice=findController();display();}}
    @Override public void onInputDeviceRemoved(int id){
        if(currentDevice==id){currentDevice=findController();clear();display();}
    }
    @Override public void onInputDeviceChanged(int id){if(id==currentDevice)display();}
    private static boolean isController(InputDevice device){
        if(device==null)return false;
        int s=device.getSources();
        return (s&InputDevice.SOURCE_GAMEPAD)==InputDevice.SOURCE_GAMEPAD ||
               (s&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK;
    }
    private int findController(){
        for(int id:InputDevice.getDeviceIds()){
            if(isController(InputDevice.getDevice(id)))return id;
        }
        return -1;
    }
    private void build(){
        root=MoaiArcadeUi.screen(this);
        root.setPadding(u(19),u(8),u(19),u(6));
        LinearLayout head=MoaiArcadeUi.brand(this,"🎮  ARCADE  /  PROBAR GAMEPAD",null);
        root.addView(head,new LinearLayout.LayoutParams(-1,u(42)));
        View line=new View(this);line.setBackgroundColor(CYAN);root.addView(line,new LinearLayout.LayoutParams(-1,Math.max(1,u(1))));
        LinearLayout body=new LinearLayout(this);
        body.setClipChildren(false);
        LinearLayout.LayoutParams main=new LinearLayout.LayoutParams(-1,0,1);main.topMargin=u(10);root.addView(body,main);

        LinearLayout sidebar=new LinearLayout(this);sidebar.setOrientation(LinearLayout.VERTICAL);
        sidebar.setPadding(u(7),u(12),u(7),u(12));
        sidebar.setBackground(gradient(0xff102841,0xff081b30,0xff294c6a,14));
        LinearLayout.LayoutParams side=new LinearLayout.LayoutParams(u(170),-1);
        side.rightMargin=u(13);body.addView(sidebar,side);
        TextView arcade=MoaiArcadeUi.text(this,"ARCADE",23,WHITE);
        arcade.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));arcade.setPadding(u(10),u(3),0,u(15));sidebar.addView(arcade);
        sideButton(sidebar,"🕹  FinalBurn Neo",()->startActivity(new Intent(this,ArcadeActivity.class)),false);
        sideButton(sidebar,"◉  Flycast",()->startActivity(new Intent(this,MoaiFlycastNativeActivity.class)),false);
        sideButton(sidebar,"🎮  Probar Gamepad",()->{},true);
        sideButton(sidebar,"‹  Volver a Arcade",()->finish(),false);

        LinearLayout workspace=new LinearLayout(this);workspace.setOrientation(LinearLayout.VERTICAL);
        body.addView(workspace,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout titleRow=new LinearLayout(this);titleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleBox=new LinearLayout(this);titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView heading=MoaiArcadeUi.text(this,"🎮  Test de Gamepad",27,WHITE);
        heading.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));titleBox.addView(heading);
        titleBox.addView(MoaiArcadeUi.text(this,"Comprobá botones, sticks y gatillos en tiempo real",15,MUTED));
        titleRow.addView(titleBox,new LinearLayout.LayoutParams(0,-2,1));
        connection=MoaiArcadeUi.text(this,"●  Buscando mando…",15,GREEN);
        connection.setPadding(u(11),0,u(10),0);
        connection.setBackground(gradient(0xff123b52,0xff061d2c,GREEN,17));
        connection.setGravity(Gravity.CENTER);connection.setSingleLine(true);
        connection.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        connection.setContentDescription("Gamepad conectado");
        titleRow.addView(connection,new LinearLayout.LayoutParams(u(220),u(36)));
        workspace.addView(titleRow,new LinearLayout.LayoutParams(-1,u(53)));

        LinearLayout middle=new LinearLayout(this);
        LinearLayout.LayoutParams mid=new LinearLayout.LayoutParams(-1,0,1);mid.topMargin=u(5);workspace.addView(middle,mid);
        drawing=new ControllerView(this);drawing.setBackground(gradient(0xff06162d,0xff0b2946,0xff2b9bd0,17));
        LinearLayout.LayoutParams image=new LinearLayout.LayoutParams(0,-1,12);image.rightMargin=u(10);middle.addView(drawing,image);

        // Diagnostic dashboard: clear hierarchy, restrained outlines, large live values.
        LinearLayout dashboard=new LinearLayout(this);
        dashboard.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams stats=new LinearLayout.LayoutParams(0,-1,11);
        middle.addView(dashboard,stats);
        buttons=metric(dashboard,"BOTONES","ABXY  ·  L1/R1  ·  START/SELECT",1.75f,15);
        LinearLayout axes=new LinearLayout(this);
        LinearLayout.LayoutParams axp=new LinearLayout.LayoutParams(-1,0,1.1f);
        axp.topMargin=u(7);dashboard.addView(axes,axp);
        LinearLayout.LayoutParams axisLeft=new LinearLayout.LayoutParams(0,-1,1);
        axisLeft.rightMargin=u(7);
        axesLeft=metricInRow(axes,"STICK IZQUIERDO","EJE X / EJE Y",axisLeft);
        axesRight=metricInRow(axes,"STICK DERECHO","EJE X / EJE Y",new LinearLayout.LayoutParams(0,-1,1));
        triggers=metric(dashboard,"GATILLOS  ·  L2 / R2","PRESIÓN ANALÓGICA",.9f,18);
        dpad=metric(dashboard,"CRUCETA  ·  D-PAD","DIRECCIONES",.8f,17);

        LinearLayout lower=new LinearLayout(this);lower.setGravity(Gravity.CENTER_VERTICAL);
        lower.setPadding(u(12),u(3),u(12),u(3));lower.setBackground(gradient(0xff123d65,0xff08223b,0xff3bb5e0,15));
        LinearLayout.LayoutParams lowerP=new LinearLayout.LayoutParams(-1,u(43));lowerP.topMargin=u(7);workspace.addView(lower,lowerP);
        last=MoaiArcadeUi.text(this,"Última entrada: ninguna",17,WHITE);
        last.setSingleLine(true);last.setEllipsize(android.text.TextUtils.TruncateAt.END);
        lower.addView(last,new LinearLayout.LayoutParams(0,-1,1));
        Button vibrate=MoaiArcadeUi.button(this,"◉  Probar vibración");
        vibrate.setTextColor(WHITE);vibrate.setBackground(gradient(0xff0a6a8c,0xff063050,CYAN,15));
        vibrate.setOnClickListener(v->vibrate());
        lower.addView(vibrate,new LinearLayout.LayoutParams(u(180),u(35)));

        LinearLayout foot=new LinearLayout(this);foot.setGravity(Gravity.CENTER_VERTICAL);
        TextView footer=MoaiArcadeUi.text(this,"← →  Navegar      OK  Elegir      Atrás  Volver",14,MUTED);
        foot.addView(footer,new LinearLayout.LayoutParams(0,-1,1));
        root.addView(foot,new LinearLayout.LayoutParams(-1,u(24)));
        setContentView(root);
    }
    private GradientDrawable gradient(int top,int bottom,int border,int radius){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{top,bottom});
        d.setCornerRadius(u(radius));
        d.setStroke(Math.max(1,u(1)),border);
        return d;
    }
    private void sideButton(LinearLayout parent,String label,Runnable action,boolean active){
        Button b=MoaiArcadeUi.button(this,label);
        b.setAllCaps(false);b.setTextSize(15);b.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
        b.setPadding(u(13),0,u(5),0);
        b.setTextColor(active?WHITE:0xffd6e8fa);
        b.setBackground(gradient(active?0xff0f607e:0xff0e2942,
            active?0xff07354f:0xff0a1e32,active?0xff51cde9:0xff224765,12));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,u(54));
        p.bottomMargin=u(8);parent.addView(b,p);
        b.setOnClickListener(v->action.run());
        b.setOnFocusChangeListener((v,focused)->{
            b.setBackground(gradient(focused?0xff178dae:(active?0xff137b9c:0xff133655),
                focused?0xff08486f:(active?0xff063c62:0xff0b223c),
                focused?0xffadfbff:(active?CYAN:0xff356e94),12));
            b.animate().scaleX(focused?1.018f:1f).scaleY(focused?1.018f:1f).setDuration(120).start();
        });
    }
    private LinearLayout diagnosticPanel(String heading,String helper){
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(u(13),u(7),u(12),u(7));
        panel.setBackground(gradient(0xff112c48,0xff0b2037,0xff2b516e,11));
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        View accent=new View(this);accent.setBackground(gradient(CYAN,0xff2093b6,0,3));
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(u(3),u(17));
        ap.rightMargin=u(8);top.addView(accent,ap);
        TextView title=MoaiArcadeUi.text(this,heading,15,WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        title.setSingleLine(true);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        panel.addView(top);
        return panel;
    }
    private TextView metric(LinearLayout column,String title,String helper,float weight,int valueSize){
        LinearLayout panel=diagnosticPanel(title,helper);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,0,weight);
        p.topMargin=u(7);column.addView(panel,p);
        TextView value=MoaiArcadeUi.text(this,"—",valueSize,0xffd8eeff);
        value.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        value.setGravity(Gravity.CENTER_VERTICAL);
        value.setLineSpacing(u(1),1.05f);
        value.setMaxLines(title.equals("BOTONES")?4:2);
        panel.addView(value,new LinearLayout.LayoutParams(-1,0,1));
        return value;
    }
    private TextView metricInRow(LinearLayout row,String title,String helper,LinearLayout.LayoutParams params){
        LinearLayout panel=diagnosticPanel(title,helper);row.addView(panel,params);
        TextView value=MoaiArcadeUi.text(this,"X +0.00   Y +0.00",16,0xffd8eeff);
        value.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        value.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(value,new LinearLayout.LayoutParams(-1,0,1));
        return value;
    }
    private void clear(){pressed.clear();lx=ly=rx=ry=lt=rt=hx=hy=0f;}
    private static float axis(MotionEvent e,int axis){
        float value=e.getAxisValue(axis);
        if(Float.isNaN(value))return 0;
        return Math.max(-1,Math.min(1,value));
    }
    private static float dead(float v){return Math.abs(v)<0.06f?0:v;}
    @Override public boolean onGenericMotionEvent(MotionEvent event){
        InputDevice device=event.getDevice();
        if(isController(device)&&(event.getSource()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK &&
                event.getAction()==MotionEvent.ACTION_MOVE){
            currentDevice=event.getDeviceId();
            lx=dead(axis(event,MotionEvent.AXIS_X));ly=dead(axis(event,MotionEvent.AXIS_Y));
            rx=dead(axis(event,MotionEvent.AXIS_Z));ry=dead(axis(event,MotionEvent.AXIS_RZ));
            hx=dead(axis(event,MotionEvent.AXIS_HAT_X));hy=dead(axis(event,MotionEvent.AXIS_HAT_Y));
            lt=Math.max(0,Math.max(axis(event,MotionEvent.AXIS_LTRIGGER),axis(event,MotionEvent.AXIS_BRAKE)));
            rt=Math.max(0,Math.max(axis(event,MotionEvent.AXIS_RTRIGGER),axis(event,MotionEvent.AXIS_GAS)));
            last.setText(String.format(Locale.ROOT,"Última entrada:  Stick L  %.2f / %.2f",lx,ly));
            display();return true;
        }
        return super.onGenericMotionEvent(event);
    }
    private static String name(int key){
        switch(key){
            case KeyEvent.KEYCODE_BUTTON_A:return "A";case KeyEvent.KEYCODE_BUTTON_B:return "B";
            case KeyEvent.KEYCODE_BUTTON_X:return "X";case KeyEvent.KEYCODE_BUTTON_Y:return "Y";
            case KeyEvent.KEYCODE_BUTTON_L1:return "L1";case KeyEvent.KEYCODE_BUTTON_R1:return "R1";
            case KeyEvent.KEYCODE_BUTTON_L2:return "L2";case KeyEvent.KEYCODE_BUTTON_R2:return "R2";
            case KeyEvent.KEYCODE_BUTTON_THUMBL:return "L3";case KeyEvent.KEYCODE_BUTTON_THUMBR:return "R3";
            case KeyEvent.KEYCODE_BUTTON_START:return "START";case KeyEvent.KEYCODE_BUTTON_SELECT:return "SELECT";
            case KeyEvent.KEYCODE_DPAD_UP:return "Arriba";case KeyEvent.KEYCODE_DPAD_DOWN:return "Abajo";
            case KeyEvent.KEYCODE_DPAD_LEFT:return "Izquierda";case KeyEvent.KEYCODE_DPAD_RIGHT:return "Derecha";
            default:return KeyEvent.keyCodeToString(key).replace("KEYCODE_","");
        }
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        InputDevice device=event.getDevice();
        int key=event.getKeyCode();
        if(isController(device)&&key!=KeyEvent.KEYCODE_BACK&&key!=KeyEvent.KEYCODE_HOME){
            currentDevice=event.getDeviceId();
            if(event.getAction()==KeyEvent.ACTION_DOWN){pressed.add(key);last.setText("Última entrada:  "+name(key));}
            else if(event.getAction()==KeyEvent.ACTION_UP)pressed.remove(key);
            display();
            // Controller test must observe buttons without activating other on-screen controls.
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
    private boolean down(int code){return pressed.contains(code);}
    private String mark(int code){return name(code)+": "+(down(code)?"PRESIONADO":"—");}
    private static String fmt(float x){return String.format(Locale.ROOT,"%+.2f",x);}
    private void display(){
        if(root==null)return;
        InputDevice device=InputDevice.getDevice(currentDevice);
        if(connection!=null)connection.setText(isController(device)?"●  "+device.getName():"●  Sin gamepad conectado");
        if(buttons!=null)buttons.setText(
           "A  "+(down(KeyEvent.KEYCODE_BUTTON_A)?"●":"○")+"     B  "+(down(KeyEvent.KEYCODE_BUTTON_B)?"●":"○")+
           "     X  "+(down(KeyEvent.KEYCODE_BUTTON_X)?"●":"○")+"     Y  "+(down(KeyEvent.KEYCODE_BUTTON_Y)?"●":"○")+
           "\nL1 "+(down(KeyEvent.KEYCODE_BUTTON_L1)?"●":"○")+"   R1 "+(down(KeyEvent.KEYCODE_BUTTON_R1)?"●":"○")+
           "   L3 "+(down(KeyEvent.KEYCODE_BUTTON_THUMBL)?"●":"○")+"   R3 "+(down(KeyEvent.KEYCODE_BUTTON_THUMBR)?"●":"○")+
           "\nSTART "+(down(KeyEvent.KEYCODE_BUTTON_START)?"●":"○")+
           "      SELECT "+(down(KeyEvent.KEYCODE_BUTTON_SELECT)?"●":"○"));
        if(axesLeft!=null)axesLeft.setText("X  "+fmt(lx)+"       Y  "+fmt(ly));
        if(axesRight!=null)axesRight.setText("X  "+fmt(rx)+"       Y  "+fmt(ry));
        if(triggers!=null)triggers.setText("L2   "+Math.round(lt*100)+"%          R2   "+Math.round(rt*100)+"%");
        if(dpad!=null)dpad.setText("↑ "+(hy<-.4||down(KeyEvent.KEYCODE_DPAD_UP)?"●":"○")+
                "   ↓ "+(hy>.4||down(KeyEvent.KEYCODE_DPAD_DOWN)?"●":"○")+
                "   ← "+(hx<-.4||down(KeyEvent.KEYCODE_DPAD_LEFT)?"●":"○")+
                "   → "+(hx>.4||down(KeyEvent.KEYCODE_DPAD_RIGHT)?"●":"○"));
        if(drawing!=null)drawing.invalidate();
    }
    private void vibrate(){
        InputDevice device=InputDevice.getDevice(currentDevice);
        Vibrator vibrator=device==null?null:device.getVibrator();
        if(vibrator==null||!vibrator.hasVibrator()){
            Toast.makeText(this,"Este gamepad no informa vibración compatible a Android",Toast.LENGTH_LONG).show();
            return;
        }
        try{
            if(Build.VERSION.SDK_INT>=26)vibrator.vibrate(VibrationEffect.createOneShot(250,VibrationEffect.DEFAULT_AMPLITUDE));
            else vibrator.vibrate(250);
            Toast.makeText(this,"Prueba de vibración enviada",Toast.LENGTH_SHORT).show();
        }catch(Exception e){Toast.makeText(this,"No se pudo activar la vibración",Toast.LENGTH_LONG).show();}
    }
    /** Vector-drawn controller with layered highlights, soft glow and live inputs.
     *  Scales as a single TV-safe scene; no external image and no fixed pixel clipping. */
    private final class ControllerView extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        ControllerView(Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        void fill(int color){p.setStyle(Paint.Style.FILL);p.setShader(null);p.clearShadowLayer();p.setColor(color);}
        void circle(Canvas c,float x,float y,float r,int color){fill(color);c.drawCircle(x,y,r,p);}
        void label(Canvas c,String s,float x,float y,int size,int color){
            fill(color);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
            p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,p);
        }
        void glow(Canvas c,float x,float y,float radius,int color){
            fill(color);p.setShader(new RadialGradient(x,y,radius,
                new int[]{0x7730d9ff,0x2224baff,0x0012c9ff},new float[]{0f,.48f,1f},
                Shader.TileMode.CLAMP));
            c.drawCircle(x,y,radius,p);p.setShader(null);
        }
        void round(Canvas c,float l,float t,float r,float b,float radius,int first,int second,int border){
            fill(first);p.setShader(new LinearGradient(l,t,r,b,first,second,Shader.TileMode.CLAMP));
            c.drawRoundRect(l,t,r,b,radius,radius,p);p.setShader(null);
            p.setColor(border);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);
            c.drawRoundRect(l,t,r,b,radius,radius,p);p.setStyle(Paint.Style.FILL);
        }
        void shoulder(Canvas c,float l,float t,float r,float b,String text,boolean active){
            if(active)glow(c,(l+r)/2,(t+b)/2,61,GREEN);
            round(c,l,t,r,b,21,active?0xff1c846f:0xff4c6685,
                active?0xff073a3e:0xff111f33,active?GREEN:0xff8ab7da);
            label(c,text,(l+r)/2,(t+b)/2+7,19,WHITE);
        }
        void input(Canvas c,String text,float x,float y,int col,boolean active){
            if(active)glow(c,x,y,45,col);
            circle(c,x,y,30,0xff09111e);
            circle(c,x,y,25,active?col:0xff1b2f47);
            circle(c,x,y,21,0xff0c1a2d);
            label(c,text,x,y+9,30,active?WHITE:col);
            if(active){p.setColor(col);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
                c.drawCircle(x,y,28,p);p.setStyle(Paint.Style.FILL);}
        }
        void stick(Canvas c,float x,float y,float dx,float dy,boolean active){
            glow(c,x,y,63,CYAN);
            circle(c,x,y,49,0xff0a1424);circle(c,x,y,44,active?GREEN:CYAN);
            circle(c,x,y,39,0xff111f33);
            circle(c,x+dx*19,y+dy*19,29,0xff07111f);
            circle(c,x+dx*19,y+dy*19,26,0xff29415c);
            fill(0xff7794ad);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);
            c.drawCircle(x+dx*19,y+dy*19,22,p);p.setStyle(Paint.Style.FILL);
        }
        @Override protected void onDraw(Canvas raw){
            super.onDraw(raw);
            int save=raw.save();
            float scale=Math.min(getWidth()/620f,getHeight()/420f);
            raw.translate((getWidth()-620*scale)/2,(getHeight()-420*scale)/2);
            raw.scale(scale,scale);
            Canvas c=raw;

            // Floating glow and illuminated floor underneath the controller.
            glow(c,310,218,300,CYAN);
            fill(0xff12466b);p.setShader(new RadialGradient(310,385,230,
                new int[]{0xaa13c9f9,0x4429b7e4,0x00071225},null,Shader.TileMode.CLAMP));
            c.drawOval(65,357,560,409,p);p.setShader(null);

            // Shoulder and analog trigger housings are behind the main chassis.
            shoulder(c,113,70,222,124,"L2",down(KeyEvent.KEYCODE_BUTTON_L2)||lt>.3);
            shoulder(c,401,70,510,124,"R2",down(KeyEvent.KEYCODE_BUTTON_R2)||rt>.3);
            shoulder(c,100,108,225,154,"L1",down(KeyEvent.KEYCODE_BUTTON_L1));
            shoulder(c,396,108,521,154,"R1",down(KeyEvent.KEYCODE_BUTTON_R1));

            Path shell=new Path();
            shell.moveTo(169,130);
            shell.cubicTo(112,122,77,160,65,206);
            shell.lineTo(38,316);
            shell.cubicTo(22,379,75,395,116,360);
            shell.lineTo(183,293);
            shell.cubicTo(232,320,385,320,437,293);
            shell.lineTo(502,360);
            shell.cubicTo(550,394,600,374,583,314);
            shell.lineTo(556,206);
            shell.cubicTo(543,159,500,120,447,130);
            shell.close();
            fill(0xff00070d);p.setShadowLayer(21,0,14,0xff000000);
            c.drawPath(shell,p);p.clearShadowLayer();
            p.setShader(new LinearGradient(70,120,560,370,new int[]{
                0xff4a6480,0xff17263b,0xff091627,0xff354d68
            },new float[]{0f,.31f,.68f,1f},Shader.TileMode.CLAMP));
            c.drawPath(shell,p);p.setShader(null);
            fill(0xffa9def8);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
            c.drawPath(shell,p);p.setStyle(Paint.Style.FILL);

            // Blue illuminated grips.
            fill(CYAN);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);
            p.setShadowLayer(13,0,0,CYAN);
            Path leftGrip=new Path();leftGrip.moveTo(92,230);leftGrip.cubicTo(75,281,49,337,75,355);
            Path rightGrip=new Path();rightGrip.moveTo(531,230);rightGrip.cubicTo(552,281,567,337,550,356);
            c.drawPath(leftGrip,p);c.drawPath(rightGrip,p);p.clearShadowLayer();p.setStyle(Paint.Style.FILL);

            // Central body.
            round(c,205,151,417,287,34,0xff253b55,0xff0c1829,0xff587899);
            round(c,248,176,369,218,14,0xff091729,0xff192f47,0xff2a6080);
            label(c,"MOAI",310,207,20,CYAN);

            // D-pad with four independently illuminated directions.
            circle(c,157,222,65,0xff0a1526);
            fill(0xff14283e);c.drawRoundRect(142,169,173,277,7,7,p);
            c.drawRoundRect(106,205,208,241,7,7,p);
            label(c,"▲",158,196,21,(hy<-.4||down(KeyEvent.KEYCODE_DPAD_UP))?GREEN:WHITE);
            label(c,"▼",158,265,21,(hy>.4||down(KeyEvent.KEYCODE_DPAD_DOWN))?GREEN:WHITE);
            label(c,"◀",122,233,21,(hx<-.4||down(KeyEvent.KEYCODE_DPAD_LEFT))?GREEN:WHITE);
            label(c,"▶",194,233,21,(hx>.4||down(KeyEvent.KEYCODE_DPAD_RIGHT))?GREEN:WHITE);

            // Digital keys: buttons use exactly the actual Android events.
            input(c,"Y",473,176,0xffffdc43,down(KeyEvent.KEYCODE_BUTTON_Y));
            input(c,"X",431,218,0xff27b9ff,down(KeyEvent.KEYCODE_BUTTON_X));
            input(c,"B",515,218,0xffff6175,down(KeyEvent.KEYCODE_BUTTON_B));
            input(c,"A",473,260,0xff38f58e,down(KeyEvent.KEYCODE_BUTTON_A));

            // Control face buttons, then twin analog sticks.
            input(c,"▣",259,239,0xffafddff,down(KeyEvent.KEYCODE_BUTTON_SELECT));
            input(c,"≡",361,239,0xffafddff,down(KeyEvent.KEYCODE_BUTTON_START));
            stick(c,237,313,lx,ly,down(KeyEvent.KEYCODE_BUTTON_THUMBL));
            stick(c,384,313,rx,ry,down(KeyEvent.KEYCODE_BUTTON_THUMBR));
            label(c,"L3",237,390,14,down(KeyEvent.KEYCODE_BUTTON_THUMBL)?GREEN:MUTED);
            label(c,"R3",384,390,14,down(KeyEvent.KEYCODE_BUTTON_THUMBR)?GREEN:MUTED);
            raw.restoreToCount(save);
        }
    }
}
