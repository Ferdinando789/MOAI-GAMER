package com.infomak.moailite;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w960dp-h540dp-land-mdpi")
public class MoaiPspLayoutTest {
    @Test public void arcadeCardsAlignAndPspOpensItsMenu() {
        try (var controller = Robolectric.buildActivity(ArcadeHubActivity.class).setup()) {
            ArcadeHubActivity hub = controller.get();
            ViewGroup root = layout(hub, 960, 540);
            TextView flycast = label(root, "Flycast");
            TextView psp = label(root, "PPSSPP");
            TextView gamepad = label(root, "Probar Gamepad");
            assertEquals(bounds(flycast, root).top, bounds(psp, root).top);
            assertEquals(bounds(gamepad, root).top, bounds(psp, root).top);
            View flycastCard = card(flycast);
            View pspCard = card(psp);
            View gamepadCard = card(gamepad);
            assertEquals(pspCard.getId(), flycastCard.getNextFocusRightId());
            assertEquals(gamepadCard.getId(), pspCard.getNextFocusRightId());
            assertTrue(pspCard.performClick());
            assertEquals(MoaiPspActivity.class.getName(),
                    Shadows.shadowOf(hub).getNextStartedActivity().getComponent().getClassName());
        }
    }

    @Test public void pspActionsStayVisibleWithTvCalibration() {
        try (var controller = Robolectric.buildActivity(MoaiPspActivity.class)) {
            MoaiPspActivity menu = controller.get();
            ScreenCalibration.save(menu, 64, 54);
            controller.setup();
            ViewGroup root = layout(menu, 960, 540);
            Button open = (Button) label(root, "Abrir PPSSPP");
            Button back = (Button) label(root, "‹  Volver a Arcade");
            Rect openBounds = bounds(open, root);
            Rect backBounds = bounds(back, root);
            assertTrue(openBounds.top > 0 && openBounds.bottom < backBounds.top);
            assertTrue(backBounds.bottom <= root.getHeight() - root.getPaddingBottom());
            assertEquals(back.getId(), open.getNextFocusDownId());
            assertEquals(open.getId(), back.getNextFocusUpId());
            assertTrue(open.isFocused());
        }
    }

    private static View card(View title) {
        return (View) title.getParent().getParent();
    }

    private static ViewGroup layout(Activity activity, int width, int height) {
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, width, height);
        ViewGroup content = activity.findViewById(android.R.id.content);
        return (ViewGroup) content.getChildAt(0);
    }

    private static Rect bounds(View view, ViewGroup root) {
        Rect bounds = new Rect();
        view.getDrawingRect(bounds);
        root.offsetDescendantRectToMyCoords(view, bounds);
        return bounds;
    }

    private static TextView label(View view, String expected) {
        if (view instanceof TextView && expected.contentEquals(((TextView) view).getText())) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = label(group.getChildAt(i), expected);
                if (found != null) return found;
            }
        }
        return null;
    }
}
