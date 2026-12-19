package com.infomak.moailite;

import android.content.Context;
import android.graphics.drawable.StateListDrawable;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Continuous, touch-scrollable country/category strip with Android TV D-pad navigation. */
public final class BrowseStrip extends LinearLayout {
    interface Listener { void choose(String value); void hide(String value); void down(); }
    private final List<String> items = new ArrayList<>();
    private final HorizontalScrollView scroller;
    private final LinearLayout track;
    private String selected;
    private boolean countries;
    private Listener listener;

    public BrowseStrip(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        scroller = new HorizontalScrollView(context);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setFillViewport(false);
        scroller.setSmoothScrollingEnabled(true);
        scroller.setFocusable(false);
        scroller.setClipToPadding(false);
        track = new LinearLayout(context);
        track.setOrientation(HORIZONTAL);
        track.setGravity(Gravity.CENTER_VERTICAL);
        scroller.addView(track, new HorizontalScrollView.LayoutParams(-2, -1));
        addView(scroller, new LayoutParams(-1, -1));
    }

    void configure(boolean countries, Listener listener) {
        this.countries = countries;
        this.listener = listener;
    }

    private int lastWidth,lastHeight;
    int pageSize(){return countries?3:4;}
    @Override protected void onMeasure(int ws,int hs){
        int width=MeasureSpec.getSize(ws),height=MeasureSpec.getSize(hs);
        if(width>0&&height>0&&(lastWidth!=width||lastHeight!=height)){
            lastWidth=width;lastHeight=height;
            for(int i=0;i<track.getChildCount();i++)sizeCard((LinearLayout)track.getChildAt(i));
        }
        super.onMeasure(ws,hs);
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        if(w>0)post(()->{
            int index=items.indexOf(selected);
            if(index>=0&&index<track.getChildCount())showCard(track.getChildAt(index),false);
        });
    }
    private void sizeCard(LinearLayout card){
        if(lastWidth==0)return;
        float unit=Math.min(lastWidth/456f,lastHeight/42f);
        int gap=Math.max(1,Math.round(7*unit));
        int slot=lastWidth/pageSize();
        LayoutParams lp=(LayoutParams)card.getLayoutParams();
        lp.width=slot-gap;lp.setMargins(gap/2,Math.round(2*unit),gap-gap/2,Math.round(2*unit));
        card.setPadding(gap,0,gap,0);
        if(countries){
            View icon=card.getChildAt(0);
            LayoutParams badge=(LayoutParams)icon.getLayoutParams();
            badge.width=Math.round(24*unit);badge.height=Math.round((icon instanceof TextView?24:17)*unit);
            badge.rightMargin=gap/2;
            if(icon instanceof TextView)((TextView)icon).setTextSize(TypedValue.COMPLEX_UNIT_PX,18*unit);
        }
        TextView label=(TextView)card.getChildAt(card.getChildCount()-1);
        float px=15*unit;
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX,px);
        int available=slot-gap*3-(countries?Math.round(28*unit):0);
        if(label.getPaint().measureText(label.getText().toString())>available)
            label.setTextSize(TypedValue.COMPLEX_UNIT_PX,12*unit);
    }
    private void style(LinearLayout card,TextView label,boolean active){
        Context c=getContext();boolean night=Appearance.dark(c);
        int accent=night?LivePanel.MINT:0xff007269;
        int ink=night?LivePanel.WHITE:0xff183047;
        int idle=night?0xff17344f:0xffe0ecfa;
        int selected=countries?accent:night?0xff0b343e:0xffd7f5ed;
        int text=active&&countries?(night?LivePanel.NAVY:LivePanel.WHITE):ink;
        int[] focus={android.R.attr.state_focused},press={android.R.attr.state_pressed},normal={};
        StateListDrawable states=new StateListDrawable();
        states.addState(press,LivePanel.shape(c,0xffb5fff1,accent,32,2));
        states.addState(focus,LivePanel.shape(c,LivePanel.MINT,night?LivePanel.WHITE:LivePanel.NAVY,32,2));
        states.addState(normal,LivePanel.shape(c,active?selected:idle,active?accent:night?0xff264865:0xffc6d8eb,32,active?2:1));
        card.setBackground(states);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setIncludeFontPadding(false);label.setDuplicateParentStateEnabled(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setTextColor(new android.content.res.ColorStateList(new int[][]{press,focus,normal},
                new int[]{LivePanel.NAVY,LivePanel.NAVY,text}));
    }

    void setItems(List<String> values, String selection) {
        boolean itemsChanged = !items.equals(values);
        boolean selectedChanged = !Objects.equals(selected, selection);
        if (!itemsChanged && !selectedChanged) return;
        String focusedValue = null;
        View focus = track.findFocus();
        if (focus != null && focus.getTag() instanceof String) focusedValue = (String) focus.getTag();
        int oldScroll = scroller.getScrollX();
        selected = selection;
        items.clear();
        items.addAll(values);
        render(focusedValue, itemsChanged, selectedChanged, oldScroll);
    }

    boolean select(String value) {
        if (!items.contains(value) || listener == null) return false;
        listener.choose(value);
        return true;
    }

    List<String> values() { return new ArrayList<>(items); }

    void focusSelected() {
        int index = items.indexOf(selected);
        focusAt(index >= 0 ? index : 0);
    }

    private void focusAt(int index) {
        if (track.getChildCount() == 0) return;
        int i = Math.max(0, Math.min(index, track.getChildCount() - 1));
        View target = track.getChildAt(i);
        target.requestFocusFromTouch();
        showCard(target, true);
    }

    private void showCard(View card, boolean smooth) {
        int left = card.getLeft();
        int right = card.getRight();
        int x = scroller.getScrollX();
        int width = scroller.getWidth();
        if (width <= 0) return;
        int destination = x;
        if (left < x) destination = Math.max(0, left - dp(4));
        else if (right > x + width) destination = right - width + dp(4);
        if (destination != x) {
            if (smooth) scroller.smoothScrollTo(destination, 0);
            else scroller.scrollTo(destination, 0);
        }
    }

    private void render(String oldFocus, boolean itemsChanged, boolean selectedChanged, int oldScroll) {
        track.removeAllViews();
        int chipWidth = dp(countries ? 136 : 124);
        for (int index = 0; index < items.size(); index++) {
            final int position = index;
            final String value = items.get(index);
            boolean active = Objects.equals(selected, value);
            LinearLayout card = new LinearLayout(getContext());
            card.setId(View.generateViewId());
            card.setTag(value);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(countries ? 4 : 7), 0, dp(countries ? 4 : 7), 0);
            card.setFocusable(true);
            card.setClickable(true);
            card.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
            if (countries && CountryCatalog.ALL.equals(value)) {
                TextView globe = new TextView(getContext());
                globe.setText("🌎");
                globe.setTextSize(21);
                globe.setGravity(Gravity.CENTER);
                LayoutParams gp = new LayoutParams(dp(26), dp(26));
                gp.rightMargin = dp(4);
                card.addView(globe, gp);
            } else if (countries) {
                CountryBadge badge = new CountryBadge(getContext(), value);
                LayoutParams bp = new LayoutParams(dp(22), dp(16));
                bp.rightMargin = dp(4);
                card.addView(badge, bp);
            }
            TextView label = new TextView(getContext());
            label.setText(CountryCatalog.ALL.equals(value) ? "Todos" : value);
            label.setTextSize(countries ? 12 : 13);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(2);
            card.addView(label, new LayoutParams(0, -2, 1));
            style(card,label,active);
            LayoutParams cp = new LayoutParams(chipWidth, -1);
            cp.setMargins(0, dp(3), dp(6), dp(3));
            track.addView(card, cp);
            sizeCard(card);
            card.setContentDescription(label.getText() + (active ? ", seleccionado" : ""));
            card.setOnClickListener(v -> { if (listener != null) listener.choose(value); });
            card.setOnLongClickListener(v -> {
                if (listener == null || !countries || CountryCatalog.ALL.equals(value)) return false;
                listener.hide(value);
                return true;
            });
            card.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) showCard(v, true);
            });
            card.setOnKeyListener((v, key, event) -> {
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (listener != null) listener.down();
                    return true;
                }
                if (key == KeyEvent.KEYCODE_DPAD_RIGHT && position + 1 < track.getChildCount()) {
                    focusAt(position + 1);
                    return true;
                }
                if (key == KeyEvent.KEYCODE_DPAD_LEFT && position > 0) {
                    focusAt(position - 1);
                    return true;
                }
                return false;
            });
        }
        // A swipe is native to HorizontalScrollView; a tap remains the chip's click.
        if (itemsChanged||selectedChanged) scroller.post(() -> {
            int selectedIndex = items.indexOf(selected);
            if (selectedIndex >= 0 && selectedIndex < track.getChildCount())
                showCard(track.getChildAt(selectedIndex), false);
        });
        else scroller.post(() -> scroller.scrollTo(oldScroll, 0));
        if (oldFocus != null) {
            for (int i = 0; i < track.getChildCount(); i++) {
                View card = track.getChildAt(i);
                if (oldFocus.equals(card.getTag())) {
                    card.requestFocus();
                    break;
                }
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
