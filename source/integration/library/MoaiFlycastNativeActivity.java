package com.infomak.moailite;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import com.flycast.emulator.MoaiFlycastRuntime;
import com.flycast.emulator.MoaiTvDocumentsProvider;
import com.flycast.emulator.NativeGLActivity;
import org.json.*;
import java.io.*;
import java.util.*;

/** MOAI owns the library, downloads and navigation; Flycast only runs games. */
public final class MoaiFlycastNativeActivity extends Activity {
    private LinearLayout root,body;
    private TextView status;
    private String page="Mis juegos";
    private boolean working;
    private int generation;
    private String selectedPath="";
    private int activeTabId;
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);Appearance.theme(this);ScreenCalibration.fullscreen(this);
        if(saved!=null)page=saved.getString("page","Mis juegos");
        render();
    }
    @Override protected void onResume() { super.onResume();if(root!=null&&!working)render(); }
    @Override protected void onSaveInstanceState(Bundle state) { super.onSaveInstanceState(state);state.putString("page",page); }
    @Override protected void onDestroy() { generation++;super.onDestroy(); }
    private boolean installed() { return MoaiFlycastCoreInstaller.isInstalled(this); }
    private void render() {
        if(isFinishing()||isDestroyed())return;
        generation++;
        root=MoaiArcadeUi.screen(this);
        root.addView(MoaiArcadeUi.brand(this,"FLYCAST",installed()?"●  Núcleo instalado":null));
        TextView crumb=MoaiArcadeUi.text(this,"ARCADE  /  FLYCAST",10,MoaiArcadeUi.MUTED);
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(5);root.addView(crumb,cp);
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=MoaiArcadeUi.text(this,page,30,MoaiArcadeUi.WHITE);
        heading.addView(title,new LinearLayout.LayoutParams(0,dp(38),1));
        if(page.equals("Mis juegos")||page.equals("Catálogo GitHub")) {
            Button refresh=MoaiArcadeUi.button(this,"↻  Actualizar");
            refresh.setContentDescription("Actualizar "+page);
            refresh.setOnClickListener(v->{if(!working){if(page.equals("Catálogo GitHub"))showCatalog(true);else render();}});
            heading.addView(refresh,new LinearLayout.LayoutParams(dp(130),dp(34)));
        }
        root.addView(heading);
        LinearLayout tabs=new LinearLayout(this);tabs.setClipChildren(false);
        for(String label:new String[]{"Mis juegos","Catálogo GitHub","Buscar juegos","Núcleo"}) {
            Button b=MoaiArcadeUi.tab(this,label,label.equals(page));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(38));lp.rightMargin=dp(12);tabs.addView(b,lp);
            b.setOnClickListener(v->{if(working){message("Hay una operación en curso");return;}page=label;render();});
            if(label.equals(page)){activeTabId=b.getId();b.requestFocus();}
        }
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.topMargin=dp(8);root.addView(tabs,tp);
        status=MoaiArcadeUi.text(this,"",13,MoaiArcadeUi.MUTED);
        status.setPadding(0,dp(7),0,dp(7));root.addView(status);
        ScrollView scroll=new ScrollView(this);scroll.setClipToPadding(false);scroll.setClipChildren(false);
        scroll.setPadding(dp(5),dp(5),dp(5),dp(5));scroll.setVerticalScrollBarEnabled(false);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setClipChildren(false);body.setClipToPadding(false);scroll.addView(body);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=new LinearLayout(this);footer.setGravity(Gravity.CENTER_VERTICAL);
        Button back=control("‹  Volver a ARCADE");back.setOnClickListener(v->onBackPressed());footer.addView(back,new LinearLayout.LayoutParams(dp(190),dp(36)));
        TextView help=MoaiArcadeUi.text(this,"OK  Jugar      Atrás  Volver",13,MoaiArcadeUi.MUTED);help.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);footer.addView(help,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,dp(36));fp.topMargin=dp(9);root.addView(footer,fp);
        root.setClipChildren(false);setContentView(root);
        if(page.equals("Mis juegos"))showLibrary();
        else if(page.equals("Catálogo GitHub"))showCatalog(false);
        else if(page.equals("Buscar juegos"))showSearch();
        else showCore();
    }
    private View gameCard(String original,String system,File file,boolean available,Runnable action) {
        String title=MoaiGamePresentation.title(original);
        int width=(getResources().getDisplayMetrics().widthPixels-dp(76)-dp(42))/4;
        int height=Math.min(dp(238),Math.max(dp(140),getResources().getDisplayMetrics().heightPixels-dp(318)));
        View card=MoaiArcadeUi.gameCard(this,title,system,MoaiGamePresentation.artwork(original),available,width,height,()->{
            if(working){message("Hay una operación en curso");return;}
            if(file!=null)selectedPath=file.getAbsolutePath();action.run();
        });
        card.setOnFocusChangeListener((v,focus)->{MoaiArcadeUi.focus(v,focus);if(focus&&file!=null)selectedPath=file.getAbsolutePath();});
        return card;
    }
    private void cards(List<View> cards,List<File> files) {
        View preferred=null;
        for(int start=0;start<cards.size();start+=4) {
            LinearLayout row=new LinearLayout(this);row.setClipChildren(false);row.setClipToPadding(false);
            for(int column=0;column<4;column++) {
                int index=start+column;View card=index<cards.size()?cards.get(index):new Space(this);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(column<3)lp.rightMargin=dp(12);row.addView(card,lp);
                if(index<cards.size()) {
                    if(start==0)card.setNextFocusUpId(activeTabId);
                    if(column>0)card.setNextFocusLeftId(cards.get(index-1).getId());
                    if(column<3&&index+1<cards.size())card.setNextFocusRightId(cards.get(index+1).getId());
                    if(index>=4)card.setNextFocusUpId(cards.get(index-4).getId());
                    if(index+4<cards.size())card.setNextFocusDownId(cards.get(index+4).getId());
                    File file=files.get(index);if(file!=null&&file.getAbsolutePath().equals(selectedPath))preferred=card;
                }
            }
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=dp(14);body.addView(row,rp);
        }
        if(preferred==null&&!cards.isEmpty())preferred=cards.get(0);
        if(preferred!=null)preferred.requestFocus();
    }
    private void showLibrary() {
        int token=generation;
        new Thread(()->{
            try {List<MoaiFlycastLibrary.Game> games=MoaiFlycastLibrary.installed(this);
                ui(token,()->{
                    status.setText(games.size()+" juegos"+(installed()?"":" · Instalá el motor desde Núcleo"));
                    if(games.isEmpty())text(body,"Buscá juegos en el dispositivo o descargalos desde el catálogo GitHub.",19);
                    List<View> cards=new ArrayList<>();List<File> files=new ArrayList<>();
                    for(MoaiFlycastLibrary.Game game:games) {
                        cards.add(gameCard(game.title,MoaiGamePresentation.platform(game.file,game.system),game.file,true,()->launch(game.file)));files.add(game.file);
                    }
                    cards(cards,files);
                });
            }catch(Exception e){ui(token,()->message(e.getMessage()));}
        },"MOAI-Library").start();
    }
    private void showCatalog(boolean refresh) {
        body.removeAllViews();
        status.setText("Leyendo catálogo...");int token=generation;
        new Thread(()->{
            try {JSONArray games=MoaiFlycastLibrary.catalog(this,refresh).getJSONArray("games");
                List<JSONObject> entries=new ArrayList<>();List<File> downloads=new ArrayList<>();
                for(int i=0;i<games.length();i++) {JSONObject g=games.getJSONObject(i);entries.add(g);downloads.add(MoaiFlycastLibrary.downloaded(this,g));}
                ui(token,()->{
                    // A refresh replaces the list instead of appending duplicates.
                    body.removeAllViews();
                    status.setText(entries.size()+" juegos en GitHub");
                    if(entries.isEmpty())text(body,"El catálogo todavía no tiene juegos publicados. Los que subamos aparecerán al actualizar.",19);
                    List<View> cards=new ArrayList<>();List<File> files=new ArrayList<>();
                    for(int i=0;i<entries.size();i++) {
                        JSONObject game=entries.get(i);File local=downloads.get(i);
                        String label=game.optString("title",game.optString("id"));
                        cards.add(gameCard(label,game.optString("system","Dreamcast"),local,local!=null,()->{if(local!=null)launch(local);else confirmDownload(game);}));files.add(local);
                    }
                    cards(cards,files);
                });
            }catch(Exception e){ui(token,()->status.setText("No se pudo leer el catálogo: "+e.getMessage()));}
        },"MOAI-Catalog").start();
    }
    private void confirmDownload(JSONObject game) {
        new AlertDialog.Builder(this).setTitle(game.optString("title"))
            .setMessage("Descargar este juego desde el catálogo GitHub de MOAI?")
            .setPositiveButton("Descargar",(d,w)->runTask(()->{
                MoaiFlycastLibrary.download(this,game,this::progress);return "Descarga verificada. El juego ya está en Mis juegos.";
            })).setNegativeButton("Cancelar",null).show();
    }
    private boolean filesAllowed() {
        return Build.VERSION.SDK_INT>=30?Environment.isExternalStorageManager():checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED;
    }
    private void showSearch() {
        text(body,"Los juegos descargados desde MOAI aparecen automáticamente. Para juegos existentes, elegí una carpeta o buscá en el almacenamiento interno y USB accesibles.",18);
        if(!filesAllowed())button("Permitir acceso a juegos del dispositivo",this::requestFiles);
        button("Elegir carpeta para buscar juegos",()->{if(!filesAllowed()){requestFiles();return;}chooseStorage();});
        button("Buscar en el dispositivo y USB",()->{if(!filesAllowed()){requestFiles();return;}scan(MoaiFlycastLibrary.storageRoots(this));});
        button("Reescanear última carpeta",()->{
            String last=getPreferences(0).getString("folder","");
            if(last.isEmpty()){chooseStorage();return;}if(!filesAllowed()){requestFiles();return;}scan(Collections.singletonList(new File(last)));
        });
    }
    private void chooseStorage() {
        List<File> roots=MoaiFlycastLibrary.storageRoots(this);String[] names=new String[roots.size()];
        for(int i=0;i<roots.size();i++)names[i]=roots.get(i).getAbsolutePath();
        new AlertDialog.Builder(this).setTitle("Almacenamiento").setItems(names,(d,n)->browse(roots.get(n),roots.get(n))).setNegativeButton("Cancelar",null).show();
    }
    private void browse(File current,File boundary) {
        File[] dirs=current.listFiles(f->f.isDirectory()&&!f.getName().startsWith(".")&&!f.getName().equals("Android"));
        if(dirs==null){message("Android no permite leer esta carpeta");return;}
        Arrays.sort(dirs,Comparator.comparing(File::getName,String.CASE_INSENSITIVE_ORDER));
        List<File> choices=new ArrayList<>();List<String> names=new ArrayList<>();
        names.add("Buscar juegos en esta carpeta");choices.add(current);
        if(!current.equals(boundary)){names.add("Subir una carpeta");choices.add(current.getParentFile());}
        for(File dir:dirs){names.add("Carpeta: "+dir.getName());choices.add(dir);}
        new AlertDialog.Builder(this).setTitle(current.getAbsolutePath()).setItems(names.toArray(new String[0]),(d,n)->{
            if(n==0){getPreferences(0).edit().putString("folder",current.getAbsolutePath()).apply();scan(Collections.singletonList(current));}
            else browse(choices.get(n),boundary);
        }).setNegativeButton("Cancelar",null).show();
    }
    private void scan(List<File> roots) {runTask(()->MoaiFlycastLibrary.scan(this,roots,this::progress)+" juegos encontrados. Entrá en Mis juegos para jugar.");}
    private void requestFiles() {
        if(Build.VERSION.SDK_INT<30){requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},100);return;}
        try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName())));}
        catch(RuntimeException error){try{startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));}catch(RuntimeException e){message("Activá el permiso de archivos desde Ajustes de Android.");}}
    }
    private void showCore() {
        String mode=com.flycast.emulator.MoaiFlycastPreferences.selectedMode(this);
        String active=com.flycast.emulator.MoaiFlycastPreferences.activeMode(this);
        text(body,"Motor gráfico: "+(mode.equals("auto")?"Automático":mode.equals("vulkan")?"Vulkan":"OpenGL ES"),21);
        text(body,"Al iniciar se utilizará "+(active.equals("vulkan")?"Vulkan":"OpenGL ES")+
             " · el cambio se aplica al abrir el siguiente juego.",16);
        button("Elegir motor gráfico",()->new AlertDialog.Builder(this)
             .setTitle("Flycast · Motor gráfico")
             .setSingleChoiceItems(new String[]{"Automático (recomendado)","Vulkan","OpenGL ES"},
                  mode.equals("auto")?0:mode.equals("vulkan")?1:2,(dialog,which)->{
                  String next=which==0?"auto":which==1?"vulkan":"opengl";
                  com.flycast.emulator.MoaiFlycastPreferences.setMode(this,next);
                  dialog.dismiss();
                  render();
             }).setNegativeButton("Cancelar",null).show());
        if(!installed()) {
            text(body,"Descarga opcional de GitHub · 39,5 MB. Se conserva al actualizar MOAI GAMER.",18);
            button("Descargar núcleo Flycast",()->runTask(()->MoaiFlycastCoreInstaller.install(this,this::progress)));
        } else {
            text(body,"Núcleo guardado en este dispositivo. No requiere otra descarga al actualizar.",18);
            button("Verificar o reparar núcleo",()->runTask(()->MoaiFlycastCoreInstaller.install(this,this::progress)));
            button("Eliminar núcleo",()->new AlertDialog.Builder(this).setTitle("¿Eliminar el núcleo Flycast?")
                    .setMessage("Se conservan juegos y partidas. Para volver a jugar necesitarás descargar el núcleo.")
                    .setPositiveButton("Eliminar",(d,w)->runTask(()->MoaiFlycastCoreInstaller.uninstall(this))).setNegativeButton("Cancelar",null).show());
        }
    }
    private void launch(File game) {
        if(!installed()){
            new AlertDialog.Builder(this).setTitle("Descargar Flycast")
                .setMessage("Se necesitan 39,5 MB de GitHub para jugar. El núcleo quedará guardado para las próximas actualizaciones.")
                .setPositiveButton("Descargar y jugar",(dialog,which)->{
                    if(working)return;
                    working=true;
                    new Thread(()->{
                        try {
                            MoaiFlycastCoreInstaller.install(this,this::progress);
                            runOnUiThread(()->{working=false;if(!isFinishing()&&!isDestroyed())launch(game);});
                        } catch(Exception e) {
                            runOnUiThread(()->{working=false;if(!isFinishing()&&!isDestroyed())launchError(e);});
                        }
                    },"Flycast-download").start();
                }).setNegativeButton("Cancelar",null).show();
            return;
        }
        if(!game.isFile()){message("No se encuentra el archivo del juego. Volvé a buscarlo.");return;}
        if(working)return;
        working=true;status.setText("Preparando juego y BIOS…");
        new Thread(()->{
            try {
                File fallback=getExternalFilesDir(null);if(fallback==null)fallback=getFilesDir();
                String home=android.preference.PreferenceManager.getDefaultSharedPreferences(this)
                    .getString(com.flycast.emulator.config.Config.pref_home,"");
                File homeDir=home.isEmpty()?fallback:new File(home);
                if(home.contains("://"))throw new IOException("La carpeta de datos de Flycast debe ser una carpeta local de MOAI");
                MoaiFlycastBios.prepare(game,new File(homeDir,"data"));
                String path=game.getCanonicalPath();
                runOnUiThread(()->{
                    working=false;if(isFinishing()||isDestroyed())return;
                    try {
                        MoaiFlycastRuntime.load(this);
                        // Internal Activity: pass the real path unchanged. Native storage can
                        // resolve sibling BIOS/parent ROMs/CHDs, including USB and spaces.
                        Intent intent=new Intent(this,NativeGLActivity.class)
                            .setAction(Intent.ACTION_VIEW).setDataAndType(Uri.parse(path),"application/octet-stream");
                        intent.putExtra("moai_direct_game",true);startActivity(intent);
                    }catch(UnsatisfiedLinkError|RuntimeException e){launchError(e);}
                });
            }catch(IOException|RuntimeException e){runOnUiThread(()->{working=false;if(!isFinishing()&&!isDestroyed())launchError(e);});}
        },"MOAI-Prepare-Game").start();
    }
    private void launchError(Throwable e) {
        new AlertDialog.Builder(this).setTitle("No se pudo iniciar el juego")
            .setMessage(e.getMessage()).setPositiveButton("Volver",null).show();
    }

    private interface Task {String run() throws Exception;}
    private void runTask(Task task) {
        if(working||MoaiFlycastLibrary.isDownloading()){message("Hay una operación en curso");return;}
        working=true;int token=generation;status.setText("Preparando...");
        new Thread(()->{String result;try{result=task.run();}catch(Exception e){result=e.getMessage();}final String text=result;
            runOnUiThread(()->{working=false;if(isFinishing()||isDestroyed())return;if(token==generation){status.setText(text);new AlertDialog.Builder(this).setTitle("MOAI Flycast").setMessage(text).setPositiveButton("Aceptar",(d,w)->{page="Mis juegos";render();}).show();}});
        },"MOAI-Flycast-Task").start();
    }
    private void progress(String text) {runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()&&status!=null)status.setText(text);});}
    private void ui(int token,Runnable action) {runOnUiThread(()->{if(token==generation&&!isFinishing()&&!isDestroyed())action.run();});}
    @Override public void onBackPressed() {
        if(working){if(MoaiFlycastLibrary.isDownloading())new AlertDialog.Builder(this).setTitle("Cancelar descarga?").setPositiveButton("Cancelar descarga",(d,w)->MoaiFlycastLibrary.cancel()).setNegativeButton("Continuar",null).show();else message("La búsqueda sigue en curso");return;}
        finish();
    }
    private TextView text(LinearLayout parent,String value,int size){TextView v=MoaiArcadeUi.text(this,value,size,MoaiArcadeUi.WHITE);v.setPadding(0,dp(6),0,dp(8));parent.addView(v);return v;}
    private Button control(String label){return MoaiArcadeUi.button(this,label);}
    private void button(String label,Runnable action){Button b=control(label);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.topMargin=dp(9);body.addView(b,p);b.setOnClickListener(v->{if(working){message("Hay una operación en curso");return;}action.run();});}
    private int dp(int n){return MoaiArcadeUi.u(this,n);}
    private void message(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
}
