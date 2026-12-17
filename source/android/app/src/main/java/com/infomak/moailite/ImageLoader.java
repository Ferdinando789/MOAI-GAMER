package com.infomak.moailite;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

public final class ImageLoader {
    private final int maxWidth;
    public ImageLoader(){this(192);}
    ImageLoader(int width){maxWidth=width;}
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(4 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };
    private final ExecutorService pool = new ThreadPoolExecutor(2,2,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(32),new ThreadPoolExecutor.DiscardOldestPolicy());
    private volatile boolean closed;
    public void close(){closed=true;pool.shutdownNow();cache.evictAll();}

    public void load(String url, ImageView view) {
        view.setImageResource(R.drawable.ic_channel);
        view.setTag(url);
        if (closed || url == null || url.trim().isEmpty()) return;
        Bitmap b=cache.get(url);
        if(b!=null){view.setImageBitmap(b);return;}
        pool.execute(() -> {
            HttpURLConnection c=null;
            try {
                c=(HttpURLConnection)new URL(url).openConnection();
                c.setConnectTimeout(6000); c.setReadTimeout(8000); c.setInstanceFollowRedirects(true);
                c.setRequestProperty("User-Agent","Mozilla/5.0 (Android; Moai Lite)");
                byte[] bytes;
                try(InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] buf=new byte[8192]; int n; while((n=in.read(buf))!=-1){if(closed||Thread.currentThread().isInterrupted()||out.size()+n>2*1024*1024)return;out.write(buf,0,n);} bytes=out.toByteArray();
                }
                BitmapFactory.Options bounds=new BitmapFactory.Options(); bounds.inJustDecodeBounds=true; BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
                if(bounds.outWidth<=0||bounds.outHeight<=0)return;
                int sample=1; while(bounds.outWidth/sample>maxWidth || bounds.outHeight/sample>maxWidth*5/8) sample*=2;
                BitmapFactory.Options opts=new BitmapFactory.Options(); opts.inSampleSize=sample; opts.inPreferredConfig=Bitmap.Config.ARGB_8888;
                Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
                if(bmp!=null&&!closed){cache.put(url,bmp); view.post(() -> { if(!closed&&url.equals(view.getTag())) view.setImageBitmap(bmp); });}
            } catch(Exception ignored) {} finally { if(c!=null)c.disconnect(); }
        });
    }
}
