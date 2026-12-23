package com.infomak.moailite;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import androidx.core.graphics.PathParser;
import java.util.Locale;
import org.json.JSONObject;
import static com.infomak.moailite.MoaiArcadeUi.*;

final class TubeUi {
    static final int ROW_GAP=8;
    static final int INK=0xff080e19, TILE=0xff151f30, ACCENT=0xff66e5ed, RED=0xfff12443;
    static final String STAR="M12 2L15 9L22 10L17 15L18 22L12 18L6 22L7 15L2 10L9 9Z";
    static final String HOME="M3 11L12 3L21 11V21H15V14H9V21H3Z";
    static final String SEARCH="M17 10A7 7 0 1 1 3 10A7 7 0 1 1 17 10M15 15L21 21";
    static final String SAVE="M5 3H19V21L12 16L5 21Z";
    static final String BACK="M20 12H4M11 5L4 12L11 19";
    static final String TOOLS="M3 7H8M12 7H21M3 17H13M17 17H21M8 4V10H12V4ZM13 14V20H17V14Z";
    static final String PLAY="M6 3L21 12L6 21Z";
    static final String MORE="M2 5H15M2 11H12M2 17H8M15 13L22 17L15 21Z";
    static final String CHANNEL="M2 5H22V19H2ZM10 9L15 12L10 15Z";
    static final String REFRESH="M20 10A8 8 0 1 0 19 17M20 4V10H14";
    static final String DOWNLOAD="M12 3V15M6 10L12 16L18 10M3 17V21H21V17";
    static final String REMOVE="M4 12H20";
    private final Activity a;
    private final ImageLoader images;
    TubeUi(Activity activity,ImageLoader loader){a=activity;images=loader;}
    int p(int n){return u(a,n);}
    GradientDrawable surface(int color,int radius){
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);shape.setCornerRadius(p(radius));return shape;
    }
    LinearLayout stack(boolean vertical){
        LinearLayout l=new LinearLayout(a);
        l.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    TextView label(String value,int size,int color,int lines){
        TextView t=text(a,value,size,color);
        t.setMaxLines(lines);t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }
    void space(LinearLayout parent){
        parent.addView(new Space(a),new LinearLayout.LayoutParams(0,0,1));
    }
    void logo(LinearLayout parent){
        TextView mark=label("YouTube",22,WHITE,1);
        mark.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        mark.setLetterSpacing(-.045f);
        Drawable d=a.getDrawable(R.drawable.ic_tube);
        d.setBounds(0,0,p(35),p(35));mark.setCompoundDrawablePadding(p(5));
        mark.setCompoundDrawables(d,null,null,null);
        mark.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(mark,-1,p(46));
    }
    private Drawable icon(String path){
        int size=p(22);
        Bitmap bm=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bm);c.scale(size/24f,size/24f);
        Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setStrokeWidth(2);pen.setColor(Color.WHITE);
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(PathParser.createPathFromPathData(path),pen);
        Drawable d=new BitmapDrawable(a.getResources(),bm);d.setBounds(0,0,size,size);return d;
    }
    TextView button(LinearLayout parent,String title,String path,Runnable click){
        TextView t=label(title,17,WHITE,1);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        t.setGravity(Gravity.CENTER_VERTICAL);
        int[][] states={{android.R.attr.state_focused},{android.R.attr.state_pressed},{android.R.attr.state_activated},{}};
        int[] fill={WHITE,ACCENT,0xff173944,TILE};
        StateListDrawable bg=new StateListDrawable();
        for(int i=0;i<states.length;i++)bg.addState(states[i],surface(fill[i],11));
        t.setBackground(bg);
        ColorStateList fg=new ColorStateList(states,new int[]{INK,INK,ACCENT,WHITE});
        t.setTextColor(fg);t.setCompoundDrawables(icon(path),null,null,null);
        t.setCompoundDrawableTintList(fg);t.setCompoundDrawablePadding(p(11));
        t.setPadding(p(13),0,p(8),0);t.setFocusable(true);
        t.setOnClickListener(v->click.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,p(40));
        lp.topMargin=p(6);parent.addView(t,lp);
        return t;
    }
    static String duration(JSONObject item){
        if(item.optBoolean("live"))return "EN VIVO";
        long ms=item.optLong("durationMs");
        return ms<1000?"":time(ms);
    }
    static final String MIC="M9 5A3 3 0 0 1 15 5V11A3 3 0 0 1 9 11ZM5 11A7 7 0 0 0 19 11M12 18V22M9 22H15";
    static final String CLOCK="M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12M12 6V12L16 15";
    static final String FOLLOW="M2 8H22V21H2ZM5 4H19M10 12L15 15L10 18Z";
    static String time(long millis){
        long s=millis/1000;
        return s>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",s/3600,s/60%60,s%60):
            String.format(Locale.ROOT,"%d:%02d",s/60,s%60);
    }
    static String thumbnail(JSONObject item){
        String url=item.optString("thumb");
        return url.startsWith("https://")?url:"https://i.ytimg.com/vi/"+item.optString("videoId")+"/mqdefault.jpg";
    }
    final class Feature extends FrameLayout {
        final ImageView art=new ImageView(a);
        final TextView tag=label("",13,ACCENT,1),title=label("",26,WHITE,3),meta=label("",15,WHITE,1);
        Feature(){
            super(a);
            setBackground(surface(0xff112037,16));setClipToOutline(true);
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            addView(art,new FrameLayout.LayoutParams(p(371),-1,Gravity.END));
            View shade=new View(a);
            shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xff112037,0xff112037,0xfb112037,0x57112037,0x10112037}));
            addView(shade,-1,-1);
            LinearLayout copy=stack(true);
            copy.setPadding(p(21),p(9),p(12),p(9));
            tag.setLetterSpacing(.11f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setPadding(0,p(8),0,p(9));
            copy.addView(tag,-1,-2);copy.addView(title,-1,-2);copy.addView(meta,-1,-2);
            addView(copy,p(379),-1);
        }
        void bind(JSONObject item,long resume){
            String url=thumbnail(item);
            if(!url.equals(art.getTag()))images.load(url,art);
            title.setText(item.optString("title"));
            tag.setText(resume>0?"CONTINUAR  ·  "+time(resume):item.optBoolean("live")?"EN VIVO":"SELECCIÓN  /  MOAI");
            String length=duration(item);
            meta.setText(item.optString("author")+(length.isEmpty()||item.optBoolean("live")?"":"   ·   "+length));
        }
    }
    final class Card extends LinearLayout {
        final TextView name,author,badge;
        final ImageView photo;
        final View progress=new View(a);
        Card(boolean preview){
            super(a);setOrientation(VERTICAL);
            setPadding(p(5),p(5),p(5),p(7));
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_selected},surface(WHITE,13));
            bg.addState(new int[]{android.R.attr.state_pressed},surface(ACCENT,13));
            bg.addState(new int[]{},surface(preview?0:TILE,13));setBackground(bg);
            FrameLayout frame=new FrameLayout(a){
                @Override protected void onMeasure(int w,int h){
                    super.onMeasure(w,MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(w)*9/16,MeasureSpec.EXACTLY));
                }
            };
            frame.setBackground(surface(0xff202e42,9));frame.setClipToOutline(true);
            photo=new ImageView(a);photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            frame.addView(photo,-1,-1);
            badge=label("",13,Color.WHITE,1);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(p(6),p(2),p(6),p(2));
            FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(-2,-2,Gravity.END|Gravity.BOTTOM);
            pos.setMargins(0,0,p(6),p(6));frame.addView(badge,pos);
            progress.setBackgroundColor(RED);progress.setPivotX(0);progress.setScaleX(0);
            frame.addView(progress,new FrameLayout.LayoutParams(-1,p(4),Gravity.BOTTOM));
            addView(frame,-1,-2);
            name=label("",preview?19:16,WHITE,preview?3:2);
            name.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            if(!preview)name.setLines(2);
            name.setPadding(p(6),p(6),p(6),0);addView(name,-1,preview?-2:p(45));
            author=label("",14,MUTED,1);author.setPadding(p(6),p(3),p(6),0);addView(author,-1,p(21));
            int[][] states={{android.R.attr.state_selected},{android.R.attr.state_pressed},{}};
            name.setTextColor(new ColorStateList(states,new int[]{INK,INK,WHITE}));
            author.setTextColor(new ColorStateList(states,new int[]{0xff37455a,INK,0xffafbed1}));
        }
        void bind(JSONObject item){bind(item,0);}
        void bind(JSONObject item,long position){
            long duration=item.optLong("durationMs");
            progress.setScaleX(duration>0?Math.min(1f,(float)position/duration):0);
            name.setText(item.optString("title"));author.setText(item.optString("author"));
            String time=duration(item);
            badge.setVisibility(time.isEmpty()?GONE:VISIBLE);badge.setText(time);
            badge.setBackground(surface(item.optBoolean("live")?RED:0xe0070a11,5));
            String url=thumbnail(item);
            if(!url.equals(photo.getTag()))images.load(url,photo);
        }
    }
    Menu kidsTimer(java.util.function.IntConsumer start){
        Menu m=new Menu("MOAI Kids",null);
        m.actions.addView(label("Elegí el tiempo con las flechas y confirmá con OK. El tiempo corre aunque pauses. Se requiere supervisión y PIN para salir.",16,MUTED,6));
        for(int minutes:KidsSession.DURATIONS)m.add(minutes+" minutos",CLOCK,()->start.accept(minutes));
        return m;
    }
    final class Menu {
        final Dialog dialog=new Dialog(a,android.R.style.Theme_Material_Dialog_NoActionBar);
        final LinearLayout actions=stack(true);
        Menu(String heading,JSONObject item){
            LinearLayout overlay=stack(true);overlay.setGravity(Gravity.CENTER);
            overlay.setBackgroundColor(0xcf030711);
            LinearLayout box=stack(false);box.setBackground(surface(0xff101928,20));box.setPadding(p(22),p(18),p(22),p(22));
            if(item!=null){
                Card preview=new Card(true);preview.bind(item);
                box.addView(preview,p(316),-2);
                box.addView(new Space(a),p(24),1);
            }
            box.addView(actions,p(305),-2);
            actions.addView(label(heading,22,WHITE,1),-1,p(39));
            overlay.addView(box,-2,-2);
            dialog.setContentView(overlay);
            Window w=dialog.getWindow();
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(-1,-1);w.getDecorView().setSystemUiVisibility(a.getWindow().getDecorView().getSystemUiVisibility());
            overlay.setOnClickListener(v->dialog.dismiss());box.setClickable(true);
            overlay.setFocusable(false);box.setFocusable(false);
        }
        void add(String title,String path,Runnable r){
            button(actions,title,path,()->{dialog.dismiss();r.run();});
        }
        void show(){
            add("Volver",BACK,()->{});
            java.util.ArrayList<View> choices=new java.util.ArrayList<>();
            for(int i=0;i<actions.getChildCount();i++){
                View v=actions.getChildAt(i);
                if(v.isFocusable()&&v.isEnabled()&&v.getVisibility()==View.VISIBLE)choices.add(v);
            }
            View first=choices.get(0);
            if(!(first instanceof EditText)){
                dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
                dialog.setOnKeyListener(new android.content.DialogInterface.OnKeyListener(){
                    private int pending=KeyEvent.KEYCODE_UNKNOWN;
                    @Override public boolean onKey(android.content.DialogInterface d,int code,KeyEvent event){
                        boolean up=code==KeyEvent.KEYCODE_DPAD_UP;
                        boolean down=code==KeyEvent.KEYCODE_DPAD_DOWN;
                        boolean ok=code==KeyEvent.KEYCODE_DPAD_CENTER||code==KeyEvent.KEYCODE_ENTER
                            ||code==KeyEvent.KEYCODE_NUMPAD_ENTER||code==KeyEvent.KEYCODE_BUTTON_A;
                        if(!up&&!down&&!ok)return false;
                        int index=choices.indexOf(actions.findFocus());
                        if(event.getAction()==KeyEvent.ACTION_DOWN){
                            if(ok){
                                if(event.getRepeatCount()==0)pending=code;
                                if(index<0)first.requestFocusFromTouch();
                            }else{
                                pending=KeyEvent.KEYCODE_UNKNOWN;
                                int next=index<0?0:Math.max(0,Math.min(choices.size()-1,index+(up?-1:1)));
                                choices.get(next).requestFocusFromTouch();
                            }
                        }else if(ok&&event.getAction()==KeyEvent.ACTION_UP&&pending==code){
                            pending=KeyEvent.KEYCODE_UNKNOWN;
                            if(!event.isCanceled())choices.get(Math.max(index,0)).performClick();
                        }
                        return true;
                    }
                });
            }
            dialog.show();
            if(first instanceof EditText)first.requestFocus();
            else first.requestFocusFromTouch();
            actions.post(()->{
                if(dialog.isShowing()&&!actions.hasFocus())first.requestFocusFromTouch();
            });
        }
    }
}
