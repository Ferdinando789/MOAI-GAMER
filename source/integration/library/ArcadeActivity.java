package com.infomak.moailite;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

/** Native TV frontend; existing ArcadeStore owns ROMs, downloads, core and saves. */
public final class ArcadeActivity extends Activity implements ArcadeStore.Listener {
    private ArcadeStore store;
    private String page="Mis juegos",selected="",signature="",sharedNotice="";
    private LinearLayout root,body;
    private TextView status;
    private FrameLayout content;
    private GridView gameGrid;
    private int tabId,generation;
    private boolean active,sharedLoading,sharedLoaded;
    private List<ArcadeStore.Game> shared=Collections.emptyList();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> pending;
    @Override protected void onCreate(Bundle saved) {
        Appearance.theme(this);super.onCreate(saved);ScreenCalibration.fullscreen(this);
        if(saved!=null){page=saved.getString("page","Mis juegos");selected=saved.getString("selected","");}
        store=ArcadeStore.get(this);render();
    }
    @Override protected void onResume(){super.onResume();active=true;store.attach(this);store.load(false);if(page.equals("Catálogo GitHub")&&!sharedLoaded)loadShared(false);}
    @Override protected void onPause(){active=false;store.detach(this);super.onPause();}
    @Override protected void onDestroy(){generation++;if(pending!=null)pending.cancel(true);worker.shutdownNow();store.detach(this);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle b){b.putString("page",page);b.putString("selected",selected);super.onSaveInstanceState(b);}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)ScreenCalibration.fullscreen(this);}
    private int u(int n){return MoaiArcadeUi.u(this,n);}
    private List<ArcadeStore.Game> entries(){return page.equals("Mis juegos")?store.installed():page.equals("Catálogo GitHub")?shared:store.games();}
    private String signature(){Set<String> installed=new HashSet<>();for(ArcadeStore.Game g:store.installed())installed.add(g.filename);StringBuilder b=new StringBuilder(page).append(store.engine()).append(store.busy()).append(sharedLoading);for(ArcadeStore.Game g:entries())b.append('|').append(g.filename).append(installed.contains(g.filename));return b.toString();}
    @Override public void changed(){if(isFinishing()||isDestroyed())return;String next=signature();if(!next.equals(signature))render();else updateStatus();}
    private void updateStatus(){
        if(status==null)return;
        if(store.busy())status.setText(store.status()+(store.percent()>=0?" · "+store.percent()+"%":""));
        else if(page.equals("Motor"))status.setText(store.status());
        else if(page.equals("Catálogo GitHub")&&sharedLoading)status.setText("Leyendo catálogo GitHub…");
        else if(page.equals("Catálogo GitHub")&&!sharedNotice.isEmpty())status.setText(sharedNotice);
        else status.setText(entries().size()+(page.equals("Mis juegos")?" juegos instalados":" juegos disponibles")+(!store.engine()?" · Instalá el motor desde Motor":""));
    }
    private void selectPage(String label){page=label;signature="";render();if(label.equals("Catálogo GitHub")&&!sharedLoaded)loadShared(false);}
    private void render(){
        if(isFinishing()||isDestroyed())return;
        gameGrid=null;
        root=MoaiArcadeUi.screen(this);root.addView(MoaiArcadeUi.brand(this,"FINALBURN NEO",store.engine()?"●  Motor instalado":null));
        TextView breadcrumb=MoaiArcadeUi.text(this,"ARCADE  /  FINALBURN NEO",10,MoaiArcadeUi.MUTED);root.addView(breadcrumb);
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(MoaiArcadeUi.text(this,page,30,MoaiArcadeUi.WHITE),new LinearLayout.LayoutParams(0,u(38),1));
        if(!page.equals("Motor")){
            Button refresh=MoaiArcadeUi.button(this,"↻ Actualizar");refresh.setOnClickListener(v->refresh());heading.addView(refresh,new LinearLayout.LayoutParams(u(125),u(34)));
            if(page.equals("Catálogo de juegos")){Button options=MoaiArcadeUi.button(this,"Opciones");options.setOnClickListener(v->options());LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(u(100),u(34));op.leftMargin=u(8);heading.addView(options,op);}
        }
        root.addView(heading);
        LinearLayout tabs=new LinearLayout(this);
        for(String label:new String[]{"Mis juegos","Catálogo de juegos","Catálogo GitHub","Motor"}){
            Button b=MoaiArcadeUi.tab(this,label,label.equals(page));b.setOnClickListener(v->selectPage(label));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,u(38));lp.rightMargin=u(12);tabs.addView(b,lp);
            if(label.equals(page)){tabId=b.getId();b.requestFocus();}
        }
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.topMargin=u(8);root.addView(tabs,tp);
        status=MoaiArcadeUi.text(this,"",13,MoaiArcadeUi.MUTED);status.setPadding(0,u(7),0,u(7));root.addView(status);
        content=new FrameLayout(this);content.setClipChildren(false);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        ScrollView scroll=new ScrollView(this);scroll.setPadding(u(5),u(5),u(5),u(5));scroll.setClipToPadding(false);scroll.setClipChildren(false);scroll.setVerticalScrollBarEnabled(false);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setClipChildren(false);scroll.addView(body);content.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        if(page.equals("Motor"))motor();else grid(entries());
        LinearLayout footer=new LinearLayout(this);footer.setGravity(Gravity.CENTER_VERTICAL);
        Button back=MoaiArcadeUi.button(this,"‹ Volver a ARCADE");back.setOnClickListener(v->onBackPressed());footer.addView(back,new LinearLayout.LayoutParams(u(190),u(36)));
        TextView hint=MoaiArcadeUi.text(this,"OK  Elegir     Mantener OK  Opciones",12,MoaiArcadeUi.MUTED);hint.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);footer.addView(hint,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,u(36));fp.topMargin=u(9);root.addView(footer,fp);root.setClipChildren(false);
        signature=signature();updateStatus();setContentView(root);
        if(!page.equals("Motor")&&gameGrid!=null)gameGrid.requestFocus();
    }
    private void grid(List<ArcadeStore.Game> games){
        if(games.isEmpty()){
            info(page.equals("Mis juegos")?"Todavía no instalaste juegos. Elegí un catálogo para empezar.":sharedLoading?"Cargando catálogo…":"No hay juegos para mostrar. Podés actualizar el catálogo.");
            if(page.equals("Mis juegos"))button("Explorar catálogo de juegos",()->selectPage("Catálogo de juegos"));return;
        }
        gameGrid=new GridView(this);gameGrid.setId(View.generateViewId());gameGrid.setNumColumns(4);gameGrid.setHorizontalSpacing(u(12));gameGrid.setVerticalSpacing(u(14));gameGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        gameGrid.setPadding(u(5),u(5),u(5),u(5));gameGrid.setClipToPadding(false);gameGrid.setClipChildren(false);gameGrid.setVerticalScrollBarEnabled(false);gameGrid.setSelector(android.R.color.transparent);gameGrid.setNextFocusUpId(tabId);
        final int height=Math.min(u(238),Math.max(u(140),getResources().getDisplayMetrics().heightPixels-u(318)));
        gameGrid.setAdapter(new BaseAdapter(){
            public int getCount(){return games.size();}public ArcadeStore.Game getItem(int i){return games.get(i);}public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                ArcadeStore.Game game=games.get(i);String title=MoaiGamePresentation.fbTitle(game.name,game.filename);
                View card=MoaiArcadeUi.gameCard(ArcadeActivity.this,title,game.system,MoaiGamePresentation.fbArtwork(game.name,game.filename),installed(game),0,height,()->{});
                card.setFocusable(false);card.setClickable(false);card.setOnFocusChangeListener(null);
                boolean focus=gameGrid.hasFocus()&&gameGrid.getSelectedItemPosition()==i;MoaiArcadeUi.focus(card,focus);card.setSelected(focus);return card;
            }
        });
        gameGrid.setOnItemClickListener((p,v,i,id)->choose(games.get(i)));
        gameGrid.setOnItemLongClickListener((p,v,i,id)->{detailsMenu(games.get(i));return true;});
        gameGrid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int i,long id){if(i>=0&&i<games.size())selected=games.get(i).filename;highlight();}
            public void onNothingSelected(AdapterView<?> p){highlight();}
        });
        gameGrid.setOnFocusChangeListener((v,f)->highlight());
        content.removeAllViews();content.addView(gameGrid,new FrameLayout.LayoutParams(-1,-1));
        for(int i=0;i<games.size();i++)if(games.get(i).filename.equals(selected)){gameGrid.setSelection(i);break;}
    }
    private void highlight(){if(gameGrid==null)return;for(int i=0;i<gameGrid.getChildCount();i++){View child=gameGrid.getChildAt(i);boolean focus=gameGrid.hasFocus()&&gameGrid.getFirstVisiblePosition()+i==gameGrid.getSelectedItemPosition();child.setSelected(focus);MoaiArcadeUi.focus(child,focus);}}
    private void refresh(){if(store.busy())return;if(page.equals("Catálogo GitHub"))loadShared(true);else if(page.equals("Catálogo de juegos"))store.refresh(store.catalogUrl());else store.load(false);}
    private void loadShared(boolean online){
        if(pending!=null)pending.cancel(true);final int request=++generation;sharedLoading=true;sharedNotice="";render();
        pending=worker.submit(()->{
            try{List<ArcadeStore.Game> cached;try{cached=SharedArcadeCatalog.cached(this);}catch(Exception e){cached=Collections.emptyList();}
                List<ArcadeStore.Game> result=online||cached.isEmpty()?SharedArcadeCatalog.refresh(this):cached;
                runOnUiThread(()->{if(request!=generation||isDestroyed())return;shared=result;sharedLoaded=true;sharedLoading=false;if(active)render();});
            }catch(Exception e){if(Thread.currentThread().isInterrupted())return;runOnUiThread(()->{if(request!=generation||isDestroyed())return;sharedLoading=false;sharedNotice="No se pudo actualizar GitHub. Los juegos instalados siguen disponibles.";if(active)render();});}
        });
    }
    private boolean installed(ArcadeStore.Game game){for(ArcadeStore.Game g:store.installed())if(g.filename.equals(game.filename))return true;return false;}
    private void choose(ArcadeStore.Game game){
        if(store.busy()){Toast.makeText(this,"Esperá a que termine la operación",Toast.LENGTH_SHORT).show();return;}
        if(!store.engine()){selectPage("Motor");return;}
        selected=game.filename;
        if(installed(game)){startActivity(new Intent(this,ArcadeGameActivity.class).putExtra("filename",game.filename).putExtra("name",game.name));return;}
        new AlertDialog.Builder(this).setTitle(MoaiGamePresentation.fbTitle(game.name,game.filename)).setMessage(game.system+" · "+String.format(Locale.ROOT,"%.1f MB",game.size/1048576.0)+"\n\n"+game.description)
            .setPositiveButton("Instalar",(d,w)->store.install(game)).setNegativeButton("Cancelar",null).show();
    }
    private void detailsMenu(ArcadeStore.Game game){
        if(store.busy())return;
        if(!installed(game)){choose(game);return;}
        new AlertDialog.Builder(this).setTitle(game.name).setItems(new String[]{"Jugar","Información","Eliminar juego"},(d,n)->{
            if(n==0)choose(game);else if(n==1)new AlertDialog.Builder(this).setTitle(game.name).setMessage(game.system+"\n"+game.filename+"\n\n"+game.description).setPositiveButton("Cerrar",null).show();
            else new AlertDialog.Builder(this).setTitle("¿Eliminar "+game.name+"?").setMessage("Se eliminará el archivo de esta ROM.").setPositiveButton("Eliminar",(x,y)->store.remove(game)).setNegativeButton("Cancelar",null).show();
        }).setNegativeButton("Cerrar",null).show();
    }
    private void motor(){
        info("FinalBurn Neo · Arcade clásico");
        info(store.engine()?"El motor está instalado. Tus juegos están listos para abrir.":"Instalá el motor una sola vez. Después elegí qué juegos descargar.");
        info("Descarga aproximada: "+("armeabi-v7a".equals(ArcadeStore.abi())?"49":"69")+" MB");
        if(store.busy())button("Cancelar descarga",()->store.cancel());
        else if(!store.engine())button("Descargar motor Arcade",()->store.installEngine());
        else button("Desinstalar motor",()->new AlertDialog.Builder(this).setTitle("¿Desinstalar el motor?").setMessage("Tus juegos y partidas se conservan.").setPositiveButton("Desinstalar",(d,w)->store.uninstallEngine()).setNegativeButton("Cancelar",null).show());
        button("Importar una ROM ZIP",()->importRom());
        if(!ArcadeStore.supported())info("Este dispositivo necesita Android 8 o posterior y una arquitectura compatible.");
    }
    private void importRom(){if(store.busy())return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");try{startActivityForResult(i,80);}catch(ActivityNotFoundException e){Toast.makeText(this,"No hay explorador de archivos instalado",Toast.LENGTH_LONG).show();}}
    private void options(){if(store.busy())return;new AlertDialog.Builder(this).setTitle("Catálogo de juegos").setItems(new String[]{"Importar ROM ZIP","Cambiar URL del catálogo"},(d,n)->{
        if(n==0)importRom();else{EditText url=new EditText(this);url.setSingleLine();url.setText(store.catalogUrl());new AlertDialog.Builder(this).setTitle("URL del catálogo").setView(url).setPositiveButton("Cargar",(x,y)->store.refresh(url.getText().toString().trim())).setNegativeButton("Cancelar",null).show();}
    }).setNegativeButton("Cerrar",null).show();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==80&&result==RESULT_OK&&data!=null&&data.getData()!=null)store.importRom(data.getData());}
    private void info(String value){TextView t=MoaiArcadeUi.text(this,value,18,MoaiArcadeUi.WHITE);t.setPadding(0,u(8),0,u(8));body.addView(t);}
    private void button(String label,Runnable action){Button b=MoaiArcadeUi.button(this,label);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,u(46));lp.topMargin=u(8);body.addView(b,lp);b.setOnClickListener(v->action.run());}
    @Override public void onBackPressed(){finish();}
}
