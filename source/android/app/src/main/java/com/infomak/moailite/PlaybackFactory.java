package com.infomak.moailite;
import android.content.Context;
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
public final class PlaybackFactory {
    private PlaybackFactory(){}
    public static ExoPlayer create(Context context,ResolveResult r){return create(context,r,false);}
    public static ExoPlayer create(Context context,ResolveResult r,boolean preview){
            Map<String,String> headers=r.getHeaders()==null?Collections.emptyMap():new HashMap<>(r.getHeaders());
            DefaultHttpDataSource.Factory ds=new DefaultHttpDataSource.Factory().setDefaultRequestProperties(headers).setConnectTimeoutMs(15000).setReadTimeoutMs(15000).setAllowCrossProtocolRedirects(true);
            String ua=headers.get("User-Agent"); if(ua!=null&&!ua.isEmpty()) ds.setUserAgent(ua);

            MediaItem.Builder mb=new MediaItem.Builder().setUri(Uri.parse(r.getUrl()));
            if("hls".equalsIgnoreCase(r.getFormat())) mb.setMimeType(MimeTypes.APPLICATION_M3U8);
            else if("dash".equalsIgnoreCase(r.getFormat())) mb.setMimeType(MimeTypes.APPLICATION_MPD);

            DrmInfo drm=r.getDrm(); boolean inline=false; DrmSessionManagerProvider drmProvider;
            if(drm!=null&&drm.getLicenceUrl()!=null&&!drm.getLicenceUrl().isEmpty()){
                String license=drm.getLicenceUrl(); inline=license.startsWith("data:")||license.startsWith("inline:");
                UUID uuid="widevine".equalsIgnoreCase(drm.getTipo())?C.WIDEVINE_UUID:C.CLEARKEY_UUID;
                Uri licenseUri=inline?Uri.parse("about:blank"):Uri.parse(license);
                MediaItem.DrmConfiguration.Builder db=new MediaItem.DrmConfiguration.Builder(uuid).setLicenseUri(licenseUri);
                if("widevine".equalsIgnoreCase(drm.getTipo())) db.setLicenseRequestHeaders(headers);
                mb.setDrmConfiguration(db.build());
                if(inline){
                    byte[] raw=inlineBytes(license);
                    LocalMediaDrmCallback cb=new LocalMediaDrmCallback(raw);
                    drmProvider=mediaItem -> new DefaultDrmSessionManager.Builder().setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER).build(cb);
                }else{
                    DefaultDrmSessionManagerProvider p=new DefaultDrmSessionManagerProvider(); p.setDrmHttpDataSourceFactory(ds); drmProvider=p;
                }
            } else {
                DefaultDrmSessionManagerProvider p=new DefaultDrmSessionManagerProvider(); p.setDrmHttpDataSourceFactory(ds); drmProvider=p;
            }

            DefaultMediaSourceFactory msf=new DefaultMediaSourceFactory(context).setDataSourceFactory(ds).setDrmSessionManagerProvider(drmProvider);
        ExoPlayer.Builder builder=new ExoPlayer.Builder(context).setMediaSourceFactory(msf);
        if(preview)builder.setLoadControl(new androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(3000,10000,1000,2000).setTargetBufferBytes(8*1024*1024)
            .setPrioritizeTimeOverSizeThresholds(false).build());
        ExoPlayer player=builder.build();
        if(preview)player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
            .setMaxVideoSize(1280,720).setMaxVideoBitrate(2500000).build());
        player.setMediaSource(msf.createMediaSource(mb.build()));
        return player;
    }
    private static byte[] inlineBytes(String s){
        if(s.startsWith("data:application/json;base64,")) return Base64.decode(s.substring(s.indexOf("base64,")+7),Base64.DEFAULT);
        if(s.startsWith("data:application/json,")) return Uri.decode(s.substring("data:application/json,".length())).getBytes(StandardCharsets.UTF_8);
        if(s.startsWith("inline:")) return s.substring("inline:".length()).getBytes(StandardCharsets.UTF_8);
        return s.getBytes(StandardCharsets.UTF_8);
    }
}
