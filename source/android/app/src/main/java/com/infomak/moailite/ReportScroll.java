package com.infomak.moailite;

import android.app.AlertDialog;
import android.view.KeyEvent;
import android.widget.ScrollView;
import android.widget.TextView;

/** Vertical keys read the report even when focus is on a dialog action. */
final class ReportScroll {
    static AlertDialog.Builder attach(AlertDialog.Builder builder, String body) {
        TextView text = new TextView(builder.getContext());
        text.setText(body);
        return attach(builder, text);
    }

    static AlertDialog.Builder attach(AlertDialog.Builder builder, TextView text) {
        ScrollView scroll = new ScrollView(builder.getContext());
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(false);
        int pad = Math.round(16 * text.getResources().getDisplayMetrics().density);
        text.setPadding(pad, pad, pad * 2, pad);
        text.setTextSize(15);
        scroll.addView(text);
        return builder.setView(scroll).setOnKeyListener((dialog, key, event) -> {
            boolean page = key == KeyEvent.KEYCODE_PAGE_UP || key == KeyEvent.KEYCODE_PAGE_DOWN;
            if (!page && key != KeyEvent.KEYCODE_DPAD_UP && key != KeyEvent.KEYCODE_DPAD_DOWN)
                return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                int line = text.getLineHeight();
                int step = page ? Math.max(line, scroll.getHeight() - line) :
                    Math.min(3 * line, Math.max(line, scroll.getHeight() / 2));
                boolean up = key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_PAGE_UP;
                scroll.scrollBy(0, up ? -step : step);
            }
            return true;
        });
    }
    private ReportScroll() {}
}
