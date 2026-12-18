package com.infomak.moailite;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.*;
import android.widget.*;

/** The TV browser's right column. Heights follow the actual space left by the video and carousel. */
public final class LivePanel extends LinearLayout {
    static final int MINT=0xff37f5ca, NAVY=0xff06111f, WHITE=0xfff7fbff, MUTED=0xffbccfe4;
    final BrowseStrip countries,categories;
    final LinearLayout favorites;
    final Section live,categoryTitle,favoriteTitle;
    private final Section hint;
    private final TextView countryTitle;
    private final View firstRule,secondRule;
    private final boolean night;

    public LivePanel(Context c,AttributeSet attrs){
        super(c,attrs);
        night=Appearance.dark(c);
        setOrientation(VERTICAL);
        setBackground(shape(c,night?0xff091a2e:0xfff4f8ff,night?0xff1c354a:0xffcbd9e6,15,1));
        live=new Section(c,0,"TV EN VIVO");
        addView(live,-1,0);
        countryTitle=new TextView(c);countryTitle.setText("Países");
        countryTitle.setTextColor(night?MUTED:0xff37516d);
        countryTitle.setGravity(Gravity.CENTER_VERTICAL);countryTitle.setIncludeFontPadding(false);
        countryTitle.setTypeface(Typeface.DEFAULT_BOLD);
        addView(countryTitle,-1,0);
        countries=new BrowseStrip(c,null);countries.setId(R.id.navigationList);addView(countries,-1,0);
        firstRule=rule();
        categoryTitle=new Section(c,1,"Categorías");addView(categoryTitle,-1,0);
        categories=new BrowseStrip(c,null);categories.setId(R.id.categoryStrip);addView(categories,-1,0);
        secondRule=rule();
        favoriteTitle=new Section(c,2,"Tus Favoritos");favoriteTitle.setId(View.generateViewId());
        favoriteTitle.setFocusable(true);favoriteTitle.setClickable(true);
        addView(favoriteTitle,-1,0);
        hint=new Section(c,3,"Usá el corazón para agregar favoritos");
        addView(hint,-1,0);
        favorites=new LinearLayout(c);favorites.setOrientation(VERTICAL);favorites.setId(R.id.favoritesHost);
        addView(favorites,new LayoutParams(-1,0,1));
        TextView status=new TextView(c);status.setId(R.id.statusText);status.setVisibility(GONE);addView(status);
        bind(false,0,"TV EN VIVO");favorites(null,0);
    }
    static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    static GradientDrawable shape(Context c,int fill,int border,int radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(c,radius));
        if(stroke>0)d.setStroke(Math.max(1,dp(c,stroke)),border);
        return d;
    }
    private View rule(){
        View line=new View(getContext());line.setBackgroundColor(night?0xff304459:0xffc6d6e7);
        addView(line,new LayoutParams(-1,Math.max(1,dp(getContext(),1))));
        return line;
    }
    void bind(boolean ready,int count,String heading){
        live.set(heading,ready?count+(count==1?" canal":" canales"):"Cargando…");
    }
    void favorites(String group,int count){
        favoriteTitle.set(group==null?"Tus Favoritos":group,Integer.toString(count));
        hint.setVisibility(count==0?VISIBLE:GONE);
        favorites.setVisibility(count==0?GONE:VISIBLE);
        hint.set(group==null?"Usá el corazón para agregar favoritos":"Este grupo todavía no tiene canales","");
    }
    void focusFilters(){
        if(categories.getVisibility()==VISIBLE)categories.focusSelected();else countries.focusSelected();
    }
    private void height(View v,float h){v.getLayoutParams().height=Math.round(h);}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);
        boolean filters=categories.getVisibility()!=GONE;
        float unit=Math.max(.1f,Math.min(w/484f,h/(filters?292f:211f)));
        int x=Math.round(13*unit),y=Math.round(7*unit);
        if(getPaddingLeft()!=x||getPaddingTop()!=y)setPadding(x,y,x,y);
        height(live,35*unit);height(countryTitle,23*unit);
        countryTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,15*unit);
        height(countries,42*unit);height(categoryTitle,36*unit);
        height(categories,42*unit);height(favoriteTitle,39*unit);
        firstRule.setVisibility(filters?VISIBLE:GONE);categoryTitle.setVisibility(filters?VISIBLE:GONE);
        ((LayoutParams)firstRule.getLayoutParams()).topMargin=Math.round(6*unit);
        ((LayoutParams)secondRule.getLayoutParams()).topMargin=Math.round(6*unit);
        height(hint,Math.min(46*unit,Math.max(1,h-(filters?228:144)*unit-2*y-2)));
        super.onMeasure(ws,hs);
    }

    /** Resolution-independent TV, category grid and heart outlines. */
    static final class Section extends View {
        private final int kind;
        private String label,count="";
        private final boolean night;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        Section(Context c,int kind,String text){
            super(c);this.kind=kind;night=Appearance.dark(c);
            paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setTypeface(Typeface.DEFAULT_BOLD);set(text,"");
        }
        void set(String value,String badge){
            label=value;count=badge;
            setContentDescription(label+" "+count+(kind==2?", elegir grupo":""));invalidate();
        }
        @Override protected void onFocusChanged(boolean gain,int direction,Rect r){
            super.onFocusChanged(gain,direction,r);invalidate();
        }
        private void icon(Canvas c,float x,float y,float unit,int color){
            c.save();c.translate(x,y-11*unit);c.scale(unit,unit);
            paint.setColor(color);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.9f);
            if(kind==0){
                c.drawRoundRect(1,5,23,21,3,3,paint);
                c.drawLine(7,1,12,5,paint);c.drawLine(17,1,12,5,paint);
            }else if(kind==1){
                for(int i=0;i<4;i++){
                    float a=2+(i%2)*12,b=1+(i/2)*12;
                    c.drawRoundRect(a,b,a+8,b+8,2,2,paint);
                }
            }else{
                path.reset();path.moveTo(12,21);path.cubicTo(-12,5,8,-4,12,6);
                path.cubicTo(16,-4,36,5,12,21);c.drawPath(path,paint);
                if(kind==3){c.drawLine(9,11,15,11,paint);c.drawLine(12,8,12,14,paint);}
            }
            paint.setStyle(Paint.Style.FILL);c.restore();
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),mid=h/2;
            float u=Math.min(w/454f,h/(kind==3?38:35));
            boolean focus=isFocused()||isPressed();
            int accent=night?MINT:0xff007269;
            int ink=night?WHITE:0xff142d46;
            if(focus||kind==3){
                paint.setColor(night?focus?0xff103c47:0xff132c47:0xffdfeef8);
                c.drawRoundRect(u,u,w-u,h-u,10*u,10*u,paint);
                if(focus){
                    paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2*u);paint.setColor(accent);
                    c.drawRoundRect(u,u,w-u,h-u,10*u,10*u,paint);paint.setStyle(Paint.Style.FILL);
                }
            }
            paint.setTextSize((kind==0?22:kind==3?15:20)*u);
            float start=kind==3?(w-paint.measureText(label)-32*u)/2:kind==2?7*u:1*u;
            icon(c,start,mid,kind==3?.86f*u:u,accent);
            float x=start+32*u;
            float limit=kind==0?w-150*u:kind==2?w-110*u:w-x;
            String shown=label;
            if(paint.measureText(label)>limit)shown=label.substring(0,paint.breakText(label,true,Math.max(0,limit-18*u),null))+"…";
            paint.setColor(kind==3&&night?MUTED:ink);
            c.drawText(shown,x,mid-(paint.ascent()+paint.descent())/2,paint);
            float end=x+paint.measureText(shown);
            if(!count.isEmpty()){
                paint.setTextSize(14*u);
                float width=paint.measureText(count)+22*u;
                float left=kind==0?w-width:end+12*u;
                paint.setColor(night?0xff1e405c:0xffcee2f7);
                c.drawRoundRect(left,mid-12*u,left+width,mid+12*u,12*u,12*u,paint);
                paint.setColor(ink);c.drawText(count,left+11*u,mid-(paint.ascent()+paint.descent())/2,paint);
            }
            if(kind==2){
                paint.setColor(accent);paint.setStrokeWidth(2*u);
                c.drawLine(w-24*u,mid-3*u,w-18*u,mid+3*u,paint);
                c.drawLine(w-18*u,mid+3*u,w-12*u,mid-3*u,paint);
            }
        }
    }
}
