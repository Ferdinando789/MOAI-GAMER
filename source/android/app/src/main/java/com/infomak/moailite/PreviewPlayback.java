package com.infomak.moailite;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.TextView;
import androidx.media3.common.Player;
import androidx.media3.common.PlaybackException;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import com.infomak.moai.contract.PluginChannel;
import com.infomak.moai.contract.ResolveResult;
import java.util.concurrent.*;

/** One preview at a time. Stale resolver results never start playback. */
public final class PreviewPlayback {
    private final Activity activity;
    private final PlayerView view;
    private final TextView status;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> resolving;
    private ExoPlayer player;
    private PluginChannel current;
    private int generation;
    private boolean active,closed,enabled=true;
    interface Resolver { ResolveResult resolve(String id) throws Exception; }
    private final Resolver resolver;
    public PreviewPlayback(Activity activity,PlayerView view,TextView status){
        this(activity,view,status,id->((MoaiLiteApp)activity.getApplication()).getPluginManager().resolve(id));
    }
    PreviewPlayback(Activity activity,PlayerView view,TextView status,Resolver resolver){
        this.activity=activity;this.view=view;this.status=status;
        this.resolver=resolver;
        view.setUseController(false);view.setFocusable(false);
    }
    interface LiveListener {void changed(boolean playing);}
    private LiveListener liveListener=playing->{};
    public void setLiveListener(LiveListener listener){liveListener=listener;liveListener.changed(false);}
    public PluginChannel current(){return current;}
    public void setEnabled(boolean value){enabled=value;if(!value)cancel();}
    public void select(PluginChannel channel,boolean immediate){
        if(closed||!AppOptions.allowed(activity,channel))return;
        if(current!=null&&current.getId().equals(channel.getId())&&(player!=null||resolving!=null))return;
        cancel();current=channel;int request=generation;
        if(!enabled){status.setText("Vista previa desactivada · OK para reproducir el canal");return;}
        status.setText("Preparando vista previa…");
        if(active)handler.postDelayed(()->resolve(channel,request),immediate?0:450);
    }
    private void resolve(PluginChannel channel,int request){
        if(!active||closed||!enabled||request!=generation)return;
        status.setText("Conectando…");
        resolving=worker.submit(()->{
            try {
                ResolveResult result=resolver.resolve(channel.getId());
                handler.post(()->{
                    if(!active||closed||request!=generation||!AppOptions.allowed(activity,channel))return;
                    resolving=null;
                    try {
                        player=PlaybackFactory.create(activity,result,true);view.setPlayer(player);
                        final boolean[] recorded={false};
                        player.addListener(new Player.Listener(){
                            @Override public void onPlaybackStateChanged(int state){
                                if(request!=generation)return;
                                if(state==Player.STATE_BUFFERING)status.setText("Cargando señal…");
                                else if(state==Player.STATE_READY)status.setText("En vivo · OK para pantalla completa");
                                else if(state==Player.STATE_ENDED)status.setText("La señal terminó. Elegí otro canal.");
                            }
                            @Override public void onIsPlayingChanged(boolean playing){
                                if(request!=generation)return;
                                liveListener.changed(playing);
                                if(playing){activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                                    if(!recorded[0]){recorded[0]=true;new ChannelMemory(activity).watched(channel);}}
                                else activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                            }
                            @Override public void onPlayerError(PlaybackException error){
                                if(request==generation)status.setText("Señal no disponible · "+error.getErrorCodeName());
                            }
                        });
                        player.prepare();player.play();
                    }catch(Exception error){release();status.setText("No se pudo abrir la vista previa. Probá otro canal.");}
                });
            }catch(Exception error){handler.post(()->{
                if(active&&!closed&&request==generation){resolving=null;status.setText("No se pudo conectar. Probá otro canal.");}
            });}
        });
    }
    private void release(){
        liveListener.changed(false);
        view.setPlayer(null);if(player!=null){player.release();player=null;}
        activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private void cancel(){generation++;handler.removeCallbacksAndMessages(null);if(resolving!=null){resolving.cancel(true);resolving=null;}release();}
    public void clear(){cancel();current=null;status.setText("Elegí un canal para previsualizar");}
    public void start(){if(closed)return;active=true;if(current!=null)select(current,true);}
    public void stop(){active=false;cancel();}
    public void close(){closed=true;stop();worker.shutdownNow();}
}
