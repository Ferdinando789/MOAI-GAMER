package com.infomak.moailite;

import android.app.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.infomak.moai.games.ArcadeEmulatorManager;
import java.io.*;
import java.util.concurrent.*;

/** Dedicated :arcade process: its native heaps and threads disappear when the game is closed. */
public final class ArcadeGameActivity extends Activity implements SurfaceHolder.Callback {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private ArcadeEmulatorManager engine;
    private ArcadeInput input;
    private volatile Surface surface;
    private volatile int width=1,height=1;
    private volatile boolean initialized,closed;
    private boolean ready,paused,opening,foreground;
    private TextView message;
    private SurfaceView video;
    private FrameLayout gameRoot;
    private String filename,name;
    private boolean driving,firstBoot,flycast;
    private android.hardware.input.InputManager inputManager;
    private final android.hardware.input.InputManager.InputDeviceListener deviceListener=new android.hardware.input.InputManager.InputDeviceListener(){public void onInputDeviceAdded(int id){}public void onInputDeviceChanged(int id){}public void onInputDeviceRemoved(int id){if(input!=null)input.removeDevice(id);}};
    @Override protected void onCreate(Bundle state){
        Appearance.theme(this);super.onCreate(state);ScreenCalibration.fullscreen(this);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        filename=getIntent().getStringExtra("filename");name=getIntent().getStringExtra("name");flycast="flycast".equals(getIntent().getStringExtra("engine"));
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);setContentView(root);gameRoot=root;
        video=new SurfaceView(this);root.addView(video,new FrameLayout.LayoutParams(-1,-1));video.getHolder().addCallback(this);
        message=new TextView(this);message.setText("Preparando "+(name==null?"juego":name)+"…");message.setTextColor(Color.WHITE);message.setTextSize(16);message.setPadding(dp(12),dp(8),dp(12),dp(8));root.addView(message,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        Button menu=new Button(this);menu.setText("☰");menu.setContentDescription("Pausa y controles");Appearance.control(menu);FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(dp(48),dp(44),Gravity.TOP|Gravity.END);root.addView(menu,mp);menu.setOnClickListener(v->pauseMenu());
        driving=!flycast&&ArcadeDrivingBridge.supports(filename);
        engine=new ArcadeEmulatorManager();input=new ArcadeInput((player,mask)->{if(initialized&&!closed)engine.input(player,mask);},driving?(player,mask,wheel,gas,brake)->{if(initialized&&!closed)ArcadeDrivingBridge.state(player,mask,wheel,gas,brake);}:null,filename);
        inputManager=(android.hardware.input.InputManager)getSystemService(INPUT_SERVICE);if(inputManager!=null)inputManager.registerInputDeviceListener(deviceListener,main);
        if(getPackageManager().hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)&&!getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK))touchControls(root);
    }
    @Override public void surfaceCreated(SurfaceHolder holder){surface=holder.getSurface();if(initialized)engine.surface(surface,width,height);startGame();}
    @Override public void surfaceChanged(SurfaceHolder holder,int format,int w,int h){surface=holder.getSurface();width=w;height=h;if(initialized)engine.surface(surface,w,h);}
    @Override public void surfaceDestroyed(SurfaceHolder holder){surface=null;if(initialized&&!closed)engine.surface(null,0,0);}
    private void startGame(){
        if(opening||closed)return;opening=true;
        worker.execute(()->{
            try{
                if(!ArcadeStore.supported())throw new IOException("El motor necesita Android 8 o posterior");
                String gameAbi=ArcadeStore.abi();
                if(flycast&&!("arm64-v8a".equals(gameAbi)||"armeabi-v7a".equals(gameAbi)))throw new IOException("Flycast requiere Android ARM de 32 o 64 bits");
                ArcadeStore store=ArcadeStore.get(this);
                File rom=flycast?FlycastFiles.rom(this,filename):store.rom(filename);
                File core=flycast?new File(getApplicationInfo().nativeLibraryDir,"libflycast_libretro_android.so"):store.core();
                if(!core.isFile())throw new IOException(flycast?"Falta el núcleo interno de Flycast":"Primero instalá el motor Arcade");
                if(!rom.isFile())throw new IOException("El juego no está instalado");
                if(flycast)FlycastFiles.validateName(filename);else ArcadeStore.validateZip(rom);
                ArcadeStore.validateElf(core,gameAbi);
                if(closed)return;firstBoot=!flycast&&ArcadeDrivingBridge.needsFirstBoot(filename,rom.getParentFile());
                String runnerCore=flycast?core.getAbsolutePath():ArcadeDrivingBridge.prepare(this,core.getAbsolutePath(),driving,firstBoot);
                engine.initialize(runnerCore,rom.getParent());initialized=true;if(closed)return;
                Surface current=surface;if(current==null||!current.isValid())throw new IOException("La pantalla del juego no está disponible");engine.surface(current,width,height);
                CrashReport.step(this,"Arcade: cargando "+filename);engine.load(rom.getAbsolutePath());
                main.post(()->{if(!closed){ready=true;if(!flycast)fitVideo();if(!foreground||paused)engine.pause();message.setText(flycast?"Flycast · D-pad / Stick · Botones A-B-X-Y · Atrás: menú":firstBoot?"Preparando primer arranque de Pac-Man… Esperá unos segundos; después ingresá dos fichas con Select.":ArcadeInput.superPinball(filename)?"Super Pinball Action · L2: paleta izquierda | R2: paleta derecha | A: lanzar | Select: ficha | Start: iniciar":ArcadeInput.flipperJack(filename)?"Flipper Jack · L2: acción A | R2: acción B | Select: ficha | Start: iniciar":driving?"Select · Ficha | Start · Iniciar | Stick · Volante | A/R2 · Acelerar | B/L2 · Frenar | X · Cambio":"Select · Ficha | Start · Iniciar | Atrás / Menú · Controles");main.postDelayed(()->{if(!closed)message.setVisibility(View.GONE);},firstBoot?15000:6000);}});
                inspectNativeResult();
            }catch(Throwable error){main.post(()->{if(!closed)new AlertDialog.Builder(this).setTitle("No se pudo iniciar el juego").setMessage(ArcadeStore.message(error)).setPositiveButton("Volver",(d,w)->finish()).setOnCancelListener(d->finish()).show();});}
        });
    }
    /** The original JNI method returns void; read only this process' recent runner errors when available. */
    private void inspectNativeResult(){
        java.lang.Process logs=null;
        try{
            logs=new ProcessBuilder("logcat","-d","-t","60","--pid="+android.os.Process.myPid(),"ArcadeRunner:E","*:S").redirectErrorStream(true).start();
            if(!logs.waitFor(2,TimeUnit.SECONDS))return;
            try(BufferedReader in=new BufferedReader(new InputStreamReader(logs.getInputStream()))){String line;boolean failed=false;while((line=in.readLine())!=null)if(line.contains("El core no pudo cargar la ROM")||line.contains("Error al vincular símbolos"))failed=true;
                if(failed)main.post(()->{if(!closed){ready=false;new AlertDialog.Builder(this).setTitle("ROM no compatible").setMessage(flycast?"Flycast no pudo cargar este juego. Comprobá formato, BIOS y compatibilidad del renderizador 3D.":"El motor no pudo cargar esta ROM. Revisá que corresponda a FBNeo y que tenga los archivos o BIOS necesarios.").setPositiveButton("Volver",(d,w)->finish()).setOnCancelListener(d->finish()).show();}});
            }
        }catch(Exception ignored){}finally{if(logs!=null)logs.destroy();}
    }
    /** Resize only the video surface; menus and gamepad keep the TV orientation. */
    private void fitVideo(){
        if(closed||gameRoot==null)return;
        float ratio=ArcadeDrivingBridge.aspect();int w=gameRoot.getWidth(),h=gameRoot.getHeight();
        if(ratio>0&&w>0&&h>0){
            int vw=w,vh=Math.round(w/ratio);if(vh>h){vh=h;vw=Math.round(h*ratio);}
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(vw,vh,Gravity.CENTER);video.setLayoutParams(p);
        }
    }
    private void pauseMenu(){
        if(!ready||paused||closed)return;paused=true;input.clear();engine.pause();
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(name==null?"Arcade":name).setItems(new String[]{"Insertar ficha","Iniciar / Start","Controles","Reiniciar juego","Salir del juego"},(d,w)->{
            if(w==0)pulse(16);else if(w==1)pulse(32);else if(w==2)controls();else if(w==3){input.clear();engine.reset();}else finish();
        }).setNegativeButton("Continuar",null).create();
        dialog.setOnDismissListener(d->{if(!closed&&!isFinishing()){paused=false;engine.resume();}});dialog.show();
    }
    private void pulse(int bit){engine.resume();input.touch(bit,true);main.postDelayed(()->input.touch(bit,false),120);}
    private void controls(){new AlertDialog.Builder(this).setTitle(driving?"Controles de conducción":"Controles Arcade").setMessage(ArcadeInput.superPinball(filename)?"Super Pinball Action\n\nL2: paleta izquierda.\nR2: paleta derecha.\nPodés apretar ambos gatillos a la vez.\nA / X: lanzar bola o sacudir lado derecho.\nB / Y: lanzar bola o sacudir lado izquierdo.\n\nSelect: ficha · Start: iniciar.\nAtrás abre el menú.":ArcadeInput.flipperJack(filename)?"Flipper Jack\n\nL2: acción A.\nR2: acción B.\nPodés apretar los dos gatillos a la vez.\nA y B también siguen disponibles.\n\nSelect: ficha · Start: iniciar.\nAtrás abre el menú.":driving?"Gamepad:\nSelect: ficha · Start: iniciar.\nStick izquierdo o cruceta: volante.\nA o gatillo R2: acelerar.\nB o gatillo L2: frenar.\nX / Y / R1: cambiar marcha.\n\nControl remoto: flechas para dirigir, OK para acelerar. Atrás abre el menú.":"Gamepad: D-pad o stick para moverte.\nX / Y / R1: golpes. A / B / R2: patadas.\nSelect: ficha. Start: iniciar.\n\nControl remoto: flechas para moverte y OK para botón A. Atrás abre el menú para ficha, Start y salir.\n\nPodés conectar hasta dos gamepads Bluetooth o USB.").setPositiveButton("Cerrar",null).show();}
    private void touchControls(FrameLayout root){
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.BOTTOM);bar.setPadding(dp(8),0,dp(8),dp(6));FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,dp(116),Gravity.BOTTOM);root.addView(bar,bp);
        LinearLayout direction=new LinearLayout(this);direction.setOrientation(LinearLayout.VERTICAL);bar.addView(direction,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout top=new LinearLayout(this),bottom=new LinearLayout(this);direction.addView(top);direction.addView(bottom);touch(top,"↑",1);touch(top,"Ficha",16);touch(top,"Start",32);touch(bottom,"←",4);touch(bottom,"↓",2);touch(bottom,"→",8);
        if(ArcadeInput.pinballTriggers(filename)){LinearLayout flippers=new LinearLayout(this);bar.addView(flippers,new LinearLayout.LayoutParams(0,-1,1));touch(flippers,"L2",512);touch(flippers,"R2",1024);if(ArcadeInput.superPinball(filename)){touch(flippers,"Lanzar",64);touch(flippers,"Sacudir",128);}return;}
        LinearLayout attacks=new LinearLayout(this);attacks.setOrientation(LinearLayout.VERTICAL);bar.addView(attacks,new LinearLayout.LayoutParams(0,-1,1));LinearLayout punches=new LinearLayout(this),kicks=new LinearLayout(this);attacks.addView(punches);attacks.addView(kicks);touch(punches,"X",64);touch(punches,"Y",128);touch(punches,"R1",256);touch(kicks,"A",512);touch(kicks,"B",1024);touch(kicks,"R2",2048);
    }
    private void touch(LinearLayout row,String label,int bit){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(13);b.setMinHeight(0);b.setPadding(0,0,0,0);b.setAlpha(.7f);Appearance.control(b);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(3),0,dp(3),dp(3));row.addView(b,p);b.setFocusable(false);b.setOnTouchListener((v,e)->{if(!ready||paused)return false;if(e.getAction()==MotionEvent.ACTION_DOWN){input.touch(bit,true);return true;}if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL){input.touch(bit,false);if(e.getAction()==MotionEvent.ACTION_UP)v.performClick();return true;}return true;});b.setOnClickListener(v->{});}
    @Override public boolean dispatchKeyEvent(KeyEvent e){if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getKeyCode()==KeyEvent.KEYCODE_MENU&&!ArcadeInput.isPadEvent(e)){pauseMenu();return true;}if(ready&&!paused&&input.key(e))return true;return super.dispatchKeyEvent(e);}
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){if(ready&&!paused&&input.motion(e))return true;return super.dispatchGenericMotionEvent(e);}
    @Override public void onBackPressed(){if(ready)pauseMenu();else finish();}
    @Override protected void onPause(){foreground=false;if(initialized){input.clear();engine.pause();}super.onPause();}
    @Override protected void onResume(){super.onResume();foreground=true;if(initialized&&!paused)engine.resume();}
    @Override protected void onDestroy(){closed=true;if(inputManager!=null)inputManager.unregisterInputDeviceListener(deviceListener);main.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();if(isFinishing()&&inArcadeProcess())new Handler(Looper.getMainLooper()).postDelayed(()->android.os.Process.killProcess(android.os.Process.myPid()),250);}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)ScreenCalibration.fullscreen(this);}
    private boolean inArcadeProcess(){
        String wanted=getPackageName()+":arcade";if(Build.VERSION.SDK_INT>=28)return wanted.equals(Application.getProcessName());
        ActivityManager manager=(ActivityManager)getSystemService(ACTIVITY_SERVICE);java.util.List<ActivityManager.RunningAppProcessInfo> processes=manager==null?null:manager.getRunningAppProcesses();if(processes!=null)for(ActivityManager.RunningAppProcessInfo p:processes)if(p.pid==android.os.Process.myPid())return wanted.equals(p.processName);return false;
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}

