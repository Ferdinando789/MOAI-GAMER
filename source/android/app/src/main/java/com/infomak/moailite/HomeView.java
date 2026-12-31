package com.infomak.moailite;

import android.app.Activity;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

final class HomeView extends FrameLayout implements WeatherStore.Listener {
    interface Navigate {void open(String section);}
    static final int MINT=0xff37f5ca,WHITE=0xfff7fbff,MUTED=0xffacc2d7,NAVY=0xff06111f;
    final Activity host;
    final WeatherStore weather;
    final HomeDeals deals;
    final Navigate nav;
    final Tile[] offers=new Tile[3];
    final Tile[] shortcuts=new Tile[4];
    final Tile countries,climate,time,continueTube;
    JSONObject unfinishedVideo;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Typeface bold=Typeface.create("sans-serif",Typeface.BOLD);
    final Typeface logo=Typeface.create("sans-serif-black",Typeface.BOLD_ITALIC);
    private final Shader moaiTokBackground = new LinearGradient(0, 0, 228, 0,
        new int[]{0xff10081e, 0xff230e30, 0xffac124c, 0xff35183e, 0xff037d94},
        new float[]{0, .42f, .66f, .8f, 1}, Shader.TileMode.CLAMP);
    private final Shader neonRim = new LinearGradient(0, 0, 62, 52,
        new int[]{0xffff5582, 0xfffe174e, 0xff4b1644, 0xff25f4ee}, null, Shader.TileMode.CLAMP);
    private final Shader darkGlass = new LinearGradient(0, 0, 38, 62,
        new int[]{0xff50405d, 0xff161324, 0xff05050b, 0xff11303b}, null, Shader.TileMode.CLAMP);
    private final Path moaiTokNote = new Path();
    private final Shader moaiTokGlow = new RadialGradient(177, 78, 47,
        new int[]{0xffffb5e0, 0x9bff225e, 0x00ff225e}, null, Shader.TileMode.CLAMP);
    final Locale locale=new Locale("es","AR");
    Bitmap art;
    boolean running;
    interface Draw {void paint(Canvas c);}
    final class Tile extends View {
        final Draw draw;
        final int w,h;
        Tile(String label,int x,int y,int w,int h,Runnable action,Draw draw){
            super(host);this.draw=draw;this.w=w;this.h=h;
            setContentDescription(label);setId(View.generateViewId());
            if(action!=null){
                setFocusable(true);setOnClickListener(v->action.run());
                setOnFocusChangeListener((v,f)->invalidate());
                setOnKeyListener((v,key,event)->{
                    if(key!=KeyEvent.KEYCODE_BUTTON_A)return false;
                    if(event.getAction()==KeyEvent.ACTION_UP&&!event.isCanceled())performClick();
                    return true;
                });
            }
            LayoutParams lp=new LayoutParams(w,h);lp.leftMargin=x;lp.topMargin=y;
            HomeView.this.addView(this,lp);
        }
        @Override protected void onDraw(Canvas c){
            c.save();c.scale(getWidth()/(float)w,getHeight()/(float)h);
            Path mask=new Path();mask.addRoundRect(new RectF(0,0,w,h),13,13,Path.Direction.CW);
            c.clipPath(mask);
            if(isClickable())c.drawColor(0xff112337);
            draw.paint(c);
            if(isPressed())c.drawColor(0x55ffffff);
            if(isClickable()){
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(isFocused()?3:1);
                p.setColor(isFocused()?MINT:0x354f7899);
                c.drawRoundRect(1.5f,1.5f,w-1.5f,h-1.5f,12,12,p);
                p.setStyle(Paint.Style.FILL);
            }
            c.restore();
        }
    }
    @Override protected void onMeasure(int ws,int hs){
        int width=MeasureSpec.getSize(ws),height=MeasureSpec.getSize(hs);
        setMeasuredDimension(width,height);
        float sx=(width-getPaddingLeft()-getPaddingRight())/960f;
        float sy=(height-getPaddingTop()-getPaddingBottom())/540f;
        for(int i=0;i<getChildCount();i++){
            Tile v=(Tile)getChildAt(i);
            v.measure(MeasureSpec.makeMeasureSpec(Math.round(v.w*sx),MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.round(v.h*sy),MeasureSpec.EXACTLY));
        }
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        float sx=(r-l-getPaddingLeft()-getPaddingRight())/960f;
        float sy=(b-t-getPaddingTop()-getPaddingBottom())/540f;
        for(int i=0;i<getChildCount();i++){
            View v=getChildAt(i);LayoutParams lp=(LayoutParams)v.getLayoutParams();
            int x=getPaddingLeft()+Math.round(lp.leftMargin*sx),y=getPaddingTop()+Math.round(lp.topMargin*sy);
            v.layout(x,y,x+v.getMeasuredWidth(),y+v.getMeasuredHeight());
        }
    }
    void text(Canvas c,String s,float x,float y,int size,int width,int color){
        p.setColor(color);p.setTypeface(bold);p.setTextSize(size);
        float len=p.measureText(s);
        if(len>width)p.setTextSize(Math.max(size*.82f,size*width/len));
        if(p.measureText(s)>width)s=s.substring(0,p.breakText(s,true,width-p.measureText("…"),null))+"…";
        c.drawText(s,x,y,p);
    }
    void picture(Canvas c,int i,int w,int h){
        if(art==null)return;
        int x=i<0?0:(i%2)*768,y=i<0?0:512+i/2*256;
        p.setAlpha(255);
        c.drawBitmap(art,new Rect(x+2,y+2,x+(i<0?1536:768)-2,y+(i<0?512:256)-2),new Rect(0,0,w,h),p);
        p.setShader(new LinearGradient(0,0,w*.66f,0,0x99021022,0,Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);p.setShader(null);
    }
    private void drawMoaiTok(Canvas canvas) {
        p.setShader(moaiTokBackground);
        canvas.drawRect(0, 0, 228, 86, p);
        p.setShader(moaiTokGlow);
        canvas.drawRect(128, 0, 228, 86, p);
        p.setShader(null);
        p.setColor(0x9aff6992);
        canvas.drawCircle(130, 28, 2, p);
        canvas.drawCircle(141, 17, 1, p);
        canvas.drawCircle(116, 66, 1.5f, p);
        p.setColor(0xcc34f5ff);
        canvas.drawCircle(218, 41, 2, p);
        canvas.drawCircle(211, 71, 1.5f, p);
        canvas.drawCircle(138, 60, 2.5f, p);

        canvas.save();
        canvas.translate(146, 10);
        canvas.rotate(8, 32, 32);
        p.setColor(0x86070116);
        canvas.drawRoundRect(3, 5, 68, 70, 16, 16, p);
        p.setShader(neonRim);
        canvas.drawRoundRect(0, 0, 65, 65, 16, 16, p);
        p.setShader(darkGlass);
        canvas.drawRoundRect(1.5f, 1.5f, 63, 63, 15, 15, p);
        p.setShader(null);
        canvas.translate(-2, -2);
        p.setColor(0xff25f4ee);
        canvas.drawPath(moaiTokNote, p);
        canvas.translate(4, 4);
        p.setColor(0xfffe2c55);
        canvas.drawPath(moaiTokNote, p);
        canvas.translate(-2, -2);
        p.setColor(Color.WHITE);
        canvas.drawPath(moaiTokNote, p);
        canvas.restore();
    }

    HomeView(Activity a,Navigate nav){
        super(a);host=a;this.nav=nav;weather=WeatherStore.get(a);deals=new HomeDeals(a,this::changed);
        setBackgroundColor(NAVY);ScreenCalibration.apply(a,this);
        moaiTokNote.moveTo(31, 10);
        moaiTokNote.lineTo(40, 10);
        moaiTokNote.cubicTo(40, 17, 45, 22, 52, 22);
        moaiTokNote.lineTo(52, 31);
        moaiTokNote.quadTo(45, 31, 40, 27);
        moaiTokNote.lineTo(40, 41);
        moaiTokNote.cubicTo(40, 60, 12, 60, 12, 41);
        moaiTokNote.cubicTo(12, 32, 20, 26, 28, 27);
        moaiTokNote.lineTo(28, 36);
        moaiTokNote.cubicTo(19, 34, 19, 46, 26, 46);
        moaiTokNote.quadTo(31, 46, 31, 41);
        moaiTokNote.close();
        try(InputStream in=a.getAssets().open("home121.png")){art=BitmapFactory.decodeStream(in);}catch(IOException ignored){}
        new Tile("MOAI GAMER",12,6,208,46,null,c->{
            p.setTypeface(logo);p.setTextSize(26);p.setColor(WHITE);c.drawText("MOAI",4,32,p);
            p.setColor(MINT);c.drawText("GAMER",10+p.measureText("MOAI"),32,p);
        });
        new Tile("Inicio",229,8,73,40,()->focusHome(),c->text(c,"Inicio",12,26,17,56,MINT));
        new Tile("Tus Favoritos",308,8,153,40,()->nav.open("favorites"),c->text(c,"♡  Tus Favoritos",11,26,17,133,WHITE));
        new Tile("Promos",467,8,105,40,deals::all,c->text(c,"%  Promos",11,26,17,85,WHITE));
        new Tile("Ajustes",578,8,104,40,()->nav.open("settings"),c->text(c,"⚙  Ajustes",10,26,17,85,WHITE));
        time=new Tile("Hora",697,6,250,46,null,c->{
            text(c,new SimpleDateFormat("HH:mm",locale).format(new Date()),35,33,28,84,WHITE);
            text(c,new SimpleDateFormat("EEE d MMM",locale).format(new Date()),128,30,17,119,MUTED);
        });
        countries=new Tile("Países · Ver canales",12,60,596,225,()->nav.open("countries"),c->{
            picture(c,-1,596,225);
            int hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            c.drawColor(hour<6||hour>=20?0x2604235d:hour<13?0x18ffbd61:0x0eef6734);
            text(c,"●  TV EN VIVO",26,64,18,202,MINT);
            text(c,"Países",23,134,62,330,WHITE);
            p.setColor(MINT);c.drawRoundRect(25,159,200,197,19,19,p);
            text(c,"▶   Ver canales",45,184,18,145,NAVY);
        });
        continueTube=new Tile("Seguir viendo YouTube",342,172,254,98,()->nav.open("continueTube"),c->{
            if(unfinishedVideo==null)return;
            c.drawColor(0xff14283d);
            text(c,"▶  Seguir viendo",13,24,17,153,MINT);
            text(c,"OK · Opciones",166,23,12,76,MUTED);
            text(c,unfinishedVideo.optString("title"),13,48,18,228,WHITE);
            text(c,"YouTube  ·  "+TubeUi.time(unfinishedVideo.optLong("resumeMs")),13,71,15,228,MUTED);
            long duration=unfinishedVideo.optLong("durationMs");
            if(duration>0){
                float progress=Math.min(1f,Math.max(0f,unfinishedVideo.optLong("resumeMs")/(float)duration));
                p.setColor(0xff344d64);c.drawRoundRect(13,82,241,88,3,3,p);
                p.setColor(MINT);c.drawRoundRect(13,82,13+228*progress,88,3,3,p);
            }
        });
        continueTube.setVisibility(GONE);
        climate=new Tile("Clima",618,60,330,225,()->nav.open("weather"),this::forecast);
        String[] games={"YouTube","MOAI Kids","Arcade","MoaiTok"};
        for(int i=0;i<4;i++){
            int index=i;
            shortcuts[i]=new Tile(games[i],12+i*236,295,228,86,()->nav.open(games[index]),c->{
                if (index == 3) drawMoaiTok(c);
                else picture(c,index,228,86);
                text(c,games[index],12,51,22,122,WHITE);
            });
        }
        new Tile("Promociones bancarias",12,391,736,40,null,c->{
            text(c,"Promociones bancarias",3,28,23,292,WHITE);
            text(c,"Banco Provincia · Cuenta DNI",298,27,15,370,MUTED);
        });
        Tile allDeals=new Tile("Ver todas",811,389,137,41,deals::all,c->text(c,"Ver todas  ›",18,27,17,109,MINT));
        for(int i=0;i<3;i++){
            int n=i;
            offers[i]=new Tile("Beneficios",12+315*i,439,306,88,()->{
                if(n<deals.items.size())deals.select(deals.items.get(n));else deals.all();
            },c->offer(c,n));
        }
        countries.setNextFocusRightId(climate.getId());
        climate.setNextFocusLeftId(countries.getId());
        continueTube.setNextFocusLeftId(countries.getId());
        continueTube.setNextFocusRightId(climate.getId());
        continueTube.setNextFocusDownId(shortcuts[1].getId());
        climate.setNextFocusDownId(shortcuts[3].getId());
        for(int i=0;i<4;i++){
            shortcuts[i].setNextFocusUpId(i<3?countries.getId():climate.getId());
            shortcuts[i].setNextFocusDownId(i==3?allDeals.getId():offers[i].getId());
        }
        countries.setNextFocusUpId(getChildAt(1).getId());
        countries.setNextFocusDownId(shortcuts[0].getId());
    }
    void offer(Canvas c,int n){
        int color=new int[]{MINT,0xffffbd67,0xffde9aff}[n];
        p.setColor(color);c.drawRoundRect(11,22,51,64,10,10,p);
        text(c,"%",21,51,22,24,NAVY);
        if(n>=deals.items.size()){
            String[] fallback={"Beneficios","Condiciones","Sitio oficial"};
            text(c,fallback[n],62,37,18,230,WHITE);
            text(c,deals.busy?"Consultando…":"Ver en Banco Provincia",62,63,15,230,color);
            return;
        }
        HomeDeals.Item item=deals.items.get(n);
        text(c,item.label(),62,35,18,232,WHITE);
        text(c,deals.subtitle(item),62,63,16,232,color);
    }
    static String condition(int code){
        if(code==0)return "Despejado";
        if(code<3)return "Algo nublado";
        if(code==3)return "Nublado";
        if(code<50)return "Niebla";
        if(code>=95)return "Tormentas";
        if(code==66||code==67)return "Aguanieve";
        if(code>=71&&code<=77||code==85||code==86)return "Nieve";
        return code<60?"Llovizna":"Lluvia";
    }
    void sky(Canvas c,int code,boolean day,float x,float y,float scale){
        drawSky(c,p,code,day,x,y,scale);
    }
    static void drawSky(Canvas c,Paint p,int code,boolean day,float x,float y,float scale){
        c.save();c.translate(x,y);c.scale(scale,scale);
        p.setColor(day?0xffffc954:0xffe3f1ff);c.drawCircle(0,0,22,p);
        if(!day){p.setColor(0xff112337);c.drawCircle(-8,-7,19,p);}
        if(code>0){
            p.setColor(0xffc3deee);c.drawCircle(-12,8,12,p);c.drawCircle(2,4,15,p);
            c.drawRoundRect(-25,9,26,23,7,7,p);
            if(code>=51){p.setColor(MINT);p.setStrokeWidth(3);for(int x0=-16;x0<22;x0+=14)c.drawLine(x0,27,x0-3,34,p);}
        }
        c.restore();
    }
    void forecast(Canvas c){
        WeatherStore.Sample sample=weather.sample();
        long now=System.currentTimeMillis();
        boolean ready=weather.enabled()&&sample!=null&&sample.usable(now);
        String city=weather.city().label.split(",")[0];
        text(c,weather.enabled()?city:"Clima desactivado",13,23,18,206,WHITE);
        text(c,"OK · Pronóstico",220,23,11,97,MINT);
        if(ready){
            text(c,Math.round(sample.temperature)+"°",13,58,32,89,WHITE);
            sky(c,sample.code,sample.day,95,44,.48f);
            text(c,condition(sample.code),117,53,16,193,MUTED);
        }else{
            text(c,weather.enabled()?weather.status():"Abrí el pronóstico para configurar el clima",13,53,13,304,MUTED);
        }
        p.setColor(0xff365066);p.setStrokeWidth(1);
        c.drawLine(13,65,316,65,p);c.drawLine(13,151,316,151,p);
        text(c,"Próximas 6 horas",13,82,13,300,MINT);
        text(c,"Próximos 5 días",13,168,13,300,MINT);
        SimpleDateFormat hourFormat=new SimpleDateFormat("HH:mm",locale);
        SimpleDateFormat dayFormat=new SimpleDateFormat("EEE",locale);
        hourFormat.setTimeZone(weather.zone());dayFormat.setTimeZone(weather.zone());
        JSONArray hours=weather.upcomingHours(now),days=weather.upcomingDays(now);
        if(hours.length()==0)text(c,"Sin datos por hora",13,115,14,296,MUTED);
        for(int i=0;i<Math.min(6,hours.length());i++){
            JSONArray row=hours.optJSONArray(i);
            int x=13+51*i;
            text(c,hourFormat.format(new Date(row.optLong(0))),x,99,13,48,MUTED);
            sky(c,row.optInt(2),row.optInt(3)==1,x+16,110,.27f);
            text(c,row.optInt(1)+"°",x,132,15,43,WHITE);
            int rain=row.optInt(4,-1);
            if(rain>=0&&rain<=100)text(c,rain+"%",x,146,11,43,MUTED);
        }
        if(days.length()==0)text(c,"Sin datos por día",13,201,14,296,MUTED);
        for(int i=0;i<Math.min(5,days.length());i++){
            JSONArray row=days.optJSONArray(i);
            int x=13+61*i;
            text(c,dayFormat.format(new Date(row.optLong(0))),x,185,14,55,MUTED);
            sky(c,row.optInt(3),true,x+16,196,.27f);
            text(c,row.optInt(1)+"° / "+row.optInt(2)+"°",x,217,13,58,WHITE);
        }
    }
    void focusHome(){countries.requestFocusFromTouch();}
    final Runnable tick=new Runnable(){public void run(){
        if(!running)return;
        deals.refresh(false);weather.refresh(false);changed();time.invalidate();countries.invalidate();
        postDelayed(this,60000-System.currentTimeMillis()%60000);
    }};
    void refreshContinueTube(){
        unfinishedVideo=null;
        if(android.os.Build.VERSION.SDK_INT>=26&&!new KidsSession(host).locked()){
            java.util.List<JSONObject> videos=new TubeLibrary(host).videos(true);
            if(!videos.isEmpty())unfinishedVideo=videos.get(0);
        }
        boolean available=unfinishedVideo!=null;
        if(!available&&continueTube.hasFocus())countries.requestFocus();
        continueTube.setVisibility(available?VISIBLE:GONE);
        if(available)continueTube.setContentDescription("Seguir viendo YouTube · "+unfinishedVideo.optString("title"));
        countries.setNextFocusRightId(available?continueTube.getId():climate.getId());
        climate.setNextFocusLeftId(available?continueTube.getId():countries.getId());
        continueTube.invalidate();
    }
    void start(){
        if(running)return;
        refreshContinueTube();
        running=true;weather.attach(this);tick.run();
    }
    void stop(){running=false;removeCallbacks(tick);weather.detach(this);}
    void close(){stop();deals.close();}
    public void changed(){
        climate.invalidate();climate.setContentDescription("Clima · "+weather.city().label+" · "+weather.status());
        for(int i=0;i<3;i++){
            if(i<deals.items.size()){
                HomeDeals.Item item=deals.items.get(i);
                offers[i].setContentDescription(item.label()+" · "+deals.subtitle(item));
            }
            offers[i].invalidate();
        }
    }
}
