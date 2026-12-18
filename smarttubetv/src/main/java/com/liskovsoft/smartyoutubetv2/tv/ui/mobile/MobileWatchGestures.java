package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.TextView;

import com.github.vkay94.dtpv.DoubleTapPlayerAdapter;
import com.liskovsoft.smartyoutubetv2.tv.R;

/** Only the unobstructed video accepts holds and pinch. Buttons and the timeline own their touches. */
final class MobileWatchGestures implements View.OnTouchListener {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final MobilePlaybackSession session;
    private final TextView hint;
    private final DoubleTapPlayerAdapter taps;
    private final ScaleGestureDetector pinch;
    private final int slop;
    private final Runnable hide;
    private final Runnable hold;
    private float downX, downY;
    private boolean holding, multiTouch, fullscreen, tracking;
    private float zoom = 1f;

    MobileWatchGestures(MobilePlaybackSession session, TextView hint, DoubleTapPlayerAdapter taps) {
        this.session = session;
        this.hint = hint;
        this.taps = taps;
        slop = ViewConfiguration.get(hint.getContext()).getScaledTouchSlop();
        hide = () -> hint.setVisibility(View.GONE);
        hold = () -> {
            if (tracking && !multiTouch && !taps.isInDoubleTapMode() && session.startSpeedHold()) {
                holding = true;
                cancelTap();
                show(hint.getContext().getString(R.string.mobile_speed_hold));
            }
        };
        pinch = new ScaleGestureDetector(hint.getContext(), new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector detector) {
                scaleBy(detector.getScaleFactor());
                return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
    }

    void scaleBy(float factor) {
        if (!fullscreen || !(factor > 0)) return;
        zoom = Math.max(1f, Math.min(4f, zoom * factor));
        session.setGestureZoom(zoom);
        show(zoom == 1f ? hint.getContext().getString(R.string.mobile_zoom_original)
                : hint.getContext().getString(R.string.mobile_zoom_level, zoom));
    }

    private void show(String label) {
        handler.removeCallbacks(hide);
        hint.setText(label);
        hint.setVisibility(View.VISIBLE);
    }

    void fullscreen(boolean enabled) {
        if (fullscreen == enabled) return;
        fullscreen = enabled;
        cancel();
    }

    private void cancelTap() {
        long now = SystemClock.uptimeMillis();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, downX, downY, 0);
        taps.onTouchEvent(cancel);
        cancel.recycle();
    }

    private void stopHold() {
        handler.removeCallbacks(hold);
        if (holding) {
            holding = false;
            session.stopSpeedHold();
            hide.run();
        }
    }

    void cancel() {
        if (tracking) cancelTap();
        tracking = multiTouch = false;
        stopHold();
        handler.removeCallbacks(hide);
        hide.run();
        if (zoom != 1f) {
            zoom = 1f;
            session.setGestureZoom(1f);
        }
    }

    @Override public boolean onTouch(View view, MotionEvent event) {
        int action = event.getActionMasked();
        if (fullscreen) pinch.onTouchEvent(event);
        if (action == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            tracking = true;
            multiTouch = false;
            taps.onTouchEvent(event);
            if (!taps.isInDoubleTapMode()) handler.postDelayed(hold, ViewConfiguration.getLongPressTimeout());
            return true;
        }
        if (!tracking) return true;
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            multiTouch = true;
            stopHold();
            cancelTap();
        }
        if (action == MotionEvent.ACTION_MOVE && !holding &&
                Math.hypot(event.getX() - downX, event.getY() - downY) > slop) {
            handler.removeCallbacks(hold);
        }
        if (!multiTouch && !holding) taps.onTouchEvent(event);
        if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
            tracking = false;
            stopHold();
            if (multiTouch) handler.postDelayed(hide, 700);
        }
        return true;
    }
}
