package com.infomak.moailite;

import android.app.*;
import android.content.Intent;
import android.speech.RecognizerIntent;
import static com.infomak.moailite.TubeUi.*;
import android.net.Uri;
import android.os.*;

import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.common.text.CueGroup;
import androidx.media3.datasource.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.CaptionStyleCompat;
import androidx.media3.ui.SubtitleView;
import com.infomak.moai.tube.contract.IYouTubePlugin;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import static com.infomak.moailite.MoaiArcadeUi.*;

public final class TubeActivity extends Activity {
    static final String RESUME_VIDEO="resumeTubeVideo";
    static final String RESTART_VIDEO="restartTubeVideo";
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
    private static final int SEARCH_CHANNELS=8;
    private List<JSONObject> foundVideos=Collections.emptyList();
    private List<JSONObject> foundChannels=Collections.emptyList();
    private boolean openedSearchChannel;
    private TextView videoResults,channelResults;
    private int tab;
    private TubeLibrary library;
    private TubeQueue queue;
    private android.content.SharedPreferences captionPrefs;
    private TextView playbackTab;
    private static final int QUEUE=7;
    private TubeUi.Feature feature;
    private TextView historyTab,continueTab,subsTab,extra,hint;
    private JSONObject playing;
    private boolean started;
    private static final int HISTORY=4,CONTINUE=5,SUBS=6;
    private static final int START=0,FIND=1,BOOKMARKS=2,DETAIL=3;
    private ExoPlayer player;
    private PlayerView video;
    private boolean busy,active;
    private int selection;
    private final List<JSONObject> items=new ArrayList<>();
    private int px(int n){return u(this,n);}
    private interface Job {Runnable run() throws Exception;}

    private KidsSession session;
    private boolean kids;
    private KidsCatalog catalog;
    private TextView kidsTime;
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(!kids||isFinishing()||isDestroyed())return;
            long left=session.remaining();
            if(left<=0){
                stopVideo();
                recreate();
                return;
            }
            if(kidsTime!=null)kidsTime.setText("Quedan "+TubeUi.time(left+999));
            timer.postDelayed(this,Math.min(1000,left));
        }
    };
    private void enterKids(){
        if(busy||kids)return;
        if(!PinGate.configured(this)){
            new AlertDialog.Builder(this).setTitle("Preparar MOAI Kids")
                .setMessage("Creá el PIN de adultos de MOAI. Después volvé a Kids para elegir el tiempo. Necesitás el PIN para salir.")
                .setPositiveButton("Crear PIN",(d,w)->PinGate.configure(this)).setNegativeButton("Cancelar",null).show();
            return;
        }
        // Let the PIN window finish dismissing before the timer takes focus.
        PinGate.require(this,()->root.post(()->{
            if(isFinishing()||isDestroyed()||kids)return;
            ui.kidsTimer(minutes->{
                if(PinGate.configured(this)&&session.begin(minutes))recreate();
                else status.setText("No se pudo iniciar Kids. Revisá el PIN e intentá otra vez.");
            }).show();
        }));
    }
    private void leaveKids(){
        if(!PinGate.configured(this)){
            PinGate.configure(this);
            return;
        }
        PinGate.require(this,()->{
            if(!session.end())return;
            timer.removeCallbacks(tick);
            startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        });
    }
    private void kidsWelcome(){
        root.setGravity(Gravity.CENTER);
        LinearLayout panel=ui.stack(true);
        panel.setBackground(ui.surface(0xff23305a,22));panel.setPadding(px(29),px(25),px(29),px(24));
        root.addView(panel,px(495),-2);
        panel.addView(ui.label("MOAI Kids",30,0xffffdd73,1));
        boolean expired=session.remaining()==0;
        status=ui.label(expired?"¡Terminó el tiempo! Pedile a un adulto que ingrese el PIN.":"Abriendo el catálogo infantil…",18,WHITE,3);
        panel.addView(status,-1,px(88));
        if(!expired)ui.button(panel,"Reintentar",REFRESH,this::loadKids);
        ui.button(panel,"Salir con PIN",BACK,this::leaveKids).requestFocus();
        if(!expired){
            timer.post(tick);
            loadKids();
        }
    }
    private void loadKids(){
        if(session.remaining()==0)return;
        task("Buscando videos para vos…",()->{
            IYouTubePlugin child=store.open(t->{});
            KidsCatalog result=new KidsCatalog(KidsCatalog.fetch(child));
            return ()->{
                if(session.remaining()==0)return;
                plugin=child;catalog=result;browse();
            };
        });
    }
    private void kidsRail(LinearLayout rail){
        rail.addView(ui.label("MOAI Kids",28,0xffffdd73,1),-1,px(43));
        kidsTime=ui.label("",16,ACCENT,1);
        rail.addView(kidsTime,-1,px(26));
        homeTab=ui.button(rail,"Para vos",HOME,()->show("Para vos",START,new ArrayList<>(catalog.allowed.values())));
        searchTab=ui.button(rail,"Secciones",MORE,()->sections(0));
        savedTab=ui.button(rail,"Favoritos",SAVE,this::saved);
        historyTab=ui.button(rail,"Historial",CLOCK,()->history(false));
        continueTab=ui.button(rail,"Continuar",PLAY,()->history(true));
        ui.space(rail);
        ui.button(rail,"Salir con PIN",BACK,this::leaveKids);
    }
    private void sections(int offset){
        if(busy)return;
        TubeUi.Menu menu=ui.new Menu("¿Qué querés ver?",null);
        ArrayList<String> names=new ArrayList<>(catalog.sections.keySet());
        for(int i=offset;i<Math.min(offset+5,names.size());i++){
            String name=names.get(i);
            menu.add(name,PLAY,()->show(name,FIND,catalog.sections.get(name)));
        }
        if(offset>0)menu.add("Anteriores",BACK,()->sections(offset-5));
        if(offset+5<names.size())menu.add("Siguientes",MORE,()->sections(offset+5));
        menu.show();
    }
    private boolean permitted(JSONObject item){
        return !kids||session.remaining()>0&&catalog!=null&&catalog.permits(item);
    }

    @Override public void onCreate(Bundle bundle){
        super.onCreate(bundle);
        ScreenCalibration.fullscreen(this);
        ui=new TubeUi(this,images);
        session=new KidsSession(this);
        kids=session.locked();
        library=new TubeLibrary(this,kids);
        queue=kids?null:new TubeQueue(this);
        captionPrefs=getSharedPreferences(kids?"tube-kids-captions":"tube-captions",MODE_PRIVATE);
        root=ui.stack(false);
        root.setBackgroundColor(kids?0xff14183a:INK);
        root.setPadding(Math.max(px(26),ScreenCalibration.horizontal(this)),Math.max(px(14),ScreenCalibration.vertical(this)),
            Math.max(px(26),ScreenCalibration.horizontal(this)),Math.max(px(14),ScreenCalibration.vertical(this)));
        setContentView(root);
        store=new TubeStore(getApplicationContext());
        if(kids){kidsWelcome();return;}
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
                    status.setText(kids?kidsLoadError():e instanceof IOException && e.getMessage()!=null?e.getMessage():
                        "No se pudo completar la operación. Revisá Internet o actualizá Moai Tube.");
                });
            }
        });
    }
    private String kidsLoadError(){
        String version=store.version();
        if(version.isEmpty())return "Salí con el PIN e instalá Moai Tube desde YouTube.";
        if(!KidsCatalog.supports(version))return "Kids requiere una versión compatible de Moai Tube. Tenés "+version+".";
        return "No pudimos cargar el catálogo de Kids. Revisá la conexión y elegí Reintentar.";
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
        root.addView(rail,px(186),-1);
        if(kids)kidsRail(rail);
        else {
            ui.logo(rail);rail.addView(new Space(this),1,px(8));
            homeTab=ui.button(rail,"Inicio",HOME,()->list("Recomendados",START,()->plugin.home(null)));
            searchTab=ui.button(rail,"Buscar",SEARCH,this::search);
            continueTab=ui.button(rail,"Continuar",PLAY,()->history(true));
            subsTab=ui.button(rail,"Suscripciones",FOLLOW,this::subscriptions);
            historyTab=ui.button(rail,"Historial",CLOCK,()->history(false));
            savedTab=ui.button(rail,"Guardados",SAVE,this::saved);
            ui.button(rail,"MOAI Kids",STAR,this::enterKids).setActivated(true);
            ui.space(rail);
            ui.button(rail,"Plugin",TOOLS,this::manage);
            ui.button(rail,"Volver",BACK,this::finish);
        }
        root.addView(new Space(this),px(23),1);
        LinearLayout content=ui.stack(true);
        root.addView(content,new LinearLayout.LayoutParams(0,-1,1));
        feature=ui.new Feature();
        feature.setVisibility(View.GONE);feature.setFocusable(false);
        content.addView(feature,-1,px(186));
        LinearLayout top=ui.stack(false);
        heading=ui.label("Recomendados",25,WHITE,1);
        top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        hint=ui.label("OK   Opciones     ·     Atrás   Volver",14,MUTED,1);
        top.addView(hint);
        if(!kids){
            videoResults=ui.button(top,"Videos",PLAY,()->showSearch(false));
            channelResults=ui.button(top,"Canales",CHANNEL,()->showSearch(true));
            for(TextView button:new TextView[]{videoResults,channelResults}){
                button.setId(View.generateViewId());
                button.setLayoutParams(new LinearLayout.LayoutParams(px(120),px(38)));
                button.setVisibility(View.GONE);
            }
            playbackTab=ui.button(top,"Reproducción",PLAY,this::playbackMenu);
        }
        if(playbackTab!=null)playbackTab.setLayoutParams(new LinearLayout.LayoutParams(px(156),px(38)));
        extra=ui.button(top,"Mis canales",TOOLS,()->{
            if(!busy){if(tab==HISTORY)clearHistory();else channels(0);}
        });
        extra.setLayoutParams(new LinearLayout.LayoutParams(px(196),px(38)));
        extra.setVisibility(View.GONE);
        content.addView(top,-1,px(47));
        grid=new GridView(this);grid.setNumColumns(3);grid.setId(View.generateViewId());
        if(videoResults!=null&&channelResults!=null){
            videoResults.setNextFocusRightId(channelResults.getId());
            channelResults.setNextFocusLeftId(videoResults.getId());
        }
        grid.setVerticalSpacing(px(ROW_GAP));grid.setHorizontalSpacing(px(13));
        grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> parent,View v,int i,long id){feature(i);}
            public void onNothingSelected(AdapterView<?> parent){}
        });
        grid.setSelector(android.R.color.transparent);
        grid.setVerticalScrollBarEnabled(false);
        grid.setOnItemClickListener((p,v,i,id)->{
            if(busy)return;
            JSONObject item=items.get(i);
            if(tab==SEARCH_CHANNELS)openSearchChannel(item);
            else options(item);
        });
        empty=ui.label("",19,MUTED,3);empty.setGravity(Gravity.CENTER);
        FrameLayout body=new FrameLayout(this);
        body.addView(grid,-1,-1);body.addView(empty,-1,-1);grid.setEmptyView(empty);
        content.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        status=ui.label("",14,ACCENT,2);status.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(status,-1,px(36));
        homeTab.requestFocus();
        if(kids)show("Para vos",START,new ArrayList<>(catalog.allowed.values()));
        else if(getIntent().getBooleanExtra("openKids",false)){
            getIntent().removeExtra("openKids");
            root.post(this::enterKids);
        }else if(!resumeFromHome())list("Recomendados",START,()->plugin.home(null));
    }
    private boolean resumeFromHome(){
        String id=getIntent().getStringExtra(RESUME_VIDEO);
        boolean restart=getIntent().getBooleanExtra(RESTART_VIDEO,false);
        getIntent().removeExtra(RESUME_VIDEO);
        getIntent().removeExtra(RESTART_VIDEO);
        if(id==null||kids||session.locked())return false;
        for(JSONObject item:library.videos(true)){
            if(id.equals(item.optString("videoId"))){
                history(true);
                resolve(item,restart?0:library.position(item));
                return true;
            }
        }
        return false;
    }
    private void manage(){
        if(busy)return;
        TubeUi.Menu menu=ui.new Menu("Moai Tube  "+store.version(),null);
        menu.add("Buscar actualización",REFRESH,()->connect(true,false));
        menu.add("Reparar y descargar",DOWNLOAD,()->connect(true,true));
        menu.show();
    }
    private void search(){
        if(busy||kids)return;
        TubeSearchHistory recent=new TubeSearchHistory(this);
        TubeUi.Menu menu=ui.new Menu("Buscar en YouTube",null);
        menu.add("Nueva búsqueda",SEARCH,this::newSearch);
        menu.add("Buscar por voz",MIC,this::voice);
        List<String> queries=recent.queries();
        for(String value:queries)menu.add(value,CLOCK,()->submitSearch(value));
        if(!queries.isEmpty())menu.add("Borrar búsquedas recientes",REMOVE,()->{
            recent.clear();
            term="";
            search();
        });
        menu.show();
    }
    private void newSearch(){
        if(busy||kids)return;
        if(MoaiKeyboard.enabled(this)){
            MoaiKeyboard.search(this,"Buscar en YouTube",term,this::voice,this::submitSearch);
            return;
        }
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
            menu.dialog.dismiss();
            submitSearch(value);
        };
        query.setOnEditorActionListener((v,id,event)->{
            if(id==EditorInfo.IME_ACTION_SEARCH||id==EditorInfo.IME_ACTION_DONE||
                event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_UP){
                submit.run();return true;
            }return false;
        });
        ui.button(menu.actions,"Buscar",SEARCH,submit);
        menu.add("Buscar por voz",MIC,this::voice);
        menu.dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN|
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        menu.show();
    }
    private void submitSearch(String raw){
        String value=raw.trim();
        if(kids||busy||value.isEmpty()||session.locked())return;
        new TubeSearchHistory(this).record(value);
        task("Buscando en YouTube…",()->{
            JSONObject response=new JSONObject(plugin.search(value));
            if(!response.optString("error").isEmpty())throw new IOException(response.optString("error"));
            List<JSONObject> videos=results(response);
            List<JSONObject> channels=TubeSearchHistory.channels(videos);
            return ()->{
                term=value;
                foundVideos=videos;
                foundChannels=channels;
                showSearch(false);
            };
        });
    }
    private void showSearch(boolean channels){
        if(busy||kids)return;
        show((channels?"Canales":"Videos")+" · "+term,channels?SEARCH_CHANNELS:FIND,
            channels?foundChannels:foundVideos);
    }
    private void openSearchChannel(JSONObject item){
        if(kids||session.locked())return;
        task("Abriendo canal…",()->{
            JSONObject response=new JSONObject(plugin.channelVideos(item.getString("channelId")));
            if(!response.optString("error").isEmpty())throw new IOException(response.optString("error"));
            List<JSONObject> videos=results(response);
            return ()->{
                show(item.optString("title"),DETAIL,videos);
                openedSearchChannel=true;
            };
        });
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
        if(kids){
            if(catalog==null||session.remaining()==0)return;
            result=catalog.filter(result);
        }
        tab=target;heading.setText(title);openedSearchChannel=false;
        boolean searching=tab==FIND||tab==SEARCH_CHANNELS;
        if(videoResults!=null&&channelResults!=null){
            videoResults.setVisibility(searching?View.VISIBLE:View.GONE);
            channelResults.setVisibility(searching?View.VISIBLE:View.GONE);
            videoResults.setActivated(tab==FIND);
            channelResults.setActivated(tab==SEARCH_CHANNELS);
            playbackTab.setVisibility(searching?View.GONE:View.VISIBLE);
            grid.setNextFocusUpId(searching?currentTab().getId():View.NO_ID);
            videoResults.setNextFocusDownId(result.isEmpty()?View.NO_ID:grid.getId());
            channelResults.setNextFocusDownId(result.isEmpty()?View.NO_ID:grid.getId());
        }
        items.clear();items.addAll(result);
        for(TextView t:new TextView[]{homeTab,savedTab,searchTab,continueTab,historyTab,subsTab,playbackTab})
            if(t!=null)t.setActivated((t==currentTab()||t==searchTab&&searching)&&tab!=DETAIL);
        boolean tools=!kids&&(tab==HISTORY&&!items.isEmpty()||tab==SUBS&&!library.ids().isEmpty());
        extra.setText(tab==HISTORY?"Borrar historial":"Mis canales");
        extra.setVisibility(tools?View.VISIBLE:View.GONE);hint.setVisibility(tools||tab==QUEUE||!kids&&searching?View.GONE:View.VISIBLE);
        feature.setVisibility((tab==START||tab==CONTINUE)&&!items.isEmpty()?View.VISIBLE:View.GONE);
        feature(0);
        empty.setText(tab==BOOKMARKS?"Todavía no guardaste videos. Elegí uno y usá Guardar para después.":"No encontramos videos.");
        if(kids&&tab==BOOKMARKS)empty.setText("Elegí un video y usá Agregar a favoritos.");
        if(tab==CONTINUE)empty.setText("Los videos que dejes a medias aparecerán acá.");
        if(tab==SEARCH_CHANNELS)empty.setText("No hay canales identificados en estos resultados.");
        if(tab==QUEUE)empty.setText("Agregá videos a la cola desde sus opciones.");
        if(tab==HISTORY)empty.setText("Todavía no viste videos en este equipo.");
        if(tab==SUBS)empty.setText(library.ids().isEmpty()?"Elegí un video y seleccioná Suscribirme para seguir al canal.":"Sin novedades. Visitá Mis canales.");
        count();
        grid.setAdapter(new BaseAdapter(){
            public int getCount(){return items.size();}
            public JSONObject getItem(int i){return items.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View reusable,ViewGroup parent){
                TubeUi.Card card=reusable instanceof TubeUi.Card?(TubeUi.Card)reusable:ui.new Card(false);
                JSONObject item=getItem(i);
                card.bind(item,tab==SEARCH_CHANNELS?0:library.position(item));return card;
            }
        });
        if(!items.isEmpty()){grid.requestFocus();grid.setSelection(0);}
        else currentTab().requestFocus();
    }
    private void count(){
        status.setText(items.isEmpty()?"":items.size()+(items.size()==1?" video":" videos"));
    }
    private void saved(){
        list(kids?"Favoritos":"Guardados",BOOKMARKS,()->{
            JSONArray a=new JSONArray();
            for(Object v:getSharedPreferences(kids?"tube-kids-saved":"tube-saved",0).getAll().values())a.put(new JSONObject((String)v));
            return new JSONObject().put("items",a).toString();
        });
    }
    static final int VOICE=116;
    static Intent voiceIntent(){
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"es-AR")
            .putExtra(RecognizerIntent.EXTRA_PROMPT,"¿Qué querés buscar en YouTube?");
    }
    static String spoken(Intent data){
        ArrayList<String> words=data==null?null:data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if(words!=null)for(String s:words)if(s!=null&&!s.trim().isEmpty())return s.trim();
        return "";
    }
    private void voice(){
        try{startActivityForResult(voiceIntent(),VOICE);}
        catch(android.content.ActivityNotFoundException|SecurityException ex){
            Toast.makeText(this,"Tu equipo no tiene reconocimiento de voz disponible. Usá el teclado.",Toast.LENGTH_LONG).show();
            search();
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(kids||request!=VOICE||isFinishing()||grid==null)return;
        String value=result==RESULT_OK?spoken(data):"";
        if(value.isEmpty()){search();return;}
        submitSearch(value);
    }
    private TextView currentTab(){
        switch(tab){
            case BOOKMARKS:return savedTab;
            case FIND:return kids?searchTab:videoResults;
            case SEARCH_CHANNELS:return channelResults;
            case HISTORY:return historyTab;
            case CONTINUE:return continueTab;
            case SUBS:return subsTab;
            case QUEUE:return playbackTab;
            default:return homeTab;
        }
    }
    private void feature(int index){
        if(feature.getVisibility()!=View.VISIBLE||index<0||index>=items.size())return;
        JSONObject item=items.get(index);
        feature.bind(item,library.position(item));
        feature.setOnClickListener(v->{if(!busy)options(item);});
    }
    private void history(boolean resume){
        if(!busy)show(resume?"Continuar viendo":"Historial",resume?CONTINUE:HISTORY,library.videos(resume));
    }
    private void clearHistory(){
        TubeUi.Menu m=ui.new Menu("¿Borrar el historial?",null);
        m.actions.addView(ui.label("También se borrarán los puntos de reproducción de este equipo.",16,MUTED,3));
        m.add("Cancelar",BACK,()->{});
        m.add("Borrar historial",REMOVE,()->{library.clear();history(false);});
        m.show();
    }
    private void subscriptions(){
        if(busy)return;
        ArrayList<String> ids=library.ids();
        show("Suscripciones",SUBS,Collections.emptyList());
        if(ids.isEmpty())return;
        empty.setText("Sin novedades. Podés abrir cada canal desde Mis canales.");
        list("Suscripciones",SUBS,()->plugin.channelFeed(ids,false));
    }
    private void channels(int page){
        ArrayList<String> ids=library.ids();
        TubeUi.Menu m=ui.new Menu("Mis canales  ·  "+ids.size(),null);
        for(int i=page;i<Math.min(page+5,ids.size());i++){
            String id=ids.get(i);
            m.add(library.name(id),CHANNEL,()->{
                TubeUi.Menu options=ui.new Menu(library.name(id),null);
                options.add("Ver canal",CHANNEL,()->list(library.name(id),DETAIL,()->plugin.channelVideos(id)));
                options.add("Dejar de seguir",REMOVE,()->{library.unfollow(id);subscriptions();});
                options.show();
            });
        }
        if(page>0)m.add("Anteriores",BACK,()->channels(page-5));
        if(ids.size()>page+5)m.add("Siguientes",MORE,()->channels(page+5));
        m.show();
    }
    private void follow(JSONObject item){
        String channel=item.optString("channelId");
        if(!channel.isEmpty()){toggle(channel,item.optString("author"));return;}
        task("Buscando canal…",()->{
            JSONObject info=new JSONObject(plugin.channelVideos("video:"+item.optString("videoId")));
            String id=info.optString("channelId");
            if(id.isEmpty())throw new IOException("No se pudo identificar el canal.");
            return ()->{
                String name=info.optString("channelName");
                TubeUi.Menu confirm=ui.new Menu(name.isEmpty()?"Canal":name,null);
                confirm.add(library.follows(id)?"Dejar de seguir":"Suscribirme",FOLLOW,
                    ()->toggle(id,name.isEmpty()?item.optString("author"):name));
                confirm.show();
            };
        });
    }
    private void toggle(String id,String name){
        if(library.follows(id))library.unfollow(id);
        else library.follow(id,name);
        if(tab==SUBS)subscriptions();
        else status.setText(library.follows(id)?"Suscripción guardada en este equipo":"Suscripción eliminada");
    }
    private void resolve(JSONObject item,long start){
        resolve(item,start,0);
    }
    private void resolve(JSONObject item,long start,int height){
        if(!permitted(item)||busy)return;
        String id=item.optString("videoId");
        task("Preparando video…",()->{
            try{
                JSONObject stream=new JSONObject(plugin.resolve(id));
                if(stream.optString("url").isEmpty())throw new IOException("Video no disponible");
                return ()->{if(active)play(stream,item,start,height);};
            }catch(Exception|LinkageError error){
                return ()->offerRetry(item,start,height,"No se pudo cargar el video",null);
            }
        });
    }
    private void offerRetry(JSONObject item,long position,int height,String message,Integer lower){
        if(!active||isFinishing()||isDestroyed()||!permitted(item))return;
        status.setText(message);
        TubeUi.Menu menu=ui.new Menu(message,null);
        String label=position>0?"Reintentar desde "+TubeUi.time(position):"Reintentar";
        menu.add(label,REFRESH,()->resolve(item,position,height));
        if(lower!=null)menu.add("Reintentar en "+lower+"p",PLAY,()->resolve(item,position,lower));
        menu.show();
    }
    private static NavigableMap<Integer,TrackSelectionOverride> videoQualities(Tracks tracks){
        NavigableMap<Integer,TrackSelectionOverride> result=new TreeMap<>();
        for(Tracks.Group group:tracks.getGroups()){
            if(group.getType()!=C.TRACK_TYPE_VIDEO)continue;
            for(int index=0;index<group.length;index++){
                int height=group.getTrackFormat(index).height;
                if(height>0&&group.isTrackSupported(index))
                    result.putIfAbsent(height,new TrackSelectionOverride(group.getMediaTrackGroup(),index));
            }
        }
        return result;
    }
    private int qualityHeight;
    private void applyVideoQuality(int height,TrackSelectionOverride override){
        TrackSelectionParameters.Builder settings=player.getTrackSelectionParameters().buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO);
        if(override!=null)settings.setOverrideForType(override);
        qualityHeight=height;
        player.setTrackSelectionParameters(settings.build());
    }
    private void chooseVideoQuality(){
        if(player==null||!permitted(playing))return;
        ExoPlayer current=player;
        NavigableMap<Integer,TrackSelectionOverride> choices=videoQualities(current.getCurrentTracks());
        if(choices.size()<2)return;
        TubeUi.Menu menu=ui.new Menu("Calidad del video",null);
        menu.add(qualityHeight==0?"✓ Automática":"Automática",PLAY,()->{
            if(player==current)applyVideoQuality(0,null);
        });
        List<Integer> heights=new ArrayList<>(choices.keySet());
        if(heights.size()>5){
            // Keep the lowest four choices and the highest to fit the TV dialog.
            heights.subList(4,heights.size()-1).clear();
        }
        for(int height:heights)menu.add((height==qualityHeight?"✓ ":"")+height+"p",PLAY,()->{
            if(player==current)applyVideoQuality(height,choices.get(height));
        });
        menu.show();
    }
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final Runnable checkpoint=new Runnable(){
        @Override public void run(){
            if(player!=null&&player.isPlaying()){
                record(false);timer.postDelayed(this,15000);
            }
        }
    };
    private void record(boolean end){
        if(player==null||playing==null||!started)return;
        library.record(playing,player.getCurrentPosition(),player.getDuration(),
            playing.optBoolean("live")||player.isCurrentMediaItemLive(),end||player.getPlaybackState()==Player.STATE_ENDED);
    }
    private void playbackMenu(){
        if(kids||busy)return;
        TubeUi.Menu menu=ui.new Menu("Reproducción",null);
        menu.add("Cola de reproducción",MORE,this::showQueue);
        menu.add(queue.autoplay()?"Reproducción automática: sí":"Reproducción automática: no",PLAY,()->{
            queue.setAutoplay(!queue.autoplay());
            playbackMenu();
        });
        menu.add("Ajustes de subtítulos",TOOLS,this::captionSettings);
        menu.show();
    }
    private void showQueue(){
        if(!kids&&!busy)show("Cola de reproducción",QUEUE,queue.items());
    }
    private void editQueue(JSONObject item){
        if(kids||busy)return;
        int index=queue.index(item);
        if(index<0){
            status.setText(queue.add(item)?"Video agregado a la cola":"La cola está llena");
            return;
        }
        TubeUi.Menu menu=ui.new Menu("Cola de reproducción",null);
        if(index>0)menu.add("Mover hacia arriba",MORE,()->moveQueued(item,-1));
        if(index+1<queue.items().size())menu.add("Mover hacia abajo",MORE,()->moveQueued(item,1));
        menu.add("Quitar de la cola",REMOVE,()->{
            queue.remove(item);
            if(tab==QUEUE)showQueue();
            else status.setText("Video quitado de la cola");
        });
        menu.show();
    }
    private void moveQueued(JSONObject item,int offset){
        queue.move(item,offset);
        if(tab==QUEUE){
            showQueue();
            grid.setSelection(queue.index(item));
        }
        editQueue(item);
    }
    private void captionSettings(){
        if(kids||busy)return;
        TubeUi.Menu menu=ui.new Menu("Ajustes de subtítulos",null);
        int size=captionPrefs.getInt("size",1);
        int background=captionPrefs.getInt("background",1);
        int language=captionPrefs.getInt("language",0);
        menu.add("Tamaño: "+new String[]{"Chico","Mediano","Grande"}[size],TOOLS,
            ()->captionOption("Tamaño","size",size,"Chico","Mediano","Grande"));
        menu.add("Fondo: "+new String[]{"Transparente","Oscuro","Negro"}[background],TOOLS,
            ()->captionOption("Fondo","background",background,"Transparente","Oscuro","Negro"));
        menu.add("Idioma: "+new String[]{"Del dispositivo","Español","Inglés"}[language],TOOLS,
            ()->captionOption("Idioma preferido","language",language,"Del dispositivo","Español","Inglés"));
        menu.show();
    }
    private void captionOption(String title,String key,int selected,String... labels){
        TubeUi.Menu menu=ui.new Menu(title,null);
        for(int i=0;i<labels.length;i++){
            int choice=i;
            menu.add((i==selected?"✓ ":"")+labels[i],TOOLS,()->{
                captionPrefs.edit().putInt(key,choice).apply();
                captionSettings();
            });
        }
        menu.show();
    }
    private void applyCaptionSettings(){
        if(kids)return;
        SubtitleView subtitles=video.getSubtitleView();
        if(subtitles!=null){
            int size=captionPrefs.getInt("size",1);
            if(captionPrefs.contains("size")){
                subtitles.setApplyEmbeddedFontSizes(false);
                subtitles.setFractionalTextSize(new float[]{0.042f,0.0533f,0.070f}[size]);
            }
            if(captionPrefs.contains("background")){
                int bg=new int[]{0,0xbe000000,0xff000000}[captionPrefs.getInt("background",1)];
                subtitles.setStyle(new CaptionStyleCompat(0xffffffff,bg,0,
                    CaptionStyleCompat.EDGE_TYPE_OUTLINE,0xff000000,null));
            }
        }
        int language=captionPrefs.getInt("language",0);
        if(language!=0)player.setTrackSelectionParameters(player.getTrackSelectionParameters()
            .buildUpon().setPreferredTextLanguage(language==1?"es":"en").build());
    }
    private void finishQueuedVideo(){
        if(kids||session.locked()||playing==null)return;
        JSONObject next=queue.remove(playing);
        if(next==null||!queue.autoplay())return;
        ExoPlayer finished=player;
        timer.post(()->{
            if(player!=finished||!active||session.locked()||isFinishing())return;
            stopVideo();
            resolve(next,library.position(next));
        });
    }
    private void options(JSONObject item){
        if(!permitted(item))return;
        String id=item.optString("videoId"),channel=item.optString("channelId");
        android.content.SharedPreferences saved=getSharedPreferences(kids?"tube-kids-saved":"tube-saved",0);
        boolean marked=saved.contains(id);
        TubeUi.Menu menu=ui.new Menu("Opciones del video",item);
        long start=library.position(item);
        menu.add(start>0?"Continuar en "+TubeUi.time(start):"Reproducir",PLAY,()->resolve(item,start));
        if(start>0)menu.add("Desde el principio",REFRESH,()->resolve(item,0));
        if(!kids)menu.add(queue.index(item)>=0?"Administrar en la cola":"Agregar a la cola",MORE,()->editQueue(item));
        if(tab==QUEUE){menu.show();return;}
        if(!kids)menu.add(library.follows(channel)?"Dejar de seguir":"Suscribirme",FOLLOW,()->follow(item));
        menu.add(kids?(marked?"Quitar de favoritos":"Agregar a favoritos"):(marked?"Quitar de guardados":"Guardar para después"),marked?REMOVE:SAVE,()->{
            if(marked)saved.edit().remove(id).apply();else saved.edit().putString(id,item.toString()).apply();
            if(tab==BOOKMARKS)saved();
            else status.setText(marked?"Video eliminado de guardados":"Video guardado");
        });
        if(kids){menu.show();return;}
        menu.add("Videos relacionados",MORE,()->list("Relacionados",DETAIL,()->plugin.suggestions(id)));
        if(!channel.isEmpty())menu.add("Ver canal",CHANNEL,()->list(item.optString("author"),DETAIL,()->plugin.channelVideos(channel)));
        menu.show();
    }
    private void play(JSONObject stream,JSONObject source,long start,int requestedHeight){
        if(!permitted(source))return;
        String id=source.optString("videoId");
        if(kids&&(!id.equals(stream.optString("videoId"))||"live".equals(stream.optString("quality")))){
            status.setText("Este video no está disponible en Kids.");return;
        }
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
            selection=Math.max(0,items.indexOf(source));
            playing=source;started=false;
            video=new PlayerView(this);video.setShowSubtitleButton(!captions.isEmpty());
            FrameLayout frame=new FrameLayout(this);
            frame.addView(video,-1,-1);
            LinearLayout controls=ui.stack(true);
            FrameLayout.LayoutParams controlsPosition=new FrameLayout.LayoutParams(px(170),-2,Gravity.TOP|Gravity.END);
            controlsPosition.setMargins(0,px(16),px(24),0);
            frame.addView(controls,controlsPosition);
            TextView quality=ui.button(controls,"Calidad",TOOLS,this::chooseVideoQuality);
            quality.setVisibility(View.GONE);
            qualityHeight=requestedHeight;
            video.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener) visibility->{
                boolean show=visibility==View.VISIBLE&&player!=null&&videoQualities(player.getCurrentTracks()).size()>1;
                quality.setVisibility(show?View.VISIBLE:View.GONE);
            });
            player=new ExoPlayer.Builder(this).setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(this,http))).build();
            player.addListener(new Player.Listener(){
                @Override public void onIsPlayingChanged(boolean value){
                    timer.removeCallbacks(checkpoint);
                    if(value){started=true;record(false);timer.postDelayed(checkpoint,15000);}
                    else record(false);
                }
                @Override public void onPlaybackStateChanged(int state){
                    if(kids&&state==Player.STATE_READY&&player!=null&&player.isCurrentMediaItemLive()){
                        stopVideo();status.setText("Los vivos están desactivados en Kids.");return;
                    }
                    if(state==Player.STATE_ENDED){
                        record(true);
                        finishQueuedVideo();
                    }
                }
                private boolean qualityPending=requestedHeight>0;
                @Override public void onTracksChanged(Tracks tracks){
                    if(player==null||video==null)return;
                    NavigableMap<Integer,TrackSelectionOverride> choices=videoQualities(tracks);
                    if(qualityPending&&!choices.isEmpty()){
                        qualityPending=false;
                        Map.Entry<Integer,TrackSelectionOverride> entry=choices.floorEntry(requestedHeight);
                        if(entry!=null)applyVideoQuality(entry.getKey(),entry.getValue());
                        else qualityHeight=0;
                    }
                    quality.setVisibility(choices.size()>1&&video.isControllerFullyVisible()?View.VISIBLE:View.GONE);
                }
                @Override public void onPlayerError(PlaybackException error){
                    if(player==null||playing!=source)return;
                    boolean live=source.optBoolean("live")||player.isCurrentMediaItemLive();
                    long position=live?0:Math.max(0,started?player.getCurrentPosition():start);
                    Format format=player.getVideoFormat();
                    int height=qualityHeight;
                    Integer lower=format!=null?videoQualities(player.getCurrentTracks()).lowerKey(format.height):null;
                    stopVideo();
                    offerRetry(source,position,height,"Se interrumpió el video",lower);
                }
            });
            video.setPlayer(player);
            applyCaptionSettings();
            // Register after PlayerView so the cleaned cues are the last ones drawn.
            player.addListener(new Player.Listener(){
                @Override public void onCues(CueGroup group){
                    if(video!=null&&video.getSubtitleView()!=null)
                        video.getSubtitleView().setCues(TubeCaptions.clean(group.cues));
                }
            });
            setContentView(frame);video.requestFocus();
            if(start>0)player.setMediaItem(item.build(),start);
            else player.setMediaItem(item.build());
            player.prepare();player.play();
        }catch(Exception e){
            stopVideo();
            offerRetry(source,start,requestedHeight,"Formato de video no disponible",null);
        }
    }
    private void stopVideo(){
        timer.removeCallbacks(checkpoint);record(false);
        started=false;playing=null;
        if(player!=null){
            ExoPlayer previous=player;
            player=null;
            previous.release();
        }
        if(video!=null){
            video.setPlayer(null);video=null;
            if(isFinishing()||isDestroyed())return;
            setContentView(root);
            if(tab==QUEUE)showQueue();
            else if(tab==HISTORY||tab==CONTINUE)history(tab==CONTINUE);
            else ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
            if(!items.isEmpty()){
                int index=Math.min(selection,items.size()-1);
                grid.requestFocus();grid.setSelection(index);feature(index);
            }
            count();
        }
    }
    @Override protected void onResume(){super.onResume();active=true;}
    @Override protected void onPause(){active=false;record(false);if(player!=null)player.pause();super.onPause();}
    @Override public void onBackPressed(){if(video!=null)stopVideo();
        else if(openedSearchChannel&&!busy)showSearch(true);
        else if(grid!=null&&grid.hasFocus())currentTab().requestFocus();
        else if(kids)leaveKids();
        else super.onBackPressed();}
    @Override protected void onDestroy(){timer.removeCallbacks(tick);stopVideo();images.close();super.onDestroy();}
}
