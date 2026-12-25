package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.media3.ui.PlayerView;
import com.infomak.moai.contract.PluginChannel;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final int CALIBRATE=40;
    private static final String PREFS="moai_lite_preferences",PREF_ADULT="adult_content_enabled";
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ThreadPoolExecutor browserWorker=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(1),new ThreadPoolExecutor.DiscardOldestPolicy());
    private final ThreadPoolExecutor guideWorker=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(1),new ThreadPoolExecutor.DiscardOldestPolicy());
    private int browserRequest,guideRequest;
    private final List<PluginChannel> all=new ArrayList<>();
    private List<PluginChannel> visible=Collections.emptyList();
    private final ImageLoader images=new ImageLoader();
    private ChannelAdapter channels;
    private BrowseStrip countries,categories;
    private LivePanel live;
    private GridView grid;

    private FavoritesStrip favoritesStrip;
    private TextView status,empty,previewTitle,previewInfo;
    private SearchView search;
    private Button menu,back,previewFavorite,home,favorites,watch;
    private PreviewPlayback preview;
    private boolean adult,loadStarted,loaded,changingView,autoStart;
    private String selectedCountry=null,selectedCategory="Todos",pendingQuery="";
    private int pendingPosition;
    private boolean resumed;
    private AlertDialog updateDialog;
    private final Runnable updateReady=this::showUpdateNotice;
    private void showUpdateNotice(){
        AppUpdates updates=AppUpdates.get(this);AppRelease release=updates.pendingRelease();
        if(!resumed||isFinishing()||isDestroyed()||release==null)return;
        String notice=updates.readyToInstall()
            ?"La actualización ya se descargó y verificó. Podés instalarla conservando tus favoritos, juegos y ajustes."
            :"Hay una nueva versión de MOAI. Se descarga en segundo plano; podés seguir usando los canales mientras tanto.";
        if(updateDialog!=null&&updateDialog.isShowing()){
            updateDialog.setTitle("MOAI "+release.version+" disponible");updateDialog.setMessage(notice);return;
        }
        if(!updates.claimPrompt())return;
        updateDialog=new AlertDialog.Builder(this).setTitle("MOAI "+release.version+" disponible")
            .setMessage(notice)
            .setPositiveButton("Ver actualización",(d,w)->startActivity(new Intent(this,AppUpdateActivity.class)))
            .setNegativeButton("Más tarde",(d,w)->updates.later()).create();
        updateDialog.setOnDismissListener(d->updateDialog=null);updateDialog.show();
    }

    @Override protected void onCreate(Bundle state){
        if(!ActivationState.activated(this)){super.onCreate(state);ActivationActivity.open(this);return;}
        if(new KidsSession(this).locked()){
            super.onCreate(state);
            startActivity(new Intent(this,TubeActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();return;
        }
        autoStart=state==null&&AppOptions.prefs(this).getBoolean("start_last",false);
        if(state==null&&PinGate.configured(this))AppOptions.adult(this,false);
        if(state==null)Appearance.launch(this);
        Appearance.theme(this);super.onCreate(state);
        ScreenCalibration.fullscreen(this);setContentView(R.layout.activity_main);
        ScreenCalibration.apply(this,findViewById(R.id.safeArea));
        live=findViewById(R.id.channelPanel);
        status=findViewById(R.id.statusText);
        empty=findViewById(R.id.emptyText);search=findViewById(R.id.searchView);
        grid=findViewById(R.id.channelGrid);countries=findViewById(R.id.navigationList);categories=findViewById(R.id.categoryStrip);
        menu=findViewById(R.id.menuButton);back=findViewById(R.id.countriesButton);
        home=findViewById(R.id.homeButton);favorites=findViewById(R.id.favoritesButton);watch=findViewById(R.id.watchButton);
        previewTitle=findViewById(R.id.previewTitle);previewInfo=findViewById(R.id.previewInfo);
        previewFavorite=findViewById(R.id.previewFavorite);
        preview=new PreviewPlayback(this,findViewById(R.id.previewPlayer),findViewById(R.id.previewStatus));
        preview.setLiveListener(playing->{
            findViewById(R.id.liveBadge).setVisibility(playing?View.VISIBLE:View.GONE);
            findViewById(R.id.liveLabel).setVisibility(playing&&getResources().getConfiguration().screenHeightDp>=480?View.VISIBLE:View.GONE);
            findViewById(R.id.previewStatus).setVisibility(playing?View.GONE:View.VISIBLE);
        });
        applyAppearance();
        favoritesStrip=new FavoritesStrip(this,live,images,new FavoritesStrip.Listener(){
            public void preview(PluginChannel c){previewChannel(c,false);}
            public void open(PluginChannel c,List<PluginChannel> queue){MainActivity.this.open(c,queue);}
            public void changed(){refreshFavorites();}
        });
        previewFavorite.setOnKeyListener((v,key,event)->{if(event.getAction()==KeyEvent.ACTION_DOWN&&key==KeyEvent.KEYCODE_DPAD_DOWN){favoritesStrip.focusFirst();return true;}return false;});
        adult=getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean(PREF_ADULT,false);
        if(state!=null){selectedCountry=state.getString("country");selectedCategory=state.getString("category","Todos");pendingQuery=state.getString("query","");pendingPosition=state.getInt("position",0);}
        channels=new ChannelAdapter(this,images);
        grid.setAdapter(channels);grid.setEmptyView(empty);
        countries.configure(true,new BrowseStrip.Listener(){
            public void choose(String country){chooseCountry(country);}
            public void hide(String country){if(CountryCatalog.ALL.equals(country))return;new AlertDialog.Builder(MainActivity.this).setTitle(country).setItems(new String[]{"Ocultar país"},(d,w)->{AppOptions.hide(MainActivity.this,"hidden_countries",country);rebuild(false);}).setNegativeButton("Cancelar",null).show();}
            public void down(){if(categories.getVisibility()==View.VISIBLE)categories.focusSelected();else live.favoriteTitle.requestFocus();}
        });
        categories.configure(false,new BrowseStrip.Listener(){
            public void choose(String category){selectedCategory=category;rebuild(true);}
            public void hide(String category){}
            public void down(){live.favoriteTitle.requestFocus();}
        });
        grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(!changingView&&grid.hasFocus()&&pos>=0&&pos<channels.getCount())previewChannel(channels.getItem(pos),false);}
            public void onNothingSelected(AdapterView<?> p){}
        });
        grid.setOnItemClickListener((parent,view,position,id)->{
            open(channels.getItem(position));
        });
        grid.setOnItemLongClickListener((parent,view,position,id)->{
            PluginChannel c=channels.getItem(position);
            new AlertDialog.Builder(this).setTitle(c.getNombre()).setItems(new String[]{new ChannelMemory(this).favorite(c.getId())?"Quitar de Favoritos":"Agregar a Favoritos","Ocultar canal","Ver programación"},(d,w)->{
                if(w==0){new ChannelMemory(this).toggle(c);refreshFavorites();}
                else if(w==1){AppOptions.hide(this,"hidden_channels",c.getId());rebuild(false);}
                else new AlertDialog.Builder(this).setTitle(c.getNombre()).setMessage(EpgStore.summary(this,c)).setPositiveButton("Cerrar",null).show();
            }).setNegativeButton("Cancelar",null).show();return true;
        });
        findViewById(R.id.tubeButton).setOnClickListener(v->startActivity(new Intent(this,TubeActivity.class)));
        findViewById(R.id.arcadeButton).setOnClickListener(v->startActivityForResult(new Intent(this,ArcadeHubActivity.class),70));
        menu.setOnClickListener(v->showMenu());back.setOnClickListener(v->countries.focusSelected());
        home.setOnClickListener(v->showDashboard());favorites.setOnClickListener(v->showCollection("favorites"));
        watch.setOnClickListener(v->{if(preview.current()!=null){List<PluginChannel> queue=browserChannels();boolean included=false;for(PluginChannel c:queue)if(c.getId().equals(preview.current().getId())){included=true;break;}open(preview.current(),included?queue:visibleChannels());}});
        findViewById(R.id.searchButton).setOnClickListener(v->{
            if(MoaiKeyboard.enabled(this)){channelKeyboard();return;}
            search.setVisibility(search.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);if(search.getVisibility()==View.VISIBLE)search.requestFocus();else{search.setQuery("",false);focusGrid();}});
        previewFavorite.setOnClickListener(v->{if(preview.current()!=null){new ChannelMemory(this).toggle(preview.current());refreshFavorites();}});
        search.setOnQueryTextListener(new SearchView.OnQueryTextListener(){
            public boolean onQueryTextSubmit(String q){rebuild(true);return true;}
            public boolean onQueryTextChange(String q){if(!changingView)filter();return true;}
        });
        grid.setOnKeyListener((v,key,event)->{
            if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;
            int columns=grid.getNumColumns(),position=grid.getSelectedItemPosition();
            if(key==KeyEvent.KEYCODE_DPAD_LEFT&&position%columns==0){countries.focusSelected();return true;}
            if(key==KeyEvent.KEYCODE_DPAD_RIGHT&&(position%columns==columns-1||position==grid.getCount()-1)&&previewFavorite.isEnabled()){if(position>=0&&position<channels.getCount())previewChannel(channels.getItem(position),false);previewFavorite.requestFocus();return true;}
            if(key==KeyEvent.KEYCODE_DPAD_UP&&position<columns){if(search.getVisibility()==View.VISIBLE)search.requestFocus();else favoritesStrip.focusFirst();return true;}

            return false;
        });
        if(state==null?!autoStart:state.getBoolean("dashboard",true))showDashboard();
        rebuild(false);
        if(ScreenCalibration.configured(this))load();
        else if(state==null)startActivityForResult(new Intent(this,CalibrationActivity.class),CALIBRATE);
    }
    private HomeView dashboard;
    private boolean atHome(){return dashboard!=null&&dashboard.getVisibility()==View.VISIBLE;}
    private void showDashboard(){
        autoStart=false;
        clearPreview();
        findViewById(R.id.safeArea).setVisibility(View.GONE);
        if(dashboard==null){
            dashboard=new HomeView(this,this::navigate);
            addContentView(dashboard,new ViewGroup.LayoutParams(-1,-1));
        }
        dashboard.setVisibility(View.VISIBLE);
        ScreenCalibration.apply(this,dashboard);
        if(resumed)dashboard.start();
        dashboard.post(()->{if(atHome())dashboard.focusHome();});
    }
    private void navigate(String section){
        if(new KidsSession(this).locked()){
            startActivity(new Intent(this,TubeActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));return;
        }
        switch(section){
            case "favorites":
            case "countries":
                dashboard.stop();dashboard.setVisibility(View.GONE);
                findViewById(R.id.safeArea).setVisibility(View.VISIBLE);
                if(section.equals("favorites"))showCollection("favorites");
                else chooseCountry(SidebarAdapter.collection(selectedCountry)?null:selectedCountry);
                break;
            case "settings":showMenu();break;
            case "weather":startActivity(new Intent(this,WeatherForecastActivity.class));break;
            case "continueTube":
                showContinueTubeOptions();
                break;
            case "YouTube":
            case "MOAI Kids":startActivity(new Intent(this,TubeActivity.class).putExtra("openKids",section.equals("MOAI Kids")));break;
            case "Arcade":startActivityForResult(new Intent(this,ArcadeHubActivity.class),70);break;
            case "Dreamcast":startActivity(new Intent(this,MoaiFlycastNativeActivity.class));break;
        }
    }
    private void showContinueTubeOptions(){
        org.json.JSONObject video=dashboard.unfinishedVideo;
        if(video==null)return;
        String id=video.optString("videoId");
        TubeUi ui=new TubeUi(this,images);
        TubeUi.Menu menu=ui.new Menu("Seguir viendo",video);
        menu.add("Continuar en "+TubeUi.time(video.optLong("resumeMs")),TubeUi.PLAY,
            ()->openPendingVideo(id,false));
        menu.add("Empezar de nuevo",TubeUi.REFRESH,()->openPendingVideo(id,true));
        menu.add("Quitar de pendientes",TubeUi.REMOVE,()->{
            if(new KidsSession(this).locked())return;
            new TubeLibrary(this).dismissPending(id);
            dashboard.refreshContinueTube();
        });
        menu.show();
    }
    private void openPendingVideo(String id,boolean restart){
        if(new KidsSession(this).locked())return;
        startActivity(new Intent(this,TubeActivity.class).putExtra(TubeActivity.RESUME_VIDEO,id)
            .putExtra(TubeActivity.RESTART_VIDEO,restart));
    }
    private void load(){
        if(loadStarted)return;loadStarted=true;status.setText("Actualizando canales…");
        CrashReport.step(this,"Catálogo: iniciando carga de extensiones");
        worker.execute(()->{
            try{
                SourceManager manager=((MoaiLiteApp)getApplication()).getPluginManager();
                List<PluginChannel> list=manager.updateAndLoad();
                CrashReport.step(this,"Catálogo recibido: "+list.size()+" canales; preparando pantalla");
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    all.clear();all.addAll(list);loaded=true;
                    if(!atHome()&&!manager.getWarning().isEmpty())new AlertDialog.Builder(this).setTitle("Extensiones").setMessage(manager.getWarning()).setPositiveButton("Continuar",null).show();
                    changingView=true;search.setQuery(pendingQuery,false);changingView=false;
                    rebuild(selectedCountry!=null);
                });
            }catch(Exception error){runOnUiThread(()->{if(!isDestroyed()){status.setText("No se pudo cargar la lista");empty.setText("Volvé a abrir MOAI Lite Deluxe para reintentar.");}});}
        });
    }
    private void chooseCountry(String country){
        CrashReport.step(this,"Entrando a "+country);
        selectedCountry=country;selectedCategory="Todos";
        changingView=true;search.setQuery("",false);search.clearFocus();changingView=false;
        rebuild(true);
    }
    private void rebuild(boolean focus){
        final int request=++browserRequest;
        final List<PluginChannel> snapshot=new ArrayList<>(all);
        final String country=selectedCountry,category=selectedCategory,query=search.getQuery().toString();
        final boolean showAdult=adult,ready=loaded;
        status.setText(ready?"Preparando canales…":"Cargando canales…");
        browserWorker.execute(()->{
            try{
                BrowserData data=BrowserData.build(this,snapshot,showAdult,ready,country,category,query);
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed()||request!=browserRequest)return;
                    visible=data.visible;selectedCountry=data.country;selectedCategory=data.category;
                    live.bind(ready, data.channels.size(), SidebarAdapter.collection(selectedCountry)
                        ? SidebarAdapter.heading(selectedCountry).replace("♥ Favoritos","Tus Favoritos") : "TV EN VIVO");
                    changingView=true;
                    countries.setItems(data.countries,selectedCountry);categories.setItems(data.categories,selectedCategory);
                    channels.setFavorites(data.favorites);channels.setItems(data.channels);
                    categories.setVisibility(data.categories.isEmpty()?View.GONE:View.VISIBLE);
                    home.setSelected(CountryCatalog.ALL.equals(selectedCountry));back.setSelected(!SidebarAdapter.collection(selectedCountry)&&!CountryCatalog.ALL.equals(selectedCountry));favorites.setSelected(SidebarAdapter.FAVORITES.equals(selectedCountry));
                    favoritesStrip.setChannels(data.favorites);
                    changingView=false;
                    if(ready)status.setText(selectedCountry==null?data.countryCount+" países disponibles":channels.getCount()+" canales · "+selectedCategory);
                    empty.setText(!ready?"Cargando canales…":selectedCountry==null?"Elegí un país arriba":"No hay canales para esta búsqueda.");
                    if(preview.current()!=null){boolean keep=false;for(PluginChannel c:data.channels)if(c.getId().equals(preview.current().getId())){keep=true;break;}if(!keep)for(PluginChannel c:data.favorites)if(c.getId().equals(preview.current().getId())){keep=true;break;}if(!keep)clearPreview();}
                    updatePreviewButtons();
                    if(!atHome()&&(focus||preview.current()==null&&!data.channels.isEmpty()))focusGrid();
                    if(ready)CrashReport.step(this,"Lista preparada: "+(selectedCountry==null?"Países":selectedCountry)+" · "+channels.getCount()+" canales");
                    if(ready&&autoStart){autoStart=false;if(AppOptions.prefs(this).getBoolean("start_last",false)){
                        List<PluginChannel> recent=new ChannelMemory(this).read("recent");
                        if(!recent.isEmpty())for(PluginChannel c:visible)if(c.getId().equals(recent.get(0).getId())){open(c);break;}
                    }}
                });
            }catch(Exception error){runOnUiThread(()->{if(!isDestroyed()&&request==browserRequest)status.setText("No se pudo preparar la lista: "+error.getClass().getSimpleName());});}
        });
    }
    private static final int CHANNEL_VOICE=719;
    private void channelKeyboard(){
        MoaiKeyboard.search(this,"Buscar canales",search.getQuery().toString(),()->{
            try{
                Intent intent=TubeActivity.voiceIntent().putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,"¿Qué canal querés buscar?");
                startActivityForResult(intent,CHANNEL_VOICE);
            }catch(android.content.ActivityNotFoundException|SecurityException e){
                android.widget.Toast.makeText(this,"Reconocimiento de voz no disponible",android.widget.Toast.LENGTH_SHORT).show();
                channelKeyboard();
            }
        },this::applyChannelQuery);
    }
    private void applyChannelQuery(String value){
        changingView=true;
        search.setQuery(value.trim(),false);
        search.setVisibility(View.GONE);
        changingView=false;
        rebuild(true);
    }
    private void filter(){rebuild(false);}
    private void previewChannel(PluginChannel c,boolean immediate){
        if(atHome())return;
        final int request=++guideRequest;
        final String label=CountryCatalog.country(c)+" · "+CountryCatalog.category(c);
        previewTitle.setText(c.getNombre());previewInfo.setText(label);images.load(c.getLogo(),findViewById(R.id.previewLogo));
        preview.select(c,immediate);updatePreviewButtons();
        guideWorker.execute(()->{
            String info=EpgStore.summary(this,c);
            runOnUiThread(()->{if(!isDestroyed()&&request==guideRequest){previewInfo.setContentDescription(label+". "+info);if(info!=null&&!info.contains("sin datos")&&!info.trim().isEmpty())previewInfo.setText(label+" · "+info);}});
        });
    }
    private void clearPreview(){guideRequest++;preview.clear();previewTitle.setText("Vista previa");previewInfo.setText("Seleccioná un canal para ver su señal en vivo.");((ImageView)findViewById(R.id.previewLogo)).setImageResource(R.drawable.ic_channel);updatePreviewButtons();}
    private void updatePreviewButtons(){
        PluginChannel c=preview.current();previewFavorite.setEnabled(c!=null);watch.setEnabled(c!=null);
        boolean saved=c!=null&&new ChannelMemory(this).favorite(c.getId());
        previewFavorite.setText(saved?"♥":"♡");
        previewFavorite.setContentDescription(c==null?"Seleccioná un canal":(saved?"Quitar de Favoritos: ":"Agregar a Favoritos: ")+c.getNombre());
    }
    private void focusGrid(){if(grid.getCount()>0){search.clearFocus();grid.requestFocus();grid.setSelection(0);previewChannel(channels.getItem(0),false);}else countries.focusSelected();}
    private void showMenu(){
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20),dp(12),dp(20),dp(12));
        Button screen=new Button(this);screen.setText("Pantalla y apariencia");screen.setAllCaps(false);
        screen.setBackgroundResource(R.drawable.control_selector);screen.setTextColor(Color.WHITE);
        panel.addView(screen,new LinearLayout.LayoutParams(-1,dp(52)));
        Switch toggle=new Switch(this);toggle.setText("Mostrar canales para adultos");
        toggle.setTextColor(Color.WHITE);toggle.setPadding(dp(12),dp(8),dp(12),dp(8));
        toggle.setBackgroundResource(R.drawable.control_selector);toggle.setChecked(adult);
        LinearLayout.LayoutParams toggleParams=new LinearLayout.LayoutParams(-1,dp(64));toggleParams.topMargin=dp(12);
        panel.addView(toggle,toggleParams);
        ScrollView menuScroll=new ScrollView(this);menuScroll.addView(panel);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Menú").setView(menuScroll)
            .setNegativeButton("Cerrar",(d,which)->{}).create();
        Button tools=new Button(this);tools.setText("Canales, extensiones y copias");tools.setAllCaps(false);panel.addView(tools,new LinearLayout.LayoutParams(-1,dp(52)));tools.setOnClickListener(v->{dialog.dismiss();startActivityForResult(new Intent(this,ToolsActivity.class),43);});
        Button updates=new Button(this);updates.setText("Actualizaciones de MOAI");updates.setAllCaps(false);Appearance.arcadeControl(updates);panel.addView(updates,new LinearLayout.LayoutParams(-1,dp(52)));updates.setOnClickListener(v->{dialog.dismiss();startActivity(new Intent(this,AppUpdateActivity.class));});
        Button weather=new Button(this);weather.setText("Hora y clima");weather.setAllCaps(false);panel.addView(weather,new LinearLayout.LayoutParams(-1,dp(52)));weather.setOnClickListener(v->{dialog.dismiss();startActivity(new Intent(this,WeatherSettingsActivity.class));});
        Button guide=new Button(this);guide.setText("Guía de programación");guide.setAllCaps(false);panel.addView(guide,new LinearLayout.LayoutParams(-1,dp(52)));guide.setOnClickListener(v->{dialog.dismiss();ToolsActivity.guide(this,visibleChannels());});
        for(String key:new String[]{"favorites","recent"}){
            Button list=new Button(this);list.setText(key.equals("favorites")?"♥ Favoritos":"Últimos vistos");list.setAllCaps(false);
            list.setBackgroundResource(R.drawable.control_selector);list.setTextColor(Color.WHITE);
            panel.addView(list,0,new LinearLayout.LayoutParams(-1,dp(52)));
            list.setOnClickListener(v->{dialog.dismiss();showCollection(key);});
        }
        screen.setOnClickListener(v->{
            dialog.dismiss();startActivityForResult(new Intent(this,AppearanceActivity.class),42);
        });
        final boolean[] adjusting={false};
        toggle.setOnCheckedChangeListener((v,checked)->{
            if(adjusting[0])return;
            if(!checked){adult=false;AppOptions.adult(this,false);rebuild(false);return;}
            adjusting[0]=true;toggle.setChecked(false);adjusting[0]=false;
            PinGate.require(this,()->{adult=true;AppOptions.adult(this,true);adjusting[0]=true;toggle.setChecked(true);adjusting[0]=false;rebuild(false);});
        });
        dialog.setOnDismissListener(d->menu.requestFocus());
        Button report=new Button(this);report.setText("Informe del último cierre");report.setAllCaps(false);
        panel.addView(report,new LinearLayout.LayoutParams(-1,dp(52)));
        report.setOnClickListener(v->{dialog.dismiss();CrashReport.show(this,false);});
        dialog.setOnShowListener(d->screen.requestFocus());
        for(int i=0;i<panel.getChildCount();i++)if(panel.getChildAt(i) instanceof TextView)Appearance.control((TextView)panel.getChildAt(i));
        dialog.show();
    }
    private void applyAppearance(){
        findViewById(R.id.safeArea).setBackground(Appearance.backgroundDrawable(this));
        findViewById(R.id.mainHeader).setBackgroundColor(android.graphics.Color.TRANSPARENT);
        status.setTextColor(Appearance.secondary(this));
        ((TextView)findViewById(R.id.brandTitle)).setTextColor(Appearance.text(this));
        empty.setTextColor(Appearance.text(this));Appearance.control(menu);Appearance.control(back);Appearance.control(home);Appearance.control(favorites);Appearance.control(watch);Appearance.control((TextView)findViewById(R.id.searchButton));
        search.setBackground(Appearance.selector(this));Appearance.texts(search,Appearance.text(this));
        tintSearch(search);
        Appearance.heart(previewFavorite);
        for(int id:new int[]{R.id.previewTitle,R.id.previewInfo,R.id.browseHint})((TextView)findViewById(id)).setTextColor(Appearance.text(this));
        Appearance.tab((TextView)findViewById(R.id.tubeButton));
        Appearance.tab(home);Appearance.tab(back);Appearance.tab(favorites);Appearance.tab((TextView)findViewById(R.id.arcadeButton));
        findViewById(R.id.previewPanel).setBackgroundColor(android.graphics.Color.TRANSPARENT);
        android.text.SpannableString badge=new android.text.SpannableString("●  EN VIVO");badge.setSpan(new android.text.style.ForegroundColorSpan(0xfff33136),0,1,0);((TextView)findViewById(R.id.liveBadge)).setText(badge);
        ((TextView)findViewById(R.id.previewStatus)).setTextColor(android.graphics.Color.WHITE);
        findViewById(R.id.previewDetails).setBackgroundColor(Appearance.surface(this));
        ((TextView)findViewById(R.id.previewInfo)).setTextColor(Appearance.secondary(this));
        Appearance.tab(menu);Appearance.tab((TextView)findViewById(R.id.searchButton));
        configureHeader();compactLayout();
        Typography.apply(findViewById(R.id.safeArea));
    }
    private void configureHeader(){HeaderLayout.apply(this);}
    private void compactLayout(){
        if(getResources().getConfiguration().screenHeightDp>=480)return;
        for(int id:new int[]{R.id.mainHeader,R.id.browseHint}){
            View v=findViewById(id);ViewGroup.LayoutParams size=v.getLayoutParams();size.height=dp(id==R.id.mainHeader?48:24);v.setLayoutParams(size);
        }
        previewTitle.setTextSize(16);previewInfo.setTextSize(11);
        findViewById(R.id.statusText).setVisibility(View.GONE);findViewById(R.id.liveLabel).setVisibility(View.GONE);
        ViewGroup.LayoutParams details=findViewById(R.id.previewDetails).getLayoutParams();details.height=dp(56);findViewById(R.id.previewDetails).setLayoutParams(details);
        ViewGroup.LayoutParams logo=findViewById(R.id.previewLogo).getLayoutParams();logo.width=dp(38);findViewById(R.id.previewLogo).setLayoutParams(logo);
        grid.setNumColumns(getResources().getConfiguration().screenWidthDp<800?2:3);
        LinearLayout panel=findViewById(R.id.previewPanel);ViewGroup parent=(ViewGroup)panel.getParent();int index=parent.indexOfChild(panel);ViewGroup.LayoutParams slot=panel.getLayoutParams();parent.removeView(panel);
        ScrollView scrolling=new ScrollView(this);scrolling.setFillViewport(false);scrolling.setVerticalScrollBarEnabled(false);parent.addView(scrolling,index,slot);scrolling.addView(panel,new ScrollView.LayoutParams(-1,-2));
        View shell=findViewById(R.id.previewShell);LinearLayout.LayoutParams shellSize=(LinearLayout.LayoutParams)shell.getLayoutParams();shellSize.weight=0;int available=getResources().getConfiguration().screenHeightDp-Math.round(ScreenCalibration.vertical(this)*2/getResources().getDisplayMetrics().density)-48-10-24-6;
        int natural=Math.max(120,(int)((getResources().getConfiguration().screenWidthDp-54)*.50*9/16))+56;
        shellSize.height=dp(Math.min(natural,Math.max(130,available-52)));shell.setLayoutParams(shellSize);
    }
    private void tintSearch(View v){
        if(v instanceof ImageView)((ImageView)v).setColorFilter(Appearance.text(this));
        if(v instanceof EditText)((EditText)v).setHintTextColor(Appearance.text(this));
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)tintSearch(((ViewGroup)v).getChildAt(i));
    }
    private void showCollection(String key){chooseCountry(key.equals("favorites")?SidebarAdapter.FAVORITES:SidebarAdapter.RECENT);}
    private List<PluginChannel> browserChannels(){
        List<PluginChannel> result=new ArrayList<>();for(int i=0;i<channels.getCount();i++)result.add(channels.getItem(i));return result;
    }
    private void refreshFavorites(){
        filter();
        updatePreviewButtons();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(search==null)return super.dispatchKeyEvent(event);
        if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getKeyCode()==KeyEvent.KEYCODE_DPAD_DOWN&&search.hasFocus()){focusGrid();return true;}
        return super.dispatchKeyEvent(event);
    }
    @Override public void onBackPressed(){
        if(search==null){super.onBackPressed();return;}
        if(atHome()){
            new AlertDialog.Builder(this).setTitle("¿Salir de MOAI GAMER?").setPositiveButton("Salir",(d,w)->finish()).setNegativeButton("Cancelar",null).show();return;
        }
        if(search.getQuery().length()>0){search.setQuery("",false);return;}
        if(!countries.hasFocus()){countries.focusSelected();return;}
        showDashboard();
    }
    private void open(PluginChannel channel){
        List<PluginChannel> queue=selectedCountry==null?visibleChannels():browserChannels();
        open(channel,queue);
    }
    private List<PluginChannel> visibleChannels(){return visible;}
    private void open(PluginChannel channel,List<PluginChannel> queue){
        if(!AppOptions.allowed(this,channel))return;
        preview.stop();
        Intent intent=new Intent(this,PlayerActivity.class);
        ArrayList<String> ids=new ArrayList<>();for(PluginChannel c:queue)ids.add(c.getId());intent.putStringArrayListExtra("queueIds",ids);
        intent.putExtra("channelId",channel.getId());intent.putExtra("channelName",channel.getNombre());
        intent.putExtra("channelCategory",channel.getCategoria());intent.putExtra("channelCountry",channel.getPais());
        intent.putExtra("channelLogo",channel.getLogo());startActivity(intent);
    }
    @Override protected void onSaveInstanceState(Bundle state){
        if(search==null||grid==null){super.onSaveInstanceState(state);return;}
        state.putBoolean("dashboard",atHome());
        state.putString("country",selectedCountry);state.putString("category",selectedCategory);
        state.putString("query",search.getQuery().toString());state.putInt("position",Math.max(0,grid.getSelectedItemPosition()));
        super.onSaveInstanceState(state);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==CHANNEL_VOICE){
            if(search==null||isFinishing()||new KidsSession(this).locked())return;
            String value=result==RESULT_OK?TubeActivity.spoken(data):"";
            if(value.isEmpty())channelKeyboard();else applyChannelQuery(value);
            return;
        }
        if(request==70&&result==RESULT_OK&&data!=null){String tab=data.getStringExtra("tab");if("favorites".equals(tab)){if(atHome())navigate("favorites");else showCollection("favorites");}else if("home".equals(tab))showDashboard();else if(!atHome())countries.focusSelected();return;}
        if(request==42||request==43){recreate();return;}
        if(request==CALIBRATE){
            if(!ScreenCalibration.configured(this)){finish();return;}
            ScreenCalibration.apply(this,findViewById(R.id.safeArea));if(!loadStarted)load();
        }
    }
    @Override protected void onResume(){super.onResume();
        if(!isFinishing()&&new KidsSession(this).locked()){
            startActivity(new Intent(this,TubeActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));return;
        }
        if(atHome()){ScreenCalibration.apply(this,dashboard);dashboard.start();}
        resumed=true;if(grid!=null){configureHeader();ScreenCalibration.apply(this,findViewById(R.id.safeArea));if(loaded)rebuild(false);AppUpdates updates=AppUpdates.get(this);updates.listen(updateReady);if(ScreenCalibration.configured(this)){updateReady.run();updates.checkStartup();}}}
    @Override protected void onPause(){if(dashboard!=null)dashboard.stop();resumed=false;AppUpdates.get(this).unlisten(updateReady);if(updateDialog!=null)updateDialog.dismiss();super.onPause();}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)ScreenCalibration.fullscreen(this);}
    @Override protected void onStart(){super.onStart();if(preview!=null)preview.start();}
    @Override protected void onStop(){if(preview!=null)preview.stop();super.onStop();}
    @Override protected void onDestroy(){if(dashboard!=null)dashboard.close();if(preview!=null)preview.close();images.close();browserRequest++;guideRequest++;browserWorker.shutdownNow();guideWorker.shutdownNow();worker.shutdownNow();super.onDestroy();}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
}
