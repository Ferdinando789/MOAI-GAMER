package com.infomak.moailite;

import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w640dp-h360dp-land-mdpi")
public class PlayerControlsLayoutTest {
    @Test public void controlsFitAndFollowTheRemoteOrder() {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            activity.setContentView(R.layout.activity_player);
            View root = activity.findViewById(R.id.playerSafeArea);
            root.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 640, 360);
            LinearLayout row = activity.findViewById(R.id.playerActions);
            int[] ids = {R.id.favoriteButton, R.id.previousButton, R.id.channelDownButton,
                R.id.channelUpButton, R.id.channelGuideButton};
            assertEquals(ids.length, row.getChildCount());
            View scroll = (View) row.getParent();
            assertTrue(row.getMeasuredWidth() <= scroll.getMeasuredWidth());
            for (int i = 0; i < ids.length; i++) {
                Button button = (Button) row.getChildAt(i);
                assertEquals(ids[i], button.getId());
                assertTrue(button.getMeasuredHeight() >= 48);
                assertEquals(R.id.playerView, button.getNextFocusDownId());
                if (i > 0) {
                    assertEquals(ids[i - 1], button.getNextFocusLeftId());
                    assertEquals(0, button.getLayout().getEllipsisCount(0));
                    assertTrue(button.getLeft() - row.getChildAt(i - 1).getRight() >= 8);
                }
                if (i + 1 < ids.length) assertEquals(ids[i + 1], button.getNextFocusRightId());
            }
        }
    }
}
