package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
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

/** Opaque navigation reserves measured space, including font scaling and window insets. */
final class MobileNavigationShell extends FrameLayout {
    static final String DESTINATION = "mobile_destination";
    static final int YOU = -2;

    static int requestedDestination(android.os.Bundle savedState, Intent intent) {
        // Restored selection belongs to the user; a consumed launch request must not override it.
        return savedState == null ? intent.getIntExtra(DESTINATION, -1) : -1;
    }
    private final View content;
    private final LinearLayout navigation;
    private boolean keyboard;
    private MobileMiniPlayer mini;

    MobileNavigationShell(Context c, View content, LinearLayout navigation) {
        super(c);
        this.content = content;
        this.navigation = navigation;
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
        });
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        if (!keyboard) measureChildWithMargins(navigation, widthSpec, 0, heightSpec, 0);
        int clearance = keyboard ? 0 : navigation.getMeasuredHeight();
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
        releasePlayer();
        super.onDetachedFromWindow();
    }

    static LinearLayout destinations(MobileActivity activity) {
        LinearLayout row = new LinearLayout(activity);
        addDestination(row, activity, R.drawable.icon_home, R.string.header_home, MediaGroup.TYPE_HOME);
        addDestination(row, activity, R.drawable.mobile_subscriptions, R.string.header_subscriptions,
                MediaGroup.TYPE_SUBSCRIPTIONS);
        addDestination(row, activity, R.drawable.ic_user, R.string.mobile_you, YOU);
        return row;
    }

    private static void addDestination(LinearLayout row, MobileActivity activity, int icon, int label, int destination) {
        MobileUi.addNavigation(row, MobileUi.browseNavigation(activity, icon, activity.getString(label), () -> {
            Intent intent = new Intent(activity, MobileBrowseActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            intent.putExtra(DESTINATION, destination);
            activity.startActivity(intent);
        }));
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
