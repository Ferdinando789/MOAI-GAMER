package com.infomak.moailite;

import android.app.*;
import static com.infomak.moailite.TubeUi.*;
import android.net.Uri;
import android.os.*;

import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.datasource.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import com.infomak.moai.tube.contract.IYouTubePlugin;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import static com.infomak.moailite.MoaiArcadeUi.*;

public final class TubeActivity extends Activity {
    private static final ExecutorService WORK=Executors.newSingleThreadExecutor();
    private final ImageLoader images=new ImageLoader(640);
    private TubeStore store;
    private IYouTubePlugin plugin;
    private LinearLayout root;
    private TextView status;
    private GridView grid;
    private TubeUi ui;
    private TextView heading,homeTab,savedTab,searchTab,empty;
    private String term="";
    private int tab;
    private static final int START=0,FIND=1,BOOKMARKS=2,DETAIL=3;
    private ExoPlayer player;
    private PlayerView video;
    private boolean busy,active;
    private int selection;
    private final List<JSONObject> items=new ArrayList<>();
    private int px(int n){return u(this,n);}
    private interface Job {Runnable run() throws Exception;}

    @Override public void onCreate(Bundle bundle){
        super.onCreate(bundle);
        ScreenCalibration.fullscreen(this);
        ui=new TubeUi(this,images);
        root=ui.stack(false);
        root.setBackgroundColor(INK);
        root.setPadding(Math.max(px(26),ScreenCalibration.horizontal(this)),Math.max(px(14),ScreenCalibration.vertical(this)),
            Math.max(px(26),ScreenCalibration.horizontal(this)),Math.max(px(14),ScreenCalibration.vertical(this)));
        setContentView(root);
        store=new TubeStore(getApplicationContext());
        welcome();
        if(Build.VERSION.SDK_INT>=26&&!store.version().isEmpty())connect(false,false);
    }

    private void welcome(){
        root.setGravity(Gravity.CENTER);
        LinearLayout panel=ui.stack(true);
        panel.setBackground(ui.surface(TILE,20));panel.setPadding(px(30),px(20),px(30),px(26));
        root.addView(panel,px(520),-2);ui.logo(panel);
        status=ui.label("",15,ACCENT,2);
        if(Build.VERSION.SDK_INT<26){
            panel.addView(ui.label("Moai Tube requiere Android 8 o superior.",19,WHITE,2));
        }else{
            boolean installed=!store.version().isEmpty();
            String size=android.os.Process.is64Bit()?"36,1":"28,2";
            TextView desc=ui.label(installed?"Moai Tube  "+store.version():
                "Descargá Moai Tube desde GitHub ("+size+" MB). Se conserva al actualizar MOAI GAMER.",18,MUTED,3);
            desc.setPadding(0,px(12),0,0);panel.addView(desc);
            panel.addView(status,-1,px(47));
            ui.button(panel,installed?"Reintentar":"Descargar y abrir",installed?REFRESH:DOWNLOAD,()->connect(!installed,false));
            if(installed)ui.button(panel,"Reparar",TOOLS,()->connect(true,true));
        }
        ui.button(panel,"Volver a MOAI",BACK,this::finish);
        panel.getChildAt(Build.VERSION.SDK_INT<26?2:3).requestFocus();
    }
    private void progress(String value){runOnUiThread(()->{if(!isDestroyed())status.setText(value);});}
    private void task(String message,Job job){
        if(busy)return;
        busy=true;status.setText(message);
        WORK.execute(()->{
            try{
                Runnable done=job.run();
                runOnUiThread(()->{busy=false;if(!isFinishing()&&!isDestroyed())done.run();});
            }catch(Exception|LinkageError e){
                runOnUiThread(()->{
                    busy=false;
                    if(isFinishing()||isDestroyed())return;
                    status.setText(e instanceof IOException && e.getMessage()!=null?e.getMessage():
                        "No se pudo completar la operación. Revisá Internet o actualizá Moai Tube.");
                });
            }
        });
    }
    private void connect(boolean update,boolean repair){
        String before=store.version();
        task(update?"Verificando versión y archivos…":"Abriendo Moai Tube…",()->{
            IYouTubePlugin next=update?store.update(repair,this::progress):store.open(this::progress);
            return ()->{
                plugin=next;
                if(update&&!repair&&before.equals(store.version())&&grid!=null){
                    status.setText("Moai Tube ya está actualizado.");return;
                }
                browse();
            };
        });
    }
    private void browse(){
        root.removeAllViews();root.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout rail=ui.stack(true);
        root.addView(rail,px(160),-1);
        ui.logo(rail);rail.addView(new Space(this),1,px(18));
        homeTab=ui.button(rail,"Inicio",HOME,()->list("Recomendados",START,()->plugin.home(null)));
        searchTab=ui.button(rail,"Buscar",SEARCH,this::search);
        savedTab=ui.button(rail,"Guardados",SAVE,this::saved);
        ui.space(rail);
        ui.button(rail,"Plugin",TOOLS,this::manage);
        ui.button(rail,"Volver",BACK,this::finish);
        root.addView(new Space(this),px(23),1);
        LinearLayout content=ui.stack(true);
        root.addView(content,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout top=ui.stack(false);
        heading=ui.label("Recomendados",25,WHITE,1);
        top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        top.addView(ui.label("OK   Opciones     ·     Atrás   Volver",14,MUTED,1));
        content.addView(top,-1,px(47));
        grid=new GridView(this);grid.setNumColumns(3);
        grid.setVerticalSpacing(px(ROW_GAP));grid.setHorizontalSpacing(px(13));
        grid.setSelector(android.R.color.transparent);
        grid.setVerticalScrollBarEnabled(false);
        grid.setOnItemClickListener((p,v,i,id)->{if(!busy)options(items.get(i));});
        empty=ui.label("",19,MUTED,3);empty.setGravity(Gravity.CENTER);
        FrameLayout body=new FrameLayout(this);
        body.addView(grid,-1,-1);body.addView(empty,-1,-1);grid.setEmptyView(empty);
        content.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        status=ui.label("",14,ACCENT,2);status.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(status,-1,px(36));
        homeTab.requestFocus();
        list("Recomendados",START,()->plugin.home(null));
    }
    private void manage(){
        if(busy)return;
        TubeUi.Menu menu=ui.new Menu("Moai Tube  "+store.version(),null);
        menu.add("Buscar actualización",REFRESH,()->connect(true,false));
        menu.add("Reparar y descargar",DOWNLOAD,()->connect(true,true));
        menu.show();
    }
    private void search(){
        if(busy)return;
        TubeUi.Menu menu=ui.new Menu("Buscar en YouTube",null);
        EditText query=new EditText(this);
        query.setSingleLine();query.setTextColor(WHITE);query.setText(term);query.selectAll();
        query.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,px(18));
        query.setHint("Video o canal");query.setHintTextColor(MUTED);
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        menu.actions.addView(query,-1,px(49));
        Runnable submit=()->{
            String value=query.getText().toString().trim();
            if(value.isEmpty()){query.requestFocus();return;}
            term=value;menu.dialog.dismiss();
            list("Resultados para “"+value+"”",FIND,()->plugin.search(value));
        };
        query.setOnEditorActionListener((v,id,event)->{
            if(id==EditorInfo.IME_ACTION_SEARCH||id==EditorInfo.IME_ACTION_DONE||
                event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_UP){
                submit.run();return true;
            }return false;
        });
        ui.button(menu.actions,"Buscar",SEARCH,submit);
        menu.dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN|
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        menu.show();
    }
    static List<JSONObject> results(JSONObject json) throws JSONException{
        List<JSONObject> out=new ArrayList<>(); Set<String> seen=new HashSet<>();
        JSONArray rows=json.optJSONArray("rows");
        if(rows==null)rows=new JSONArray().put(json);
        for(int i=0;i<rows.length()&&out.size()<160;i++){
            JSONArray a=rows.getJSONObject(i).optJSONArray("items");if(a==null)continue;
            for(int k=0;k<a.length()&&out.size()<160;k++){
                JSONObject item=a.getJSONObject(k);String id=item.optString("videoId");
                if(id.matches("[A-Za-z0-9_-]{11}")&&seen.add(id))out.add(item);
            }
        }
        return out;
    }
    private void list(String title,int target,Callable<String> data){
        task("Cargando "+title+"…",()->{
            JSONObject response=new JSONObject(data.call());
            if(!response.optString("error").isEmpty())throw new IOException(response.optString("error"));
            List<JSONObject> result=results(response);
            return ()->show(title,target,result);
        });
    }
    private void show(String title,int target,List<JSONObject> result){
        tab=target;heading.setText(title);
        items.clear();items.addAll(result);
        homeTab.setActivated(tab==START);savedTab.setActivated(tab==BOOKMARKS);searchTab.setActivated(tab==FIND);
        empty.setText(tab==BOOKMARKS?"Todavía no guardaste videos. Elegí uno y usá Guardar para después.":"No encontramos videos.");
        count();
        grid.setAdapter(new BaseAdapter(){
            public int getCount(){return items.size();}
            public JSONObject getItem(int i){return items.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View reusable,ViewGroup parent){
                TubeUi.Card card=reusable instanceof TubeUi.Card?(TubeUi.Card)reusable:ui.new Card(false);
                card.bind(getItem(i));return card;
            }
        });
        if(!items.isEmpty()){grid.requestFocus();grid.setSelection(0);}
        else (tab==BOOKMARKS?savedTab:searchTab).requestFocus();
    }
    private void count(){
        status.setText(items.isEmpty()?"":items.size()+(items.size()==1?" video":" videos"));
    }
    private void saved(){
        list("Guardados",BOOKMARKS,()->{
            JSONArray a=new JSONArray();
            for(Object v:getSharedPreferences("tube-saved",0).getAll().values())a.put(new JSONObject((String)v));
            return new JSONObject().put("items",a).toString();
        });
    }
    private void options(JSONObject item){
        String id=item.optString("videoId"),channel=item.optString("channelId");
        android.content.SharedPreferences saved=getSharedPreferences("tube-saved",0);
        boolean marked=saved.contains(id);
        TubeUi.Menu menu=ui.new Menu("Opciones del video",item);
        menu.add("Reproducir",PLAY,()->task("Preparando video…",()->{
            JSONObject stream=new JSONObject(plugin.resolve(id));
            if(stream.optString("url").isEmpty())throw new IOException(stream.optString("error","Video no disponible"));
            return ()->{if(active)play(stream,id);};
        }));
        menu.add(marked?"Quitar de guardados":"Guardar para después",marked?REMOVE:SAVE,()->{
            if(marked)saved.edit().remove(id).apply();else saved.edit().putString(id,item.toString()).apply();
            if(tab==BOOKMARKS)saved();
            else status.setText(marked?"Video eliminado de guardados":"Video guardado");
        });
        menu.add("Videos relacionados",MORE,()->list("Relacionados",DETAIL,()->plugin.suggestions(id)));
        if(!channel.isEmpty())menu.add("Ver canal",CHANNEL,()->list(item.optString("author"),DETAIL,()->plugin.channelVideos(channel)));
        menu.show();
    }
    private void play(JSONObject stream,String id){
        try{
            Uri uri=Uri.parse(stream.getString("url"));
            String kind=stream.optString("kind");
            if("file".equals(uri.getScheme())){
                TubeStore.check("dash".equals(kind)&&new File(getCacheDir(),"moai_tube_"+id+".mpd").getAbsolutePath().equals(uri.getPath()));
            }else TubeStore.check("https".equals(uri.getScheme()));
            DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory();
            JSONObject headers=stream.optJSONObject("headers");
            if(headers!=null)http.setUserAgent(headers.optString("User-Agent","MOAI GAMER"));
            MediaItem.Builder item=new MediaItem.Builder().setUri(uri);
            if(kind.equals("hls"))item.setMimeType(MimeTypes.APPLICATION_M3U8);
            if(kind.equals("dash"))item.setMimeType(MimeTypes.APPLICATION_MPD);
            JSONArray subs=stream.optJSONArray("subtitles");
            ArrayList<MediaItem.SubtitleConfiguration> captions=new ArrayList<>();
            if(subs!=null)for(int i=0;i<subs.length();i++){
                JSONObject sub=subs.getJSONObject(i);
                if(sub.optString("url").startsWith("https://"))
                    captions.add(new MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.getString("url")))
                        .setMimeType(sub.optString("mimeType","text/vtt")).setLanguage(sub.optString("language"))
                        .setLabel(sub.optString("name")).build());
            }
            item.setSubtitleConfigurations(captions);
            selection=grid.getSelectedItemPosition();
            video=new PlayerView(this);video.setShowSubtitleButton(!captions.isEmpty());
            player=new ExoPlayer.Builder(this).setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(this,http))).build();
            player.addListener(new Player.Listener(){
                @Override public void onPlayerError(PlaybackException error){stopVideo();status.setText("No se pudo reproducir el video. Probá otro o revisá el plugin.");}
            });
            video.setPlayer(player);setContentView(video);video.requestFocus();
            player.setMediaItem(item.build());player.prepare();player.play();
        }catch(Exception e){stopVideo();status.setText("Formato de video no disponible");}
    }
    private void stopVideo(){
        if(video!=null){video.setPlayer(null);video=null;setContentView(root);grid.setSelection(selection);grid.requestFocus();count();}
        if(player!=null){player.release();player=null;}
    }
    @Override protected void onResume(){super.onResume();active=true;}
    @Override protected void onPause(){active=false;if(player!=null)player.pause();super.onPause();}
    @Override public void onBackPressed(){if(video!=null)stopVideo();
        else if(grid!=null&&grid.hasFocus())(tab==BOOKMARKS?savedTab:tab==FIND?searchTab:homeTab).requestFocus();
        else super.onBackPressed();}
    @Override protected void onDestroy(){stopVideo();images.close();super.onDestroy();}
}
