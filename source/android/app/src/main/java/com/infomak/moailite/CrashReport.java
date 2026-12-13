package com.infomak.moailite;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Build;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/** Keeps the last uncaught error locally; never sends reports over the network. */
public final class CrashReport {
    private static final String FILE="last-crash.txt";
    private static final java.util.concurrent.ExecutorService STEPS=new java.util.concurrent.ThreadPoolExecutor(1,1,0L,java.util.concurrent.TimeUnit.MILLISECONDS,new java.util.concurrent.ArrayBlockingQueue<>(32),new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy());
    private CrashReport() {}
    public static void install(Context context) {
        File target=new File(context.getFilesDir(),FILE);
        Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            try {
                StringWriter text=new StringWriter();
                PrintWriter writer=new PrintWriter(text);
                writer.println("MOAI Lite Deluxe 0.1.28 · Android "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")");
                writer.println(Build.MANUFACTURER+" "+Build.MODEL);
                writer.println("Hilo: "+thread.getName());
                error.printStackTrace(writer);writer.flush();
                try(FileOutputStream out=new FileOutputStream(target)){
                    byte[] bytes=text.toString().getBytes(StandardCharsets.UTF_8);
                    out.write(bytes,0,Math.min(bytes.length,65536));out.getFD().sync();
                }
            } catch(Throwable ignored) {
                // Reporting must not interfere with Android's original crash handler.
            } finally {
                if(previous!=null)previous.uncaughtException(thread,error);
            }
        });
    }
    static String read(Context context) {
        File target=new File(context.getFilesDir(),FILE);
        if(!target.isFile())return "";
        try(FileInputStream in=new FileInputStream(target);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;
            while(out.size()<65536&&(n=in.read(buf,0,Math.min(buf.length,65536-out.size())))!=-1)out.write(buf,0,n);
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }catch(IOException e){return "";}
    }
    public static void show(Activity activity,boolean onlyIfPresent) {
        String report=read(activity);
        if(report.isEmpty()&&onlyIfPresent)return;
        String system=systemReport(activity);
        report="MOAI Lite Deluxe 0.1.28 · "+Build.MANUFACTURER+" "+Build.MODEL+" · Android "+Build.VERSION.RELEASE+
            "\nÚltimo paso: "+activity.getSharedPreferences("diagnostics",0).getString("step","Sin navegación registrada")+
            "\n\n"+system+"\nÚltimos pasos:\n"+contextHistory(activity)+"\n\nRegistro Java:\n"+(report.isEmpty()?"No se capturó una excepción Java. Esto no descarta otros tipos de cierre.":report);
        TextView text=new TextView(activity);text.setTextSize(15);text.setPadding(24,20,24,20);
        text.setTextIsSelectable(true);
        text.setText("Fotografiá este informe para revisar el cierre. Se guarda solo en este dispositivo.\n\n"+report);
        ScrollView scroll=new ScrollView(activity);scroll.setFocusable(true);scroll.addView(text);
        new AlertDialog.Builder(activity).setTitle("Informe del último cierre").setView(scroll)
            .setPositiveButton("Cerrar",null).setNeutralButton("Borrar registro Java",(d,w)->new File(activity.getFilesDir(),FILE).delete()).show();
    }
    private static String contextHistory(Context context){return context.getSharedPreferences("diagnostics",0).getString("history","");}
    public static void step(Context context,String value) {
        Context app=context.getApplicationContext();
        STEPS.execute(()->saveStep(app,value));
    }
    private static void saveStep(Context context,String value) {
        String history=contextHistory(context)+DateFormat.getTimeInstance().format(new Date())+" · "+value+"\n";
        String[] lines=history.split("\n");
        if(lines.length>24){StringBuilder tail=new StringBuilder();for(int i=lines.length-24;i<lines.length;i++)tail.append(lines[i]).append('\n');history=tail.toString();}
        context.getSharedPreferences("diagnostics",0).edit().putString("step",value).putString("history",history).commit();
    }
    static String systemReport(Context context) {
        if(Build.VERSION.SDK_INT<30)return "Este Android no ofrece el historial de cierres del sistema.";
        try {
            ActivityManager manager=(ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);
            List<ApplicationExitInfo> exits=manager.getHistoricalProcessExitReasons(context.getPackageName(),0,3);
            if(exits.isEmpty())return "Android todavía no devolvió un historial de cierres. Reproducí el cierre y volvé a consultar este menú.";
            StringBuilder out=new StringBuilder("Historial de Android (más reciente primero):\n");
            for(ApplicationExitInfo exit:exits) {
                out.append(DateFormat.getDateTimeInstance().format(new Date(exit.getTimestamp())))
                    .append("\nMotivo: ").append(reason(exit.getReason())).append(" (").append(exit.getReason()).append(")")
                    .append(" · estado ").append(exit.getStatus())
                    .append("\nProceso: ").append(exit.getProcessName())
                    .append("\nMemoria PSS/RSS: ").append(exit.getPss()).append(" / ").append(exit.getRss()).append(" KB")
                    .append("\nDetalle: ").append(exit.getDescription()==null?"Sin detalle":exit.getDescription()).append("\n\n");
            }
            return out.toString();
        }catch(RuntimeException error){return "No se pudo consultar Android: "+error.getClass().getSimpleName();}
    }
    private static String reason(int code) {
        switch(code){
            case 1:return "Salida solicitada por el proceso";
            case 2:return "Señal del sistema";
            case 3:return "Falta de memoria";
            case 4:return "Excepción Java";
            case 5:return "Fallo nativo";
            case 6:return "Aplicación sin responder (ANR)";
            case 9:return "Uso excesivo de recursos";
            case 10:return "Cierre solicitado por el usuario";
            case 11:return "Usuario detenido";
            case 12:return "Dependencia terminada";
            case 14:return "Actualización del paquete";
            case 15:return "Cambio de estado del paquete";
            default:return "Otro motivo indicado por Android";
        }
    }
}
