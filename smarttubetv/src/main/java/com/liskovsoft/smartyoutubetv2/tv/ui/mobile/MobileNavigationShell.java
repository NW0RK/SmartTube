package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomViewTarget;
import com.bumptech.glide.request.transition.Transition;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.tv.R;
import java.util.function.IntConsumer;

/** Shares the visible part of the bottom bar's height between the feed and mini-player. */
final class MobileNavigationShell extends FrameLayout {
    static final String DESTINATION = "mobile_destination";
    static final int YOU = -2;

    static int requestedDestination(android.os.Bundle savedState, Intent intent) {
        // Restored selection belongs to the user; a consumed launch request must not override it.
        return savedState == null ? intent.getIntExtra(DESTINATION, -1) : -1;
    }
    private final View content;
    private final LinearLayout navigation;
    private final int scrollThreshold;
    private int scrollDistance;
    private View hiddenBy;
    private boolean keyboard;
    private MobileMiniPlayer mini;

    MobileNavigationShell(Context c, View content, LinearLayout navigation) {
        super(c);
        this.content = content;
        this.navigation = navigation;
        scrollThreshold = ViewConfiguration.get(c).getScaledTouchSlop();
        setId(R.id.mobile_navigation_shell);
        setBackgroundColor(Color.BLACK);
        addView(content, new LayoutParams(-1, -1));
        if (content instanceof android.view.ViewGroup) {
            android.view.ViewGroup children = (android.view.ViewGroup) content;
            for (int i = 0; i < children.getChildCount(); i++) {
                if (children.getChildAt(i) instanceof ScrollView)
                    ((ScrollView) children.getChildAt(i)).setClipToPadding(false);
            }
        }
        navigation.setGravity(Gravity.CENTER_VERTICAL);
        navigation.setPadding(MobileUi.dp(c, 4), 0, MobileUi.dp(c, 4), 0);
        navigation.setBackgroundColor(c.getColor(R.color.mobile_navigation_bottom));
        if (c instanceof android.app.Activity)
            ((android.app.Activity) c).getWindow().setNavigationBarColor(Color.BLACK);
        navigation.setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.mobile_nav_min_height));
        navigation.setElevation(0);
        LayoutParams params = new LayoutParams(-1, -2, Gravity.BOTTOM);
        addView(navigation, params);
        setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom = insets.getSystemWindowInsetBottom();
            if (android.os.Build.VERSION.SDK_INT >= 30)
                bottom = insets.getInsets(android.view.WindowInsets.Type.systemBars()).bottom;
            else if (bottom > MobileUi.dp(c, 160)) bottom = 0;
            setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), bottom);
            if (android.os.Build.VERSION.SDK_INT >= 30)
                setKeyboardVisible(insets.isVisible(android.view.WindowInsets.Type.ime()));
            return insets.consumeSystemWindowInsets();
        });
        // adjustResize supplies a smaller window on Android 8–10. Hide navigation above the IME.
        getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                // The decor fits system windows and can consume IME visibility before it reaches us.
                android.view.WindowInsets window = getRootWindowInsets();
                if (window != null) setKeyboardVisible(window.isVisible(android.view.WindowInsets.Type.ime()));
            } else {
                android.graphics.Rect visible = new android.graphics.Rect();
                getWindowVisibleDisplayFrame(visible);
                setKeyboardVisible(getRootView().getHeight() - visible.bottom > MobileUi.dp(c, 160));
            }
            if (hiddenBy != null && (!hiddenBy.isShown() || !hiddenBy.canScrollVertically(-1)))
                showNavigation();
        });
    }

    // Observe only consumed, vertical nested scrolls. Restoring an offset and swiping
    // horizontally through a shelf must leave the bar alone.
    @Override public boolean onStartNestedScroll(View child, View target, int axes) {
        return !keyboard && (axes & SCROLL_AXIS_VERTICAL) != 0 && child == content;
    }

    @Override public void onNestedScrollAccepted(View child, View target, int axes) {
        super.onNestedScrollAccepted(child, target, axes);
        scrollDistance = 0;
    }

    @Override public void onNestedScroll(View target, int dx, int dy, int remainingX, int remainingY) {
        if (keyboard || dy == 0) return;
        if (dy < 0 || !target.canScrollVertically(-1)) {
            scrollDistance = 0;
            showNavigation();
        } else if (hiddenBy == null && (scrollDistance += dy) >= scrollThreshold) {
            hiddenBy = target;
            slideNavigation(false);
        }
    }

    void showNavigation() {
        if (hiddenBy == null) return;
        hiddenBy = null;
        slideNavigation(true);
    }

    private void slideNavigation(boolean show) {
        navigation.animate().cancel();
        navigation.setVisibility(VISIBLE);
        float end = show ? 0 : navigation.getMeasuredHeight();
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) {
            navigation.setTranslationY(end);
            navigation.setVisibility(show ? VISIBLE : GONE);
            requestLayout();
            return;
        }
        navigation.animate().translationY(end)
                .setDuration(getResources().getInteger(R.integer.mobile_motion_navigation))
                .setInterpolator(new android.view.animation.PathInterpolator(.2f, 0, 0, 1))
                .setUpdateListener(animation -> requestLayout())
                .withEndAction(() -> {
                    if (!show) navigation.setVisibility(GONE);
                }).start();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int clearance = 0;
        if (navigation.getVisibility() == VISIBLE) {
            measureChildWithMargins(navigation, widthSpec, 0, heightSpec, 0);
            clearance = Math.max(0, navigation.getMeasuredHeight() - Math.round(navigation.getTranslationY()));
        }
        ((LayoutParams) content.getLayoutParams()).bottomMargin = clearance;
        if (mini != null) ((LayoutParams) mini.getLayoutParams()).bottomMargin = clearance;
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        requestApplyInsets();
        if (getContext() instanceof MobileActivity && navigation.getChildCount() > 0)
            accountAvatar((Button) navigation.getChildAt(navigation.getChildCount() - 1));
    }

    void setKeyboardVisible(boolean visible) {
        if (keyboard == visible) return;
        keyboard = visible;
        navigation.animate().cancel();
        hiddenBy = null;
        scrollDistance = 0;
        navigation.setTranslationY(0f);
        navigation.setVisibility(visible ? GONE : VISIBLE);
        requestLayout();
    }

    void resumePlayer() {
        MobilePlaybackSession session = MobilePlaybackService.activeSession();
        if (session == null || mini != null && mini.isAttachedTo(session)) return;
        releasePlayer();
        mini = new MobileMiniPlayer(getContext(), session);
        addView(mini, new LayoutParams(-1, -1));
        session.attachMini(mini);
    }

    void releasePlayer() {
        if (mini != null) {
            mini.detach();
            removeView(mini);
            mini = null;
        }
    }

    @Override protected void onDetachedFromWindow() {
        navigation.animate().cancel();
        releasePlayer();
        super.onDetachedFromWindow();
    }

    static LinearLayout destinations(MobileActivity activity) {
        return destinations(activity, destination -> {
            Intent intent = new Intent(activity, MobileBrowseActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            intent.putExtra(DESTINATION, destination);
            activity.startActivity(intent);
        });
    }

    static LinearLayout destinations(Context c, IntConsumer select) {
        LinearLayout row = new LinearLayout(c);
        row.setId(R.id.mobile_tab_bar);
        addDestination(row, R.id.mobile_nav_home, R.drawable.mobile_home, R.string.header_home,
                () -> select.accept(MediaGroup.TYPE_HOME));
        addDestination(row, R.id.mobile_nav_music, R.drawable.mobile_music, R.string.header_music,
                () -> select.accept(MediaGroup.TYPE_MUSIC));
        addDestination(row, R.id.mobile_nav_you, R.drawable.mobile_account, R.string.mobile_you,
                () -> select.accept(YOU));
        return row;
    }

    private static void addDestination(LinearLayout row, int id, int icon, int label, Runnable action) {
        Context c = row.getContext();
        Button button = MobileUi.browseNavigation(c, icon, c.getString(label), action);
        button.setId(id);
        MobileUi.addNavigation(row, button);
    }

    static void accountAvatar(Button button) {
        Account account = MediaServiceManager.instance().getSelectedAccount();
        String url = account == null ? null : account.getAvatarImageUrl();
        if (url == null || url.isEmpty()) {
            Glide.with(button).clear(button);
            fallbackAvatar(button);
            return;
        }
        Glide.with(button).load(url).circleCrop().into(new CustomViewTarget<Button, Drawable>(button) {
            @Override public void onResourceReady(@NonNull Drawable drawable, @Nullable Transition<? super Drawable> transition) {
                button.setTag(R.id.mobile_navigation_avatar, true);
                android.graphics.drawable.GradientDrawable ring = new android.graphics.drawable.GradientDrawable();
                ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                ring.setStroke(MobileUi.dp(button.getContext(), 2), Color.WHITE);
                android.graphics.drawable.StateListDrawable outline = new android.graphics.drawable.StateListDrawable();
                outline.addState(new int[]{android.R.attr.state_selected}, ring);
                MobileUi.navigationIcon(button, new android.graphics.drawable.LayerDrawable(new Drawable[]{drawable, outline}));
            }
            @Override protected void onResourceCleared(@Nullable Drawable placeholder) { fallbackAvatar(button); }
            @Override public void onLoadFailed(@Nullable Drawable error) { fallbackAvatar(button); }
        });
    }

    private static void fallbackAvatar(Button button) {
        button.setTag(R.id.mobile_navigation_avatar, false);
        MobileUi.navigationState(button, button.isSelected());
    }
}
