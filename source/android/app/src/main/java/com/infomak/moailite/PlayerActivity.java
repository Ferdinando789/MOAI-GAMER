package com.infomak.moailite;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Button;
import android.widget.Toast;
import android.widget.LinearLayout;
import android.app.AlertDialog;
import android.view.KeyEvent;
import com.infomak.moai.contract.PluginChannel;

import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager;
import androidx.media3.exoplayer.drm.DefaultDrmSessionManagerProvider;
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider;
import androidx.media3.exoplayer.drm.FrameworkMediaDrm;
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;

import com.infomak.moai.contract.DrmInfo;
import com.infomak.moai.contract.ResolveResult;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@UnstableApi
public class PlayerActivity extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private PlayerView playerView; private TextView status; private ExoPlayer player;
    private TextView title; private Button favorite,previous; private View overlay;
    private ChannelMemory memory; private PluginChannel current;
    private int generation; private boolean started,recorded;
    private LinearLayout actions;
    private Future<?> resolving;
    private SourceManager manager(){return ((MoaiLiteApp)getApplication()).getPluginManager();}
    private List<PluginChannel> visible(){return AppOptions.visible(this,manager().snapshot());}
    private PluginChannel previousAvailable(){return current==null?null:ChannelLists.previous(ChannelLists.visible(memory.read("recent"),visible(),adult()),current.getId(),adult());}

    @Override protected void onCreate(Bundle b){
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); immersive(); setContentView(R.layout.activity_player);
        ScreenCalibration.apply(this,findViewById(R.id.playerSafeArea));
        playerView=findViewById(R.id.playerView); status=findViewById(R.id.playerStatus); title=findViewById(R.id.playerTitle);
        favorite=findViewById(R.id.favoriteButton);previous=findViewById(R.id.previousButton);overlay=findViewById(R.id.playerOverlay);
        memory=new ChannelMemory(this);
        actions=findViewById(R.id.playerActions);
        action("CH−",()->step(-1));action("CH+",()->step(1));action("Guía",()->{if(current!=null)new AlertDialog.Builder(this).setTitle(current.getNombre()).setMessage(EpgStore.summary(this,current)).setPositiveButton("Cerrar",null).show();});
        Appearance.heart(favorite);Appearance.control(previous);
        favorite.setOnClickListener(v->{if(current!=null){memory.toggle(current);updateButtons();}});
        previous.setOnClickListener(v->previousChannel());
        playerView.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener) visibility->{
            overlay.setVisibility(visibility);
            if(visibility!=View.VISIBLE&&actions.hasFocus())playerView.requestFocus();
        });
        View.OnFocusChangeListener focus=(v,has)->playerView.setControllerShowTimeoutMs(has?0:5000);
        favorite.setOnFocusChangeListener(focus);previous.setOnFocusChangeListener(focus);
        Bundle data=b==null?getIntent().getExtras():b;
        String id=data==null?null:data.getString("channelId");
        if(id==null){status.setText("Canal inválido");return;}
        switchChannel(new PluginChannel(id,data.getString("channelName","Canal"),data.getString("channelLogo",""),data.getString("channelCategory","General"),data.getString("channelCountry","")));
    }
    private boolean adult(){return getSharedPreferences("moai_lite_preferences",MODE_PRIVATE).getBoolean("adult_content_enabled",false);}
    private void updateButtons(){boolean saved=memory.favorite(current.getId());favorite.setText(saved?"♥":"♡");favorite.setContentDescription((saved?"Quitar de Favoritos: ":"Agregar a Favoritos: ")+current.getNombre());previous.setEnabled(previousAvailable()!=null);}
    private void previousChannel(){
        if(current==null)return;PluginChannel c=previousAvailable();
        if(c==null){Toast.makeText(this,"Todavía no hay un canal anterior",Toast.LENGTH_SHORT).show();return;}
        switchChannel(c);
    }
    private void switchChannel(PluginChannel c){
        if(!AppOptions.allowed(this,c)){status.setText("Canal oculto o extensión desactivada");return;}
        current=c;recorded=false;title.setText(c.getNombre());updateButtons();
        if(player!=null){playerView.setPlayer(null);player.release();player=null;}
        playerView.showController();resolve(c.getId());
    }
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);}
    private void resolve(String id){final int request=++generation;if(resolving!=null)resolving.cancel(true);status.setText("Resolviendo señal…");resolving=worker.submit(()->{try{
        if(manager().snapshot().isEmpty())manager().updateAndLoad();
        PluginChannel found=null;for(PluginChannel c:manager().snapshot())if(c.getId().equals(id)){found=c;break;}
        if(found==null||!AppOptions.allowed(this,found))throw new IllegalStateException("Canal no disponible");
        final PluginChannel channel=found;ResolveResult r=manager().resolve(id);
        runOnUiThread(()->{if(request==generation&&!isDestroyed()&&!isFinishing()&&AppOptions.allowed(this,channel)){current=channel;updateButtons();play(r);}});
    }catch(Exception e){runOnUiThread(()->{if(request==generation&&!isDestroyed())status.setText("Error: "+rootMessage(e));});}});}
    private void action(String label,Runnable run){Button b=new Button(this);b.setText(label);b.setAllCaps(false);Appearance.control(b);actions.addView(b,new LinearLayout.LayoutParams(-2,Math.round(48*getResources().getDisplayMetrics().density)));b.setOnClickListener(v->run.run());b.setOnFocusChangeListener((v,has)->playerView.setControllerShowTimeoutMs(has?0:5000));}
    private void step(int delta){if(current==null)return;List<PluginChannel> queue=ChannelNavigation.order(visible(),getIntent().getStringArrayListExtra("queueIds"));PluginChannel next=ChannelNavigation.step(queue,current.getId(),delta);if(next==null){Toast.makeText(this,"No hay canales disponibles en esta lista",Toast.LENGTH_SHORT).show();return;}if(!next.getId().equals(current.getId()))switchChannel(next);}

    private void play(ResolveResult r){
        try{
            player=PlaybackFactory.create(this,r); playerView.setPlayer(player);
            player.addListener(new Player.Listener(){
                @Override public void onPlaybackStateChanged(int state){if(state==Player.STATE_READY){status.setText("En vivo");}else if(state==Player.STATE_BUFFERING)status.setText("Cargando…");}
                @Override public void onIsPlayingChanged(boolean playing){if(playing&&!recorded){recorded=true;memory.watched(current);updateButtons();}}
                @Override public void onPlayerError(PlaybackException error){status.setText("Error de reproducción: "+error.getErrorCodeName());}
            });
            player.prepare(); player.setPlayWhenReady(started);
        }catch(Exception e){status.setText("Error: "+rootMessage(e));}
    }
    private static String rootMessage(Throwable t){Throwable x=t; while(x.getCause()!=null)x=x.getCause(); String m=x.getMessage(); return m==null?x.getClass().getSimpleName():m;}
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){
            if(e.getKeyCode()==KeyEvent.KEYCODE_CHANNEL_UP){step(1);return true;}
            if(e.getKeyCode()==KeyEvent.KEYCODE_CHANNEL_DOWN){step(-1);return true;}
            if(e.getKeyCode()==KeyEvent.KEYCODE_MEDIA_PREVIOUS){previousChannel();return true;}
            if(e.getKeyCode()==KeyEvent.KEYCODE_DPAD_UP&&!actions.hasFocus()){
                playerView.showController();favorite.requestFocus();return true;
            }
            if(e.getKeyCode()==KeyEvent.KEYCODE_DPAD_DOWN&&actions.hasFocus()){
                playerView.requestFocus();playerView.hideController();return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
    @Override protected void onSaveInstanceState(Bundle b){
        if(current!=null){b.putString("channelId",current.getId());b.putString("channelName",current.getNombre());b.putString("channelLogo",current.getLogo());b.putString("channelCategory",current.getCategoria());b.putString("channelCountry",current.getPais());}
        super.onSaveInstanceState(b);
    }
    @Override protected void onStop(){started=false;super.onStop(); if(player!=null)player.pause();}
    @Override protected void onStart(){super.onStart();started=true; if(player!=null)player.play();}
    @Override protected void onDestroy(){generation++;if(player!=null){player.release();player=null;} worker.shutdownNow();super.onDestroy();}
}
