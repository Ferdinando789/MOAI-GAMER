package com.infomak.moailite;

import android.database.DataSetObserver;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;
import android.widget.ImageView;
import android.util.TypedValue;

/** One native TV row. Left/right at the edge slides the visible window by one. */
final class ChannelCarouselAdapter extends BaseAdapter {
    private final ChannelAdapter source;
    private int offset;
    private int visible = 8;

    ChannelCarouselAdapter(ChannelAdapter source) {
        this.source = source;
        source.registerDataSetObserver(new DataSetObserver() {
            @Override public void onChanged() {
                offset = 0;
                notifyDataSetChanged();
            }
            @Override public void onInvalidated() {
                offset = 0;
                notifyDataSetInvalidated();
            }
        });
    }

    void setVisible(int count) {
        visible = Math.max(1, count);
        offset = 0;
        notifyDataSetChanged();
    }

    int actual(int position) { return offset + position; }
    boolean shift(int direction) {
        int next = offset + direction;
        if (next < 0 || next > Math.max(0, source.getCount() - visible)) return false;
        offset = next;
        notifyDataSetChanged();
        return true;
    }

    @Override public int getCount() {
        return Math.min(visible, Math.max(0, source.getCount() - offset));
    }
    @Override public Object getItem(int position) { return source.getItem(actual(position)); }
    @Override public long getItemId(int position) { return actual(position); }
    @Override public View getView(int position, View convertView, ViewGroup parent) {
        View card = source.getView(actual(position), convertView, parent);
        tuneCard(card);
        return card;
    }
    /** Compact, readable 8-up channel cards without touching focus or player logic. */
    private void tuneCard(View v) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            String label = t.getText() == null ? "" : t.getText().toString().trim();
            if (!label.isEmpty() && !label.equals("♡") && !label.equals("♥") && !label.equals("❤")) {
                String lower = label.toLowerCase(java.util.Locale.ROOT);
                if (lower.startsWith("moai ") || lower.startsWith("daddylive") || lower.startsWith("fuente:")) {
                    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
                    t.setMaxLines(1);
                    t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                } else {
                    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    t.setMaxLines(2);
                    t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                }
                t.setIncludeFontPadding(false);
            }
        } else if (v instanceof ImageView) {
            // Scale artwork visually; retain measured card size, hit targets and D-pad focus.
            v.setScaleX(0.90f);
            v.setScaleY(0.90f);
        }
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) tuneCard(group.getChildAt(i));
        }
    }
}

