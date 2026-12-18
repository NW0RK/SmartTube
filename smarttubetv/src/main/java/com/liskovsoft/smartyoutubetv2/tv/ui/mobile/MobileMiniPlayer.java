package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;

import com.google.android.exoplayer2.ui.PlayerView;
import com.liskovsoft.smartyoutubetv2.tv.R;

/** In-app video overlay. Only the card and its edge handle participate in hit testing. */
final class MobileMiniPlayer extends FrameLayout {
    /** Session state is relative to the usable viewport, including when the IME is visible. */
    static final class Position {
        float x = Float.NaN, y = 1, size;
        int edge;
    }

    final PlayerView surface;
    private final Position position;
    private final FrameLayout card;
    private final Button play, close, handle;
    private final int inset, target, slop;
    private final ScaleGestureDetector scale;
    private final GestureDetector taps;
    private MobilePlaybackSession session;
    private float startX, startY, originX, originY, velocityX;
    private boolean tracking, moving, resizing, buttonTouch, handleTouch;
    private int minWidth, maxWidth, cardWidth, cardHeight;

    MobileMiniPlayer(Context context, MobilePlaybackSession playback) {
        super(context);
        session = playback;
        position = playback.miniPosition;
        inset = getResources().getDimensionPixelSize(R.dimen.mobile_space);
        target = getResources().getDimensionPixelSize(R.dimen.mobile_touch_target);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        card = (FrameLayout) LayoutInflater.from(context).inflate(R.layout.mobile_player_stage, this, false);
        card.setId(R.id.mobile_mini_card);
        card.setBackground(MobileUi.rounded(context, Color.BLACK));
        card.setClipToOutline(true);
        card.setElevation(MobileUi.dp(context, 4));
        card.setContentDescription(context.getString(R.string.mobile_mini_expand));
        card.setOnClickListener(v -> {
            if (session != null) {
                position.edge = 0;
                context.startActivity(new Intent(context, MobilePlaybackActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            }
        });
        card.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.mobile_mini_resize,
                        context.getString(R.string.mobile_mini_resize)));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.mobile_mini_hide,
                        context.getString(R.string.mobile_mini_hide)));
            }

            @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == R.id.mobile_mini_resize) toggleSize();
                else if (action == R.id.mobile_mini_hide) hideAt(position.x < .5f ? -1 : 1);
                else return super.performAccessibilityAction(host, action, args);
                return true;
            }
        });
        surface = card.findViewById(R.id.mobile_player_surface);
        surface.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addView(card);
        play = control(R.id.mobile_mini_play, R.string.mobile_mini_play, "play", v -> {
            if (session != null) {
                session.setPlayWhenReady(!session.getPlayWhenReady());
                refresh();
            }
        });
        close = control(R.id.mobile_mini_close, R.string.mobile_mini_close, "close", v -> {
            if (session != null) session.finish();
        });
        card.addView(play, new LayoutParams(target, target, Gravity.TOP | Gravity.START));
        card.addView(close, new LayoutParams(target, target, Gravity.TOP | Gravity.END));
        handle = control(R.id.mobile_mini_handle, R.string.mobile_mini_restore, "chevron-right", v -> restore());
        handle.setBackground(MobileUi.shapeStates(context, context.getColor(R.color.mobile_surface_raised), 0, false, 12));
        handle.setElevation(MobileUi.dp(context, 4));
        addView(handle, new LayoutParams(target, target));
        scale = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector detector) {
                if (maxWidth > minWidth && position.edge == 0) {
                    position.size = unit((cardWidth * detector.getScaleFactor() - minWidth) / (maxWidth - minWidth));
                    place();
                }
                return true;
            }
        });
        scale.setQuickScaleEnabled(false);
        taps = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent event) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent event) {
                if (!moving && !resizing && !buttonTouch && session != null) card.performClick();
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent event) {
                if (!buttonTouch && !handleTouch && session != null) toggleSize();
                return true;
            }
            @Override public boolean onFling(MotionEvent start, MotionEvent end, float vx, float vy) {
                if (Math.abs(vx) > Math.abs(vy) * 1.3f) velocityX = vx;
                return true;
            }
        });
        taps.setIsLongpressEnabled(false);
        refresh();
    }

    private Button control(int id, int label, String icon, OnClickListener listener) {
        Button result = MobileUi.button(getContext(), "", () -> {});
        result.setId(id);
        result.setOnClickListener(listener);
        result.setContentDescription(getContext().getString(label));
        MobileUi.playerFeedback(result);
        result.setBackground(new android.graphics.drawable.InsetDrawable(
                MobileUi.shapeStates(getContext(), 0x99000000, 0, false, 24), MobileUi.dp(getContext(), 5)));
        MobileUi.centerIcon(result, icon, 23);
        return result;
    }

    void refresh() {
        if (session == null) return;
        boolean playing = session.getPlayWhenReady();
        play.setContentDescription(getContext().getString(playing ? R.string.mobile_mini_pause : R.string.mobile_mini_play));
        MobileUi.centerIcon(play, playing ? "pause" : "play", 23);
        setKeepScreenOn(playing && position.edge == 0);
    }

    boolean isAttachedTo(MobilePlaybackSession playback) { return session == playback; }

    void detach() {
        if (session != null) session.detachMini(this);
        session = null;
        setKeepScreenOn(false);
        setVisibility(GONE);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        if (Float.isNaN(position.x)) position.x = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 0 : 1;
        maxWidth = Math.max(1, Math.min(Math.min(w - inset * 2, (h - inset * 2) * 16 / 9),
                getResources().getDimensionPixelSize(R.dimen.mobile_mini_max_width)));
        minWidth = Math.min(maxWidth, Math.max(getResources().getDimensionPixelSize(R.dimen.mobile_mini_min_width),
                Math.round(Math.min(w, maxWidth) * .5f)));
        measureCard();
        super.onMeasure(widthSpec, heightSpec);
    }

    private static float unit(float value) { return Math.max(0f, Math.min(1f, value)); }
    private int travelX() { return Math.max(1, getWidth() - 2 * inset - cardWidth); }
    private int travelY() { return Math.max(1, getHeight() - 2 * inset - cardHeight); }

    private void measureCard() {
        cardWidth = minWidth + Math.round(position.size * (maxWidth - minWidth));
        cardHeight = cardWidth * 9 / 16;
        LayoutParams params = (LayoutParams) card.getLayoutParams();
        if (params.width != cardWidth || params.height != cardHeight) {
            params.width = cardWidth;
            params.height = cardHeight;
            params.gravity = Gravity.LEFT | Gravity.TOP;
        }
    }

    private void place() {
        int previousWidth = cardWidth;
        measureCard();
        if (previousWidth != cardWidth) card.requestLayout();
        card.setX(inset + position.x * travelX());
        card.setY(inset + position.y * travelY());
        boolean hidden = position.edge != 0;
        card.setVisibility(hidden ? INVISIBLE : VISIBLE);
        handle.setVisibility(hidden ? VISIBLE : GONE);
        if (hidden) {
            handle.setScaleX(position.edge < 0 ? 1 : -1);
            handle.setX(position.edge < 0 ? 0 : getWidth() - target);
            handle.setY(Math.max(0, Math.min(getHeight() - target, card.getY() + (cardHeight - target) / 2f)));
        }
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (!moving) place();
    }

    private void toggleSize() {
        position.size = position.size >= .5f ? 0 : 1;
        place();
    }

    private void hideAt(int side) {
        position.edge = side;
        position.x = side < 0 ? 0 : 1;
        place();
        refresh();
    }

    private void restore() {
        position.edge = 0;
        place();
        refresh();
    }

    private static boolean hit(View v, float x, float y) {
        return v.getVisibility() == VISIBLE && x >= v.getX() && y >= v.getY()
                && x < v.getX() + v.getWidth() && y < v.getY() + v.getHeight();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        float x = event.getX(), y = event.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            handleTouch = hit(handle, x, y);
            if (session == null || !handleTouch && !hit(card, x, y)) return false;
            tracking = true;
            moving = resizing = false;
            velocityX = 0;
            startX = x;
            startY = y;
            originX = card.getX();
            originY = card.getY();
            buttonTouch = handleTouch || hit(play, x - originX, y - originY) || hit(close, x - originX, y - originY);
        }
        if (!tracking) return false;
        float dx = x - startX, dy = y - startY;
        boolean moved = Math.hypot(dx, dy) > slop;
        if (!moving && !resizing && (action == MotionEvent.ACTION_POINTER_DOWN ||
                action == MotionEvent.ACTION_MOVE && moved)) {
            if (buttonTouch) {
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
            }
            if (handleTouch) restore();
            moving = true;
        }
        if (action == MotionEvent.ACTION_POINTER_DOWN) resizing = true;
        scale.onTouchEvent(event);
        if (!buttonTouch) taps.onTouchEvent(event);
        if (buttonTouch && !moving && !resizing) super.dispatchTouchEvent(event);
        if (moving && !resizing && action == MotionEvent.ACTION_MOVE) {
            card.setX(Math.max(-cardWidth / 2f, Math.min(getWidth() - cardWidth / 2f, originX + dx)));
            card.setY(inset + unit((originY + dy - inset) / travelY()) * travelY());
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            tracking = false;
            if (moving && !resizing && action == MotionEvent.ACTION_UP) {
                position.x = unit((card.getX() - inset) / travelX());
                position.y = unit((card.getY() - inset) / travelY());
                if (card.getX() < -cardWidth * .25f || velocityX < -MobileUi.dp(getContext(), 1100)) hideAt(-1);
                else if (card.getX() + cardWidth * .75f > getWidth() || velocityX > MobileUi.dp(getContext(), 1100)) hideAt(1);
            }
            moving = false;
            place();
        }
        return true;
    }
}
