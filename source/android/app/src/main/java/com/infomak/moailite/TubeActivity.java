package com.infomak.moailite;

import android.app.*;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.*;
import android.text.TextUtils;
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
    private final ImageLoader images=new ImageLoader();
    private TubeStore store;
    private IYouTubePlugin plugin;
    private LinearLayout root;
    private TextView status;
    private GridView grid;
    private EditText query;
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
        root=screen(this);
        setContentView(root);
        if(Build.VERSION.SDK_INT<26){
            root.addView(text(this,"Moai Tube requiere Android 8 o superior.",22,WHITE));
            action(root,"Volver",this::finish,150).requestFocus();return;
        }
        store=new TubeStore(getApplicationContext());
        if(store.version().isEmpty())welcome();
        else {
            welcome();
            connect(false,false);
        }
    }

    private Button action(LinearLayout bar,String label,Runnable click,int width){
        Button b=MoaiArcadeUi.button(this,label);
        b.setOnClickListener(v->{if(!busy)click.run();});
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(px(width),px(42));
        params.rightMargin=px(8);bar.addView(b,params);return b;
    }
    private void title(){
        root.removeAllViews();
        LinearLayout line=new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo=text(this," ▶ ",24,WHITE);
        logo.setBackground(panel(this,0xffe02235,0));line.addView(logo);
        line.addView(text(this,"  YouTube",27,WHITE));
        TextView version=text(this,"MOAI GAMER   /   Moai Tube  "+store.version(),14,MUTED);
        version.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        line.addView(version,new LinearLayout.LayoutParams(0,px(52),1));
        root.addView(line);
        status=text(this,"",15,BLUE);status.setGravity(Gravity.CENTER_VERTICAL);
        status.setMaxLines(2);root.addView(status,-1,px(46));
    }
    private void welcome(){
        title();
        boolean installed=!store.version().isEmpty();
        root.addView(text(this,installed?"Abrir Moai Tube":"Activá YouTube en tu TV",28,WHITE));
        TextView desc=text(this,"El complemento de Darío se descarga desde GitHub ("+
            (android.os.Process.is64Bit()?"36,1":"28,2")+" MB). Se guarda en este dispositivo y se actualiza por separado. No requiere cuenta de Google.",17,MUTED);
        desc.setPadding(0,px(20),0,px(24));root.addView(desc);
        LinearLayout bar=new LinearLayout(this);root.addView(bar);
        action(bar,installed?"Reintentar":"Descargar y abrir",()->connect(!installed,false),190).requestFocus();
        if(installed)action(bar,"Reparar",()->connect(true,true),130);
        action(bar,"Volver",this::finish,110);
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
        title();
        LinearLayout bar=new LinearLayout(this);root.addView(bar);
        action(bar,"Inicio",()->list("Inicio",()->plugin.home(null)),98);
        query=new EditText(this);query.setSingleLine();query.setTextColor(WHITE);
        query.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,px(18));
        query.setHint("Buscar videos");query.setHintTextColor(MUTED);
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        query.setOnEditorActionListener((v,id,event)->{
            if(id==EditorInfo.IME_ACTION_SEARCH||id==EditorInfo.IME_ACTION_DONE||
                event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_UP){
                search();return true;
            }return false;
        });
        bar.addView(query,new LinearLayout.LayoutParams(0,px(42),1));
        action(bar,"Buscar",this::search,105);
        action(bar,"Guardados",this::saved,126);
        action(bar,"Plugin",this::manage,100);
        action(bar,"Volver",this::finish,96);
        grid=new GridView(this);grid.setNumColumns(4);
        grid.setVerticalSpacing(px(9));grid.setHorizontalSpacing(px(10));
        grid.setSelector(android.R.color.transparent);
        grid.setOnItemClickListener((p,v,i,id)->{if(!busy)options(items.get(i));});
        root.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        list("Inicio",()->plugin.home(null));
    }
    private void manage(){
        new AlertDialog.Builder(this).setTitle("Moai Tube · "+store.version())
            .setMessage("Buscá nuevas versiones del complemento sin actualizar la APK. Reparar vuelve a descargar los archivos.")
            .setPositiveButton("Buscar actualización",(d,w)->connect(true,false))
            .setNeutralButton("Reparar",(d,w)->connect(true,true)).setNegativeButton("Volver",null).show();
    }
    private void search(){
        String value=query.getText().toString().trim();
        if(value.isEmpty()){query.requestFocus();return;}
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(query.getWindowToken(),0);
        list(value,()->plugin.search(value));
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
    private void list(String title,Callable<String> data){
        task("Cargando "+title+"…",()->{
            JSONObject response=new JSONObject(data.call());
            if(!response.optString("error").isEmpty())throw new IOException(response.optString("error"));
            List<JSONObject> result=results(response);
            return ()->show(title,result);
        });
    }
    private void show(String title,List<JSONObject> result){
        items.clear();items.addAll(result);
        status.setText(title+"  ·  "+(items.isEmpty()?"Sin videos":"Elegí un video para ver las opciones"));
        grid.setAdapter(new BaseAdapter(){
            public int getCount(){return items.size();}
            public JSONObject getItem(int i){return items.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View reusable,ViewGroup parent){
                JSONObject item=getItem(i);
                LinearLayout card=new LinearLayout(TubeActivity.this);card.setOrientation(LinearLayout.VERTICAL);
                int pad=px(7);card.setPadding(pad,pad,pad,pad);
                StateListDrawable bg=new StateListDrawable();
                bg.addState(new int[]{android.R.attr.state_selected},panel(TubeActivity.this,0xff173f64,BLUE));
                bg.addState(new int[]{android.R.attr.state_pressed},panel(TubeActivity.this,0xff173f64,BLUE));
                bg.addState(new int[]{},panel(TubeActivity.this,SURFACE,0));card.setBackground(bg);
                ImageView art=new ImageView(TubeActivity.this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);
                String thumb=item.optString("thumb");
                if(!thumb.startsWith("https://"))thumb="https://i.ytimg.com/vi/"+item.optString("videoId")+"/mqdefault.jpg";
                images.load(thumb,art);card.addView(art,-1,px(109));
                TextView label=text(TubeActivity.this,item.optString("title"),15,WHITE);
                label.setLines(2);label.setEllipsize(TextUtils.TruncateAt.END);card.addView(label);
                TextView by=text(TubeActivity.this,(item.optBoolean("live")?"EN VIVO  ·  ":"")+item.optString("author"),13,MUTED);
                by.setSingleLine();by.setEllipsize(TextUtils.TruncateAt.END);card.addView(by);
                return card;
            }
        });
        if(!items.isEmpty()){grid.setSelection(0);grid.requestFocus();}else query.requestFocus();
    }
    private void saved(){
        list("Guardados",()->{
            JSONArray a=new JSONArray();
            for(Object v:getSharedPreferences("tube-saved",0).getAll().values())a.put(new JSONObject((String)v));
            return new JSONObject().put("items",a).toString();
        });
    }
    private void options(JSONObject item){
        String id=item.optString("videoId"),channel=item.optString("channelId");
        android.content.SharedPreferences saved=getSharedPreferences("tube-saved",0);
        boolean marked=saved.contains(id);
        ArrayList<String> labels=new ArrayList<>(Arrays.asList("Reproducir",marked?"Quitar de guardados":"Guardar para después","Videos relacionados"));
        if(!channel.isEmpty())labels.add("Ver canal");
        new AlertDialog.Builder(this).setTitle(item.optString("title")).setItems(labels.toArray(new String[0]),(dialog,i)->{
            if(i==0)task("Preparando video…",()->{
                JSONObject stream=new JSONObject(plugin.resolve(id));
                if(stream.optString("url").isEmpty())throw new IOException(stream.optString("error","Video no disponible"));
                return ()->{if(active)play(stream,id);};
            });
            if(i==1){
                if(marked)saved.edit().remove(id).apply();else saved.edit().putString(id,item.toString()).apply();
                if(status.getText().toString().startsWith("Guardados  ·"))saved();
                else status.setText(marked?"Video eliminado de guardados":"Video guardado");
            }
            if(i==2)list("Relacionados",()->plugin.suggestions(id));
            if(i==3)list(item.optString("author"),()->plugin.channelVideos(channel));
        }).show();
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
        if(video!=null){video.setPlayer(null);video=null;setContentView(root);grid.setSelection(selection);grid.requestFocus();status.setText("YouTube");}
        if(player!=null){player.release();player=null;}
    }
    @Override protected void onResume(){super.onResume();active=true;}
    @Override protected void onPause(){active=false;if(player!=null)player.pause();super.onPause();}
    @Override public void onBackPressed(){if(video!=null)stopVideo();else super.onBackPressed();}
    @Override protected void onDestroy(){stopVideo();images.close();super.onDestroy();}
}
