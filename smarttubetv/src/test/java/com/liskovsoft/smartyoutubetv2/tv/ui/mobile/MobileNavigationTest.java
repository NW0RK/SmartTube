package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.Context;
import android.graphics.drawable.LayerDrawable;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.tv.R;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 28, qualifiers = "w320dp-h640dp-port-mdpi")
public class MobileNavigationTest {
    private Context context() {
        return new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.MobileTheme);
    }

    private void layout(View view) {
        view.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 320, 640);
    }

    @Test public void destinationsAreIconOnlyAndActivateTheRealMusicSectionInRtl() {
        Context c = context();
        List<Integer> selected = new ArrayList<>();
        LinearLayout tabs = MobileNavigationShell.destinations(c, selected::add);
        MobileNavigationShell shell = new MobileNavigationShell(c, MobileUi.column(c), tabs);
        shell.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        layout(shell);
        assertEquals(3, tabs.getChildCount());
        int[] icons = {R.drawable.mobile_home, R.drawable.mobile_music, R.drawable.mobile_account};
        for (int i = 0; i < 3; i++) {
            Button tab = (Button) tabs.getChildAt(i);
            assertEquals(new String[]{"Home", "Music", "You"}[i], tab.getContentDescription());
            assertEquals("", tab.getText().toString());
            assertEquals(icons[i], tab.getTag(R.id.mobile_navigation_icon));
            assertTrue(tab.getWidth() >= 48 && tab.getHeight() >= 48);
            assertEquals(24, ((LayerDrawable) tab.getForeground()).getLayerWidth(0));
            MobileUi.navigationState(tab, true);
            assertTrue(tab.isSelected());
            tab.performClick();
        }
        assertEquals(Arrays.asList(MediaGroup.TYPE_HOME, MediaGroup.TYPE_MUSIC, MobileNavigationShell.YOU), selected);
    }

    @Test public void verticalDragReclaimsSpaceAndDirectionChangeOrKeyboardRestoresIt() {
        Context c = context();
        LinearLayout content = MobileUi.column(c);
        LinearLayout tabs = MobileNavigationShell.destinations(c, id -> {});
        ScrollView scroll = new ScrollView(c);
        View rows = new View(c);
        rows.setMinimumHeight(1800);
        scroll.addView(rows, new FrameLayout.LayoutParams(-1, -2));
        content.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        MobileNavigationShell shell = new MobileNavigationShell(c, content, tabs);
        layout(shell);
        int visibleHeight = content.getHeight();
        assertFalse(shell.onStartNestedScroll(content, scroll, View.SCROLL_AXIS_HORIZONTAL));
        assertTrue(shell.onStartNestedScroll(content, scroll, View.SCROLL_AXIS_VERTICAL));
        shell.onNestedScrollAccepted(content, scroll, View.SCROLL_AXIS_VERTICAL);
        scroll.scrollTo(0, 130);
        assertTrue(scroll.canScrollVertically(-1));
        shell.onNestedScroll(scroll, 20, 0, 0, 0);
        assertEquals(View.VISIBLE, tabs.getVisibility());
        float original = ReflectionHelpers.getStaticField(android.animation.ValueAnimator.class, "sDurationScale");
        try {
            ReflectionHelpers.setStaticField(android.animation.ValueAnimator.class, "sDurationScale", 0f);
            shell.onNestedScroll(scroll, 0, 130, 0, 0);
            layout(shell);
            assertEquals(View.GONE, tabs.getVisibility());
            assertEquals(640, content.getHeight());
            shell.onNestedScroll(scroll, 0, -2, 0, 0);
            layout(shell);
            assertEquals(visibleHeight, content.getHeight());
            assertEquals(130, scroll.getScrollY());
            shell.onNestedScroll(scroll, 0, 40, 0, 0);
            shell.setKeyboardVisible(true);
            assertFalse(shell.onStartNestedScroll(content, scroll, View.SCROLL_AXIS_VERTICAL));
            shell.setKeyboardVisible(false);
            layout(shell);
            assertEquals(visibleHeight, content.getHeight());
            assertEquals(0f, tabs.getTranslationY(), 0f);
        } finally {
            ReflectionHelpers.setStaticField(android.animation.ValueAnimator.class, "sDurationScale", original);
        }
    }
}
