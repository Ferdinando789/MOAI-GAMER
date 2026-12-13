package com.infomak.moailite;

import android.app.*;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Native, recycled catalogue and optional installation; no emulator is loaded by this screen. */
public final class ArcadeActivity extends Activity implements ArcadeStore.Listener {
    private ArcadeStore store;
    private Button engine,catalog;
    private ProgressBar progress;
    private TextView status,catalogStatus;
    private GameAdapter available,installed;
    private boolean showingCatalog;
    @Override protected void onCreate(Bundle state){
        Appearance.theme(this);super.onCreate(state);ScreenCalibration.fullscreen(this);setContentView(R.layout.activity_arcade);
        View root=findViewById(R.id.arcadeRoot);ScreenCalibration.apply(this,root);root.setBackgroundColor(Appearance.background(this));Appearance.texts(root,Appearance.text(this));Typography.apply(root);
        engine=findViewById(R.id.downloadEngine);catalog=findViewById(R.id.openCatalog);progress=findViewById(R.id.arcadeProgress);status=findViewById(R.id.arcadeStatus);catalogStatus=findViewById(R.id.catalogStatus);
        for(int id:new int[]{R.id.engineCard,R.id.installedCard})findViewById(id).setBackground(Appearance.shape(this,Appearance.surface(this),Appearance.surface(this)));
        for(int id:new int[]{R.id.homeButton,R.id.countriesButton,R.id.favoritesButton,R.id.arcadeButton})Appearance.tab((TextView)findViewById(id));findViewById(R.id.arcadeButton).setSelected(true);
        for(int id:new int[]{R.id.homeButton,R.id.countriesButton,R.id.favoritesButton,R.id.menuButton,R.id.arcadeButton})findViewById(id).setNextFocusDownId(R.id.downloadEngine);
        for(int id:new int[]{R.id.downloadEngine,R.id.openCatalog,R.id.menuButton,R.id.searchButton,R.id.backArcade,R.id.refreshGames,R.id.arcadeOptions,R.id.sharedCatalog})Appearance.arcadeControl((TextView)findViewById(id));
        findViewById(R.id.homeButton).setOnClickListener(v->returnToTv("home"));findViewById(R.id.countriesButton).setOnClickListener(v->returnToTv("countries"));findViewById(R.id.favoritesButton).setOnClickListener(v->returnToTv("favorites"));
        findViewById(R.id.arcadeButton).setOnClickListener(v->{showCatalog(false);engine.requestFocus();});
        findViewById(R.id.menuButton).setOnClickListener(v->startActivityForResult(new Intent(this,AppearanceActivity.class),42));
        findViewById(R.id.searchButton).setVisibility(View.GONE);
        if(getResources().getConfiguration().screenHeightDp<=540){
            LinearLayout card=findViewById(R.id.engineCard);card.setPadding(dp(14),dp(14),dp(14),dp(14));
            for(int index=0;index<card.getChildCount();index++){View child=card.getChildAt(index);LinearLayout.LayoutParams params=(LinearLayout.LayoutParams)child.getLayoutParams();params.topMargin=Math.min(params.topMargin,dp(4));if(child==engine)params.height=dp(48);if(child==catalog)params.height=dp(44);child.setLayoutParams(params);if(child instanceof TextView&&((TextView)child).getTextSize()/getResources().getDisplayMetrics().scaledDensity>24)((TextView)child).setTextSize(24);}
            status.setMinHeight(dp(28));
        }
        store=ArcadeStore.get(this);available=new GameAdapter();installed=new GameAdapter();
        ListView list=findViewById(R.id.catalogGames);list.setAdapter(available);list.setOnItemClickListener((p,v,pos,id)->choose(available.getItem(pos)));list.setOnItemLongClickListener((p,v,pos,id)->{details(available.getItem(pos));return true;});
        ListView mine=findViewById(R.id.installedGames);mine.setAdapter(installed);watchFocus(list);watchFocus(mine);mine.setEmptyView(findViewById(R.id.noGames));mine.setOnItemClickListener((p,v,pos,id)->choose(installed.getItem(pos)));mine.setOnItemLongClickListener((p,v,pos,id)->{details(installed.getItem(pos));return true;});
        engine.setOnClickListener(v->{if(store.busy()){store.cancel();return;}if(store.engine())new AlertDialog.Builder(this).setTitle("Motor Arcade instalado").setMessage("¿Eliminar el motor? Tus juegos se conservan.").setPositiveButton("Eliminar motor",(d,w)->store.uninstallEngine()).setNegativeButton("Conservar",null).show();else store.installEngine();});
        findViewById(R.id.sharedCatalog).setOnClickListener(v->startActivity(new Intent(this,SharedArcadeActivity.class)));
        catalog.setOnClickListener(v->showCatalog(true));findViewById(R.id.backArcade).setOnClickListener(v->showCatalog(false));findViewById(R.id.refreshGames).setOnClickListener(v->store.refresh(store.catalogUrl()));findViewById(R.id.arcadeOptions).setOnClickListener(v->options());
        if(state!=null)showCatalog(state.getBoolean("catalog",false));store.attach(this);store.load(false);engine.requestFocus();
    }
    private void watchFocus(ListView list){
        list.setOnFocusChangeListener((view,focus)->refreshFocus(list));
        list.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View view,int position,long id){refreshFocus(list);}public void onNothingSelected(AdapterView<?> p){refreshFocus(list);}});
    }
    private void refreshFocus(ListView list){for(int i=0;i<list.getChildCount();i++)list.getChildAt(i).setActivated(list.hasFocus()&&list.getFirstVisiblePosition()+i==list.getSelectedItemPosition());}
    private void returnToTv(String tab){setResult(RESULT_OK,new Intent().putExtra("tab",tab));finish();}
    private void showCatalog(boolean value){showingCatalog=value;findViewById(R.id.arcadeDashboard).setVisibility(value?View.GONE:View.VISIBLE);findViewById(R.id.catalogPanel).setVisibility(value?View.VISIBLE:View.GONE);((TextView)findViewById(R.id.arcadeTitle)).setText(value?"Catálogo de juegos":"ARCADE");if(value)findViewById(R.id.catalogGames).requestFocus();else engine.requestFocus();}
    @Override public void changed(){
        if(isDestroyed())return;boolean busy=store.busy();int pct=store.percent();
        status.setText(store.status()+(busy&&pct>=0?" · "+pct+"%":""));catalogStatus.setText(status.getText());engine.setText(busy?"Cancelar descarga":store.engine()?"Motor instalado · Administrar":"Descargar motor Arcade");engine.setEnabled(ArcadeStore.supported());
        progress.setVisibility(busy?View.VISIBLE:View.GONE);progress.setIndeterminate(pct<0);if(pct>=0)progress.setProgress(pct);
        catalog.setEnabled(store.engine());((TextView)findViewById(R.id.catalogHint)).setText(store.engine()?"Instalá solamente los que quieras":"Disponible al instalar el motor");
        ((TextView)findViewById(R.id.engineSize)).setText("Descarga aproximada: "+("armeabi-v7a".equals(ArcadeStore.abi())?"49":"69")+" MB");
        if(!ArcadeStore.supported())status.setText("Arcade necesita Android 8 o posterior y una arquitectura compatible");
        available.setItems(store.games());installed.setItems(store.installed());
        findViewById(R.id.refreshGames).setEnabled(!busy);findViewById(R.id.arcadeOptions).setEnabled(!busy);
    }
    private boolean installed(ArcadeStore.Game g){for(ArcadeStore.Game item:store.installed())if(item.filename.equals(g.filename))return true;return false;}
    private void choose(ArcadeStore.Game game){
        if(store.busy()){Toast.makeText(this,"Esperá a que termine la descarga",Toast.LENGTH_SHORT).show();return;}
        if(!store.engine()){Toast.makeText(this,"Primero descargá el motor Arcade",Toast.LENGTH_LONG).show();return;}
        if(installed(game))new AlertDialog.Builder(this).setTitle(game.name).setItems(new String[]{"Jugar","Eliminar juego","Información"},(d,w)->{if(w==0)startActivity(new Intent(this,ArcadeGameActivity.class).putExtra("filename",game.filename).putExtra("name",game.name));else if(w==1)new AlertDialog.Builder(this).setTitle("¿Eliminar "+game.name+"?").setMessage("Se liberará el espacio de esta ROM.").setPositiveButton("Eliminar",(x,y)->store.remove(game)).setNegativeButton("Cancelar",null).show();else details(game);}).setNegativeButton("Cerrar",null).show();
        else new AlertDialog.Builder(this).setTitle(game.name).setMessage(game.system+" · "+String.format(Locale.ROOT,"%.1f MB",game.size/1048576.0)+"\n\n"+game.description).setPositiveButton("Instalar",(d,w)->store.install(game)).setNegativeButton("Cancelar",null).show();
    }
    private void details(ArcadeStore.Game g){new AlertDialog.Builder(this).setTitle(g.name).setMessage(g.system+"\n"+g.filename+"\n\n"+g.description).setPositiveButton("Cerrar",null).show();}
    private void options(){new AlertDialog.Builder(this).setTitle("Catálogo de juegos").setItems(new String[]{"Importar una ROM ZIP","Cambiar URL del catálogo"},(d,w)->{if(w==0){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");try{startActivityForResult(i,80);}catch(android.content.ActivityNotFoundException e){Toast.makeText(this,"No hay explorador de archivos instalado",Toast.LENGTH_LONG).show();}}else{EditText url=new EditText(this);url.setSingleLine();url.setText(store.catalogUrl());new AlertDialog.Builder(this).setTitle("URL del catálogo (manifest.json)").setView(url).setPositiveButton("Cargar",(x,y)->store.refresh(url.getText().toString().trim())).setNegativeButton("Cancelar",null).show();}}).setNegativeButton("Cerrar",null).show();}
    @Override protected void onActivityResult(int r,int result,Intent data){super.onActivityResult(r,result,data);if(r==42){recreate();return;}if(r==80&&result==RESULT_OK&&data!=null&&data.getData()!=null){store.importRom(data.getData());}}
    @Override protected void onSaveInstanceState(Bundle b){b.putBoolean("catalog",showingCatalog);super.onSaveInstanceState(b);}
    @Override protected void onResume(){super.onResume();if(store!=null){HeaderLayout.apply(this);store.attach(this);}}
    @Override protected void onPause(){if(store!=null)store.detach(this);super.onPause();}
    @Override protected void onDestroy(){if(store!=null)store.detach(this);super.onDestroy();}
    @Override public void onBackPressed(){if(showingCatalog)showCatalog(false);else super.onBackPressed();}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)ScreenCalibration.fullscreen(this);}
    final class GameAdapter extends BaseAdapter {
        private List<ArcadeStore.Game> items=Collections.emptyList();
        void setItems(List<ArcadeStore.Game> value){if(items==value)return;items=value;notifyDataSetChanged();}
        public int getCount(){return items.size();}public ArcadeStore.Game getItem(int p){return items.get(p);}public long getItemId(int p){return p;}
        public View getView(int p,View recycled,ViewGroup parent){TextView row=recycled instanceof TextView?(TextView)recycled:new TextView(ArcadeActivity.this);ArcadeStore.Game g=getItem(p);row.setText(g.name+"\n"+g.system+" · "+(installed(g)?"Instalado · OK para jugar":String.format(Locale.ROOT,"%.1f MB · OK para instalar",g.size/1048576.0)));row.setTextSize(16);row.setPadding(dp(14),dp(10),dp(14),dp(10));row.setMinHeight(dp(68));row.setMaxLines(3);row.setEllipsize(android.text.TextUtils.TruncateAt.END);Appearance.arcadeRow(row,parent.hasFocus()&&((ListView)parent).getSelectedItemPosition()==p);return row;}
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}
