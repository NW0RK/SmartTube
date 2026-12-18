package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.os.SystemClock;
import android.view.*;
import android.widget.TextView;

import com.github.vkay94.dtpv.DoubleTapPlayerAdapter;
import com.google.android.exoplayer2.DefaultRenderersFactory;
import com.google.android.exoplayer2.PlaybackParameters;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector;
import com.google.android.exoplayer2.ui.PlayerView;
import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 28)
@LooperMode(LooperMode.Mode.PAUSED)
public class MobilePlaybackHandoffTest {
    private ServiceController<MobilePlaybackService> service;
    private MobilePlaybackSession session;
    private SimpleExoPlayer player;
    private Context context;
    private MobilePlaybackFragment watch;
    private MobileMiniPlayer mini;
    private TextView hint;
    private MobileWatchGestures gestures;

    @Before public void setup() {
        context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.MobileTheme);
        service = Robolectric.buildService(MobilePlaybackService.class).create();
        session = ((MobilePlaybackService.LocalBinder) service.get().onBind(new Intent())).session();
        player = session.mPlayerInitializer.createPlayer(context, new DefaultRenderersFactory(context),
                new DefaultTrackSelector(), 1000);
        session.mPlayer = player;
        session.mExoPlayerController.setPlayer(player);
        watch = new MobilePlaybackFragment();
        watch.surface = LayoutInflater.from(context).inflate(R.layout.mobile_player_stage, null)
                .findViewById(R.id.mobile_player_surface);
        session.attachUi(watch);
        session.setVisible(watch, true);
        mini = new MobileMiniPlayer(context, session);
        layout(400, 730);
        hint = new TextView(context);
        hint.setVisibility(View.GONE);
        gestures = new MobileWatchGestures(session, hint, new DoubleTapPlayerAdapter(watch.surface));
    }

    @After public void teardown() {
        if (gestures != null) gestures.cancel();
        if (session != null) {
            session.detach(watch);
            mini.detach();
            session.mPlayer = null;
            session.mPlayerInitializer.release();
            session.mExoPlayerController.release();
        }
        if (service != null) service.destroy();
    }

    private void layout(int w, int h) {
        mini.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        mini.layout(0, 0, w, h);
    }

    @Test public void switchingViewsKeepsOnePlayerPositionAndIgnoresLateStops() {
        player.seekTo(31000);
        player.setPlayWhenReady(true);
        assertSame(player, watch.surface.getPlayer());
        session.attachMini(mini);
        assertNull(watch.surface.getPlayer());
        session.setVisible(watch, false);
        assertSame(player, mini.surface.getPlayer());
        MobileMiniPlayer search = new MobileMiniPlayer(context, session);
        session.attachMini(search);
        mini.detach();
        assertNull(mini.surface.getPlayer());
        assertSame(player, search.surface.getPlayer());
        session.setVisible(watch, true);
        search.detach();
        assertNull(search.surface.getPlayer());
        assertSame(player, watch.surface.getPlayer());
        assertTrue(player.getPlayWhenReady());
        assertEquals(31000, player.getCurrentPosition());
    }

    @Test public void miniResizeHideRestoreAndViewportChangeKeepTargetsAccessible() {
        session.attachMini(mini);
        View card = mini.findViewById(R.id.mobile_mini_card);
        View handle = mini.findViewById(R.id.mobile_mini_handle);
        int normal = card.getWidth();
        assertTrue(card.performAccessibilityAction(R.id.mobile_mini_resize, null));
        layout(400, 730);
        assertTrue(card.getWidth() > normal);
        assertTrue(card.performAccessibilityAction(R.id.mobile_mini_hide, null));
        layout(320, 210);
        assertEquals(View.INVISIBLE, card.getVisibility());
        assertEquals(View.VISIBLE, handle.getVisibility());
        assertTrue(handle.getWidth() >= MobileUi.dp(context, 48));
        assertTrue(handle.getX() + handle.getWidth() <= 320);
        handle.performClick();
        assertEquals(View.VISIBLE, card.getVisibility());
        assertTrue(card.getY() + card.getHeight() <= 210);
        assertTrue(card.getX() + card.getWidth() <= 320);
        assertSame(player, mini.surface.getPlayer());
    }

    @Test public void pinchOnlyChangesFullscreenVideoAndRestoresPreference() {
        View texture = watch.surface.getVideoSurfaceView();
        session.setZoomPercents(110);
        gestures.scaleBy(1.5f);
        assertEquals(1.1f, texture.getScaleX(), .01f);
        gestures.fullscreen(true);
        gestures.scaleBy(1.5f);
        assertEquals(1.65f, texture.getScaleX(), .01f);
        assertEquals(1f, watch.surface.getScaleX(), .01f);
        gestures.fullscreen(false);
        assertEquals(1.1f, texture.getScaleX(), .01f);
    }

    private void touch(int action, float x) {
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, x, 50f, 0);
        gestures.onTouch(watch.surface, event);
        event.recycle();
    }

    private void waitForSpeed(float speed) throws Exception {
        for (int i = 0; i < 100 && player.getPlaybackParameters().speed != speed; i++) {
            Thread.sleep(5);
            shadowOf(Looper.getMainLooper()).idle();
        }
        assertEquals(speed, player.getPlaybackParameters().speed, 0f);
    }

    @Test public void holdIsTemporaryAndKeepsOriginalPitchAndPreferences() throws Exception {
        player.setPlayWhenReady(true);
        PlaybackParameters initial = new PlaybackParameters(1.5f, .8f, true);
        player.setPlaybackParameters(initial);
        waitForSpeed(1.5f);
        touch(MotionEvent.ACTION_DOWN, 40);
        shadowOf(Looper.getMainLooper()).idleFor(ViewConfiguration.getLongPressTimeout() + 1, TimeUnit.MILLISECONDS);
        assertEquals(View.VISIBLE, hint.getVisibility());
        waitForSpeed(2f);
        assertEquals(1.5f, session.getSpeed(), 0f);
        touch(MotionEvent.ACTION_CANCEL, 40);
        assertEquals(View.GONE, hint.getVisibility());
        waitForSpeed(1.5f);
        assertEquals(initial, player.getPlaybackParameters());
        touch(MotionEvent.ACTION_DOWN, 40);
        touch(MotionEvent.ACTION_MOVE, 120);
        shadowOf(Looper.getMainLooper()).idleFor(ViewConfiguration.getLongPressTimeout() + 1, TimeUnit.MILLISECONDS);
        assertEquals(View.GONE, hint.getVisibility());
        touch(MotionEvent.ACTION_UP, 120);
    }
}
