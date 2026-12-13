package com.infomak.moailite;

import android.app.*;
import android.content.Intent;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

/** Recycled TV catalogue: no login, no WebView, no ROM or core loaded on this screen. */
public final class SharedArcadeActivity extends Activity implements ArcadeStore.Listener {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private Future<?> pending;
    private volatile int generation;
    private boolean loading,active;
    private ArcadeStore store;
    private List<ArcadeStore.Game> games=Collections.emptyList();
    private GameAdapter adapter;
    private ListView list;
    private TextView message;
    private Button refresh,cancel;
    private String notice="Cargando Catálogo Juegos Github…";
    @Override protected void onCreate(Bundle saved){
        Appearance.theme(this);super.onCreate(saved);ScreenCalibration.fullscreen(this);
        if(!ActivationState.activated(this)){startActivity(new Intent(this,ActivationActivity.class));finish();return;}
        setContentView(R.layout.activity_shared_arcade);View root=findViewById(R.id.sharedRoot);ScreenCalibration.apply(this,root);root.setBackgroundColor(Appearance.background(this));Appearance.texts(root,Appearance.text(this));Typography.apply(root);
        for(int id:new int[]{R.id.sharedInfo,R.id.sharedListCard})findViewById(id).setBackground(Appearance.shape(this,Appearance.surface(this),Appearance.surface(this)));
        for(int id:new int[]{R.id.sharedBack,R.id.sharedRefresh,R.id.sharedCancel})Appearance.arcadeControl((TextView)findViewById(id));
        message=findViewById(R.id.sharedStatus);refresh=findViewById(R.id.sharedRefresh);cancel=findViewById(R.id.sharedCancel);list=findViewById(R.id.sharedGames);adapter=new GameAdapter();list.setAdapter(adapter);
        store=ArcadeStore.get(this);
        findViewById(R.id.sharedBack).setOnClickListener(v->finish());refresh.setOnClickListener(v->load(true));cancel.setOnClickListener(v->store.cancel());
        list.setEmptyView(findViewById(R.id.sharedEmpty));list.setOnItemClickListener((p,v,pos,id)->choose(games.get(pos)));
        list.setOnFocusChangeListener((v,f)->focusRows());list.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int position,long id){focusRows();}public void onNothingSelected(AdapterView<?> p){focusRows();}});
        refresh.setNextFocusDownId(R.id.sharedGames);findViewById(R.id.sharedBack).setNextFocusDownId(R.id.sharedGames);list.setNextFocusUpId(R.id.sharedRefresh);refresh.requestFocus();render();
    }
    private void load(boolean online){
        if(pending!=null)pending.cancel(true);int request=++generation;loading=true;notice=online?"Actualizando Catálogo Juegos Github…":"Cargando Catálogo Juegos Github…";render();
        pending=worker.submit(()->{
            List<ArcadeStore.Game> cached=Collections.emptyList();try{cached=SharedArcadeCatalog.cached(this);}catch(Exception ignored){}
            if(!cached.isEmpty()){List<ArcadeStore.Game> local=cached;post(request,()->{games=local;adapter.notifyDataSetChanged();});}
            try{
                List<ArcadeStore.Game> result=online||cached.isEmpty()?SharedArcadeCatalog.refresh(this):cached;
                post(request,()->{games=result;loading=false;notice=result.isEmpty()?"El catálogo todavía no tiene juegos.":result.size()+" juego(s) disponibles · Elegí qué instalar.\n\nLos descargados se guardan en Tus juegos y funcionan sin internet.";render();});
            }catch(Exception e){if(Thread.currentThread().isInterrupted())return;post(request,()->{loading=false;notice="No se pudo actualizar. Revisá internet y elegí Actualizar.\n\nPodés jugar los juegos ya instalados.";render();});}
        });
    }
    private void post(int request,Runnable action){main.post(()->{if(active&&request==generation&&!isFinishing()&&!isDestroyed())action.run();});}
    private void render(){
        if(message==null||store==null)return;
        message.setText(notice+(store.busy()?"\n\n"+store.status()+(store.percent()>=0?" · "+store.percent()+"%":""):"\n\n"+store.status()));
        refresh.setEnabled(!loading&&!store.busy());cancel.setVisibility(store.busy()?View.VISIBLE:View.GONE);
        ((TextView)findViewById(R.id.sharedEmpty)).setText(loading?"Cargando juegos…":"Todavía no hay juegos para mostrar.");adapter.notifyDataSetChanged();
    }
    private boolean installed(ArcadeStore.Game game){for(ArcadeStore.Game g:store.installed())if(g.filename.equals(game.filename))return true;return false;}
    private void choose(ArcadeStore.Game game){
        if(store.busy()){Toast.makeText(this,"Esperá a que termine la descarga",Toast.LENGTH_SHORT).show();return;}
        if(!store.engine()){new AlertDialog.Builder(this).setTitle("Motor Arcade necesario").setMessage("Volvé a ARCADE y elegí Descargar motor Arcade. Se instala una sola vez.").setPositiveButton("Volver a ARCADE",(d,w)->finish()).setNegativeButton("Cerrar",null).show();return;}
        if(installed(game)){startActivity(new Intent(this,ArcadeGameActivity.class).putExtra("filename",game.filename).putExtra("name",game.name));return;}
        new AlertDialog.Builder(this).setTitle(game.name).setMessage(game.system+" · "+String.format(Locale.ROOT,"%.1f MB",game.size/1048576.0)+"\n\n"+game.description).setPositiveButton("Instalar",(d,w)->store.install(game)).setNegativeButton("Cancelar",null).show();
    }
    private void focusRows(){if(list==null)return;for(int i=0;i<list.getChildCount();i++)list.getChildAt(i).setActivated(list.hasFocus()&&list.getFirstVisiblePosition()+i==list.getSelectedItemPosition());}
    @Override public void changed(){render();}
    @Override protected void onResume(){super.onResume();active=true;if(store!=null){store.attach(this);store.load(false);load(false);}}
    @Override protected void onStop(){active=false;generation++;if(pending!=null)pending.cancel(true);if(store!=null)store.detach(this);super.onStop();}
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)ScreenCalibration.fullscreen(this);}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    final class GameAdapter extends BaseAdapter {
        public int getCount(){return games.size();}public ArcadeStore.Game getItem(int position){return games.get(position);}public long getItemId(int position){return position;}
        public View getView(int position,View recycled,ViewGroup parent){
            TextView row=recycled instanceof TextView?(TextView)recycled:new TextView(SharedArcadeActivity.this);ArcadeStore.Game game=getItem(position);
            row.setText(game.name+"\n"+game.system+" · "+(installed(game)?"Instalado · OK para jugar":String.format(Locale.ROOT,"%.1f MB · OK para instalar",game.size/1048576.0)));
            row.setTextSize(17);row.setPadding(dp(16),dp(12),dp(16),dp(12));row.setMinHeight(dp(76));row.setMaxLines(3);row.setEllipsize(android.text.TextUtils.TruncateAt.END);Appearance.arcadeRow(row,parent.hasFocus()&&list.getSelectedItemPosition()==position);return row;
        }
    }
}
