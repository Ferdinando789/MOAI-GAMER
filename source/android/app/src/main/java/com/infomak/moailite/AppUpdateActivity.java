package com.infomak.moailite;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;
import androidx.core.content.FileProvider;

/** TV-friendly updater. Only Android's installer performs the final installation. */
public final class AppUpdateActivity extends Activity {
    private AppUpdates updates;
    private TextView status;
    private ProgressBar progress;
    private String installedVersion = "";
    private Button install,search;
    private boolean waitingPermission;
    private final Runnable changed=this::render;
    @Override protected void onCreate(Bundle state){
        Appearance.theme(this);super.onCreate(state);ScreenCalibration.fullscreen(this);
        if(!ActivationState.activated(this)){ActivationActivity.open(this);return;}
        updates=AppUpdates.get(this);waitingPermission=state!=null&&state.getBoolean("waitingPermission");
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(Appearance.background(this));
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);int pad=dp(28);panel.setPadding(pad,pad,pad,pad);scroll.addView(panel);setContentView(scroll);ScreenCalibration.apply(this,scroll);
        TextView title=new TextView(this);title.setText("Actualizaciones de MOAI");title.setTextSize(26);title.setTextColor(Appearance.text(this));panel.addView(title);
        TextView info=new TextView(this);try{installedVersion=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception ignored){}
        info.setText("Versión instalada: "+installedVersion);info.setTextSize(16);info.setTextColor(Appearance.text(this));info.setPadding(0,dp(12),0,dp(16));panel.addView(info);
        Switch automatic=new Switch(this);automatic.setText("Buscar y descargar automáticamente");automatic.setChecked(updates.automatic());automatic.setTextSize(18);Appearance.control(automatic);panel.addView(automatic,new LinearLayout.LayoutParams(-1,dp(62)));automatic.setOnCheckedChangeListener((v,on)->{updates.automatic(on);if(on)updates.check(false);});
        status=new TextView(this);status.setTextColor(Appearance.text(this));status.setTextSize(18);status.setPadding(0,dp(16),0,dp(6));panel.addView(status);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        ColorStateList accent = ColorStateList.valueOf(Appearance.selection(this));
        progress.setProgressTintList(accent);
        progress.setIndeterminateTintList(accent);
        LinearLayout.LayoutParams meter = new LinearLayout.LayoutParams(-1, dp(12));
        meter.bottomMargin = dp(8);
        panel.addView(progress, meter);
        search=button(panel,"Buscar actualización ahora",()->updates.check(true));
        button(panel,"Novedades de versión",this::showChanges);
        install=button(panel,"Instalar actualización",this::install);
        button(panel,"Volver",this::finish);
        render();search.requestFocus();
    }
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private Button button(LinearLayout p,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);Appearance.arcadeControl(b);p.addView(b,new LinearLayout.LayoutParams(-1,dp(58)));b.setOnClickListener(v->action.run());return b;}
    private void render() {
        if (updates == null || status == null || isFinishing()) return;
        boolean busy = updates.busy();
        boolean ready = !busy && updates.readyToInstall();
        int percent = updates.downloadPercent();
        status.setText(updates.message);
        progress.setVisibility(busy || ready ? View.VISIBLE : View.GONE);
        progress.setIndeterminate(busy && percent < 0);
        if (!progress.isIndeterminate()) progress.setProgress(ready ? 100 : Math.max(0, percent));
        search.setEnabled(!busy);
        install.setEnabled(ready);
    }

    private void showChanges() {
        StringBuilder body = new StringBuilder();
        AppRelease pending = updates.pendingRelease();
        if (pending != null && pending.newerThan(updates.installed())) {
            body.append("Versión disponible · ").append(pending.version).append('\n');
            if (!appendChanges(body, pending.json.optJSONArray("changes"))) {
                body.append("No hay un listado de cambios para esta versión.\n");
            }
            body.append('\n');
        }
        body.append("Versión instalada · ").append(installedVersion).append('\n');
        try (InputStream in = getAssets().open("update-notes.json")) {
            JSONObject notes = new JSONObject(new String(AppUpdates.readLimited(in, 65536), StandardCharsets.UTF_8));
            if (!appendChanges(body, notes.optJSONArray(installedVersion))) {
                body.append("No hay un listado de cambios para esta versión.");
            }
        } catch (Exception ignored) {
            body.append("No se pudieron leer las novedades de la versión instalada.");
        }
        ReportScroll.attach(new AlertDialog.Builder(this).setTitle("Novedades de versión"), body.toString())
                .setPositiveButton("Cerrar", null)
                .show();
    }

    private static boolean appendChanges(StringBuilder body, JSONArray changes) {
        if (changes == null) return false;
        boolean added = false;
        for (int i = 0; i < changes.length(); i++) {
            Object entry = changes.opt(i);
            if (!(entry instanceof String)) continue;
            String change = ((String) entry).trim();
            if (change.isEmpty()) continue;
            body.append("• ").append(change).append('\n');
            added = true;
        }
        return added;
    }
    private void install(){
        if(!updates.readyToInstall()){status.setText("Primero buscá y descargá la actualización");return;}
        if(Build.VERSION.SDK_INT>=26&&!getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(this).setTitle("Permitir la actualización de MOAI")
                .setMessage("Android necesita que autorices a MOAI para instalar esta actualización. Se abrirán los ajustes; habilitá el permiso para MOAI y volvé. La instalación seguirá pidiendo tu confirmación.")
                .setPositiveButton("Abrir ajustes",(d,w)->{try{waitingPermission=true;startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())),201);}catch(ActivityNotFoundException|SecurityException e){waitingPermission=false;status.setText("Abrí Ajustes de Android → Apps → Acceso especial → Instalar apps desconocidas y autorizá MOAI.");}})
                .setNegativeButton("Ahora no",null).show();return;
        }
        waitingPermission=false;
        try{
            Uri uri=FileProvider.getUriForFile(this,getPackageName()+".updates",updates.apk());
            Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri("Actualización de MOAI",uri));startActivity(i);
            status.setText("Confirmá Actualizar en el instalador de Android. Si cancelás, podés volver a intentarlo aquí.");
        }catch(ActivityNotFoundException|SecurityException e){status.setText("No se pudo abrir el instalador de Android en este dispositivo");}
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==201){boolean requested=waitingPermission;waitingPermission=false;if(requested&&Build.VERSION.SDK_INT>=26&&getPackageManager().canRequestPackageInstalls())install();else if(status!=null)status.setText("Permiso no concedido. Podés seguir usando MOAI y actualizar después.");}}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putBoolean("waitingPermission",waitingPermission);}
    @Override protected void onResume(){super.onResume();if(updates!=null){updates.listen(changed);render();updates.check(false);}}
    @Override protected void onPause(){if(updates!=null)updates.unlisten(changed);super.onPause();}
}
