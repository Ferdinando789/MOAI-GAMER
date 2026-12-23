package com.infomak.moailite;

import android.text.SpannableStringBuilder;
import androidx.media3.common.text.Cue;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class TubeCaptions {
    private TubeCaptions() {}

    static List<Cue> clean(List<Cue> cues) {
        List<Cue> result = new ArrayList<>(cues.size());
        Set<String> seen = new HashSet<>();
        for (Cue cue : cues) {
            if (cue.text == null) {
                result.add(cue);
                continue;
            }
            CharSequence cleaned = withoutRepeatedLines(cue.text);
            if (seen.add(cleaned.toString().trim())) {
                result.add(cleaned == cue.text ? cue : cue.buildUpon().setText(cleaned).build());
            }
        }
        return result;
    }

    private static CharSequence withoutRepeatedLines(CharSequence text) {
        String plain = text.toString();
        if (plain.indexOf('\n') < 0) return text;
        SpannableStringBuilder output = new SpannableStringBuilder();
        String previous = null;
        boolean removed = false;
        int start = 0;
        while (start <= plain.length()) {
            int newline = plain.indexOf('\n', start);
            int end = newline < 0 ? plain.length() : newline;
            String line = plain.substring(start, end).trim();
            if (!line.isEmpty() && line.equals(previous)) {
                removed = true;
            } else {
                if (start > 0) output.append('\n');
                output.append(text, start, end);
            }
            if (!line.isEmpty()) previous = line;
            if (newline < 0) break;
            start = newline + 1;
        }
        return removed ? output : text;
    }
}
