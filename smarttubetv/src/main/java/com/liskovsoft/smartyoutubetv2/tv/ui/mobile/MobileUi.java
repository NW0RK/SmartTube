package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.*;
import android.content.res.ColorStateList;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import com.liskovsoft.smartyoutubetv2.tv.R;

final class MobileUi {
    static GradientDrawable rounded(Context c, int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(c.getResources().getDimension(R.dimen.mobile_corner));
        return shape;
    }

    static GradientDrawable pillSurface(Context c) {
        GradientDrawable surface = rounded(c, c.getColor(R.color.mobile_surface_raised));
        surface.setCornerRadius(dp(c, 12));
        return surface;
    }

    static GradientDrawable circle(Context c, int color) {
        GradientDrawable surface = rounded(c, color);
        surface.setShape(GradientDrawable.OVAL);
        return surface;
    }

    /** Compact pill with room for a 48dp tap target and scaled labels. */
    static android.graphics.drawable.InsetDrawable actionSurface(Context c, boolean transparent) {
        int fill = transparent ? Color.TRANSPARENT : c.getColor(R.color.mobile_surface_raised);
        return new android.graphics.drawable.InsetDrawable(shapeStates(c, fill, fill, false, 28),
                0, dp(c, 6), 0, dp(c, 6));
    }

    private static GradientDrawable feedbackShape(Context c, int color, int radius) {
        GradientDrawable shape = rounded(c, color);
        shape.setCornerRadius(dp(c, radius));
        return shape;
    }

    private static int pressedColor(Context c, int base) {
        int overlay = androidx.core.graphics.ColorUtils.calculateLuminance(base) > 0.7
                ? 0x26000000 : c.getColor(R.color.mobile_feedback);
        return androidx.core.graphics.ColorUtils.compositeColors(overlay, base);
    }

    // Whole-shape feedback: no expanding circular wave on rectangular or pill buttons.
    static StateListDrawable shapeStates(Context c, int normal, int selected,
            boolean selectable, int radius) {
        StateListDrawable states = new StateListDrawable();
        for (int state : new int[]{android.R.attr.state_pressed, android.R.attr.state_focused,
                android.R.attr.state_hovered}) {
            if (selectable) states.addState(new int[]{android.R.attr.state_selected, state},
                    feedbackShape(c, pressedColor(c, selected), radius));
            states.addState(new int[]{state}, feedbackShape(c, pressedColor(c, normal), radius));
        }
        if (selectable) states.addState(new int[]{android.R.attr.state_selected},
                feedbackShape(c, selected, radius));
        states.addState(new int[]{}, feedbackShape(c, normal, radius));
        return states;
    }

    static void browseFeedback(View view, boolean selectable) {
        Context c = view.getContext();
        view.setBackground(shapeStates(c, c.getColor(R.color.mobile_surface_raised),
                c.getColor(R.color.mobile_text_primary), selectable, 12));
    }

    static void pillTouchFeedback(View view) {
        Context c = view.getContext();
        boolean icon = view instanceof ImageButton
                || view instanceof Button && ((Button) view).getText().length() == 0;
        view.setBackground(shapeStates(c, Color.TRANSPARENT, Color.TRANSPARENT, false, icon ? 28 : 12));
    }

    static Button browseButton(Context c, CharSequence title, Runnable action) {
        Button b = button(c, title, action);
        browseFeedback(b, true);
        b.setTextColor(new ColorStateList(new int[][]{
                new int[]{-android.R.attr.state_enabled}, new int[]{android.R.attr.state_selected}, new int[]{}},
                new int[]{c.getColor(R.color.mobile_text_secondary), Color.BLACK, Color.WHITE}));
        return b;
    }

    static void navigationState(Button button, boolean selected) {
        button.setSelected(selected);
        if (Boolean.TRUE.equals(button.getTag(R.id.mobile_navigation_avatar))) return;
        int icon = (Integer) button.getTag(R.id.mobile_navigation_icon);
        if (selected && icon == R.drawable.mobile_home) icon = R.drawable.mobile_home_active;
        else if (selected && icon == R.drawable.mobile_music) icon = R.drawable.mobile_music_active;
        else if (selected && icon == R.drawable.mobile_account) icon = R.drawable.mobile_account_active;
        Context c = button.getContext();
        android.graphics.drawable.Drawable drawable = androidx.core.content.ContextCompat.getDrawable(c, icon).mutate();
        drawable.setTint(c.getColor(selected ? R.color.mobile_text_primary : R.color.mobile_text_secondary));
        navigationIcon(button, drawable);
    }

    static ImageButton browseIcon(Context c, int icon, String label, Runnable action) {
        ImageButton b = iconButton(c, icon, label, action);
        pillTouchFeedback(b);
        b.setMinimumWidth(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        return b;
    }

    static LinearLayout searchToolbar(Context c, EditText query, ImageButton clear,
            Runnable back, Runnable voice) {
        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(browseIcon(c, R.drawable.mobile_back, c.getString(R.string.mobile_back), back),
                new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        LinearLayout field = new LinearLayout(c);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setBackground(pillSurface(c));
        query.setSingleLine(true);
        query.setTextColor(Color.WHITE);
        query.setHintTextColor(c.getColor(R.color.mobile_text_secondary));
        query.setTextSize(16);
        query.setMinHeight(dp(c, 48));
        query.setPaddingRelative(dp(c, 12), dp(c, 8), 0, dp(c, 8));
        query.setBackgroundColor(Color.TRANSPARENT);
        field.addView(query, new LinearLayout.LayoutParams(0, -2, 1));
        field.addView(clear, new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        bar.addView(field, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(browseIcon(c, R.drawable.mobile_mic, c.getString(R.string.mobile_voice_search), voice),
                new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        bar.setPadding(0, dp(c, 8), 0, dp(c, 8));
        return bar;
    }
    static int background(Context c) {
        return c.getColor(R.color.mobile_background);
    }

    static int accent(Context c) {
        return c.getColor(R.color.mobile_accent);
    }

    static String clock(long ms) {
        long s = Math.max(0, ms) / 1000;
        return s >= 3600
                ? String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60);
    }

    static int dp(Context c, float n) {
        return Math.round(n * c.getResources().getDisplayMetrics().density);
    }

    static LinearLayout column(Context c) {
        LinearLayout v = new LinearLayout(c);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackgroundColor(background(c));
        return v;
    }

    static TextView text(Context c, CharSequence text, int size) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextColor(c.getColor(R.color.mobile_text_primary));
        v.setTextSize(size);
        v.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        return v;
    }

    static TextView readingText(Context c, CharSequence text) {
        TextView view = new TextView(c);
        view.setText(text);
        view.setTextColor(c.getColor(R.color.mobile_text_primary));
        view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, c.getResources().getDimension(R.dimen.mobile_reading_size));
        return view;
    }

    static Button button(Context c, CharSequence title, Runnable action) {
        Button b = new Button(c);
        b.setText(title);
        String glyph = String.valueOf(title);
        if ("‹".equals(glyph)) b.setContentDescription("Back");
        else if ("⚙".equals(glyph)) b.setContentDescription("Playback settings");
        else if ("◀".equals(glyph)) b.setContentDescription("Previous video");
        else if ("▶|".equals(glyph)) b.setContentDescription("Next video");
        else if ("🎙".equals(glyph)) b.setContentDescription("Voice search");
        b.setAllCaps(false);
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}},
                new int[]{c.getColor(R.color.mobile_text_secondary), c.getColor(R.color.mobile_text_primary)}));
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, c.getResources().getDimension(R.dimen.mobile_label_size));
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setMinHeight(dp(c, 48));
        b.setMinWidth(dp(c, 48));
        b.setBackground(shapeStates(c, c.getColor(R.color.mobile_surface), 0, false, 28));
        b.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    static android.widget.ImageButton iconButton(
            Context c, int icon, String label, Runnable action) {
        android.widget.ImageButton button = new android.widget.ImageButton(c);
        if (icon == R.drawable.ic_user) icon = R.drawable.mobile_account;
        button.setImageResource(icon);
        button.setColorFilter(Color.WHITE);
        button.setContentDescription(label);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12));
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pillTouchFeedback(button);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    static Button browseNavigation(Context c, int icon, String label, Runnable action) {
        if (icon == R.drawable.icon_home) icon = R.drawable.mobile_home;
        else if (icon == R.drawable.icon_music) icon = R.drawable.mobile_music;
        else if (icon == R.drawable.ic_user) icon = R.drawable.mobile_account;
        Button button = button(c, "", action);
        button.setContentDescription(label);
        button.setTooltipText(label);
        button.setTag(R.id.mobile_navigation_icon, icon);
        button.setPadding(0, 0, 0, 0);
        button.setBackground(shapeStates(c, Color.TRANSPARENT, 0, false, 12));
        button.setStateListAnimator(null);
        navigationState(button, false);
        return button;
    }

    static void centerIcon(Button button, String name, int size) {
        centerIcon(button, new MobilePlayerIcon(name), dp(button.getContext(), size));
    }

    private static void centerIcon(Button button, android.graphics.drawable.Drawable drawable, int px) {
        android.graphics.drawable.LayerDrawable icon = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[] {drawable});
        icon.setLayerSize(0, px, px);
        icon.setLayerGravity(0, Gravity.CENTER);
        button.setText("");
        button.setCompoundDrawables(null, null, null, null);
        button.setPadding(0, 0, 0, 0);
        button.setForeground(icon);
        button.setForegroundGravity(Gravity.FILL);
    }

    static void playerFeedback(Button button) {
        Context c = button.getContext();
        button.setBackgroundTintList(null);
        button.setBackground(shapeStates(c, Color.TRANSPARENT,
                Color.TRANSPARENT, true, 28));
        button.setStateListAnimator(null);
        button.setElevation(0);
    }

    static void subscriptionFeedback(Button button) {
        Context c = button.getContext();
        button.setBackgroundTintList(null);
        button.setBackground(shapeStates(c, c.getColor(R.color.mobile_text_primary),
                c.getColor(R.color.mobile_surface), true, 32));
        button.setElevation(0);
        button.setTextColor(new ColorStateList(new int[][]{new int[]{android.R.attr.state_selected}, new int[]{}},
            new int[]{c.getColor(R.color.mobile_text_primary), c.getColor(R.color.mobile_text_inverse)}));
    }

    static LinearLayout toolbar(Context c, CharSequence title, Runnable back) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(c, 8), dp(c, 4), dp(c, 8), dp(c, 4));
        row.setBackgroundColor(background(c));
        if (back != null) {
            row.addView(iconButton(c, R.drawable.mobile_back, c.getString(R.string.mobile_back), back),
                    new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        }
        TextView name = text(c, title, 20);
        name.setId(R.id.mobile_toolbar_title);
        name.setMinHeight(dp(c, 48));
        name.setGravity(Gravity.CENTER_VERTICAL);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setMaxLines(2);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        if (!(c instanceof MobilePlaybackActivity) && !(c instanceof MobileChannelActivity)
                && !(c instanceof MobileUploadsActivity) && !(c instanceof MobileBrowseActivity)) {
            android.widget.ImageButton player = iconButton(c, android.R.drawable.ic_media_play,
                    "Return to player", () -> c.startActivity(new android.content.Intent(c, MobilePlaybackActivity.class)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)));
            player.setId(R.id.mobile_return_to_player);
            player.setVisibility(MobilePlaybackService.hasSession() ? View.VISIBLE : View.GONE);
            row.addView(player, new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        }
        return row;
    }

    static LinearLayout watchToolbar(Context c) {
        LinearLayout row = toolbar(c, c.getString(R.string.mobile_brand_name), null);
        ImageView brand = new ImageView(c);
        brand.setImageResource(R.drawable.mobile_top_left);
        brand.setScaleType(ImageView.ScaleType.FIT_CENTER);
        brand.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(brand, 0, new LinearLayout.LayoutParams(dp(c, 40), dp(c, 32)));
        return row;
    }

    static void moreIcon(Button button) {
        button.setContentDescription(button.getContext().getString(R.string.mobile_more));
        centerIcon(button, "more", 24);
        pillTouchFeedback(button);
    }

    static void addButton(LinearLayout row, Button button) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(
                dp(row.getContext(), 4),
                dp(row.getContext(), 4),
                dp(row.getContext(), 4),
                dp(row.getContext(), 4));
        row.addView(button, p);
    }

    static void addBrowseButton(LinearLayout row, Button button) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                row.getOrientation() == LinearLayout.VERTICAL ? -1 : -2, -2);
        int space = dp(row.getContext(), 4);
        p.setMargins(space, space, space, space);
        row.addView(button, p);
    }

    static void navigationIcon(Button button, android.graphics.drawable.Drawable drawable) {
        centerIcon(button, drawable, button.getResources().getDimensionPixelSize(R.dimen.mobile_icon_size));
    }

    static void addSeparator(LinearLayout row) {
        Context c = row.getContext();
        View divider = new View(c);
        divider.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(c, 8), dp(c, 24));
        params.gravity = Gravity.CENTER_VERTICAL;

        row.addView(divider, params);
    }

    static void menuControl(TextView control) {
        Context c = control.getContext();
        control.setSingleLine(false);
        control.setMaxLines(Integer.MAX_VALUE);
        control.setEllipsize(null);
        control.setTextSize(16);
        control.setTextColor(Color.WHITE);
        control.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        control.setMinHeight(dp(c, 56));
        control.setMinimumHeight(dp(c, 56));
        control.setPaddingRelative(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        control.setBackground(shapeStates(c, Color.TRANSPARENT, 0, false, 0));
        if (control instanceof CompoundButton) {
            ColorStateList tint = new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{accent(c), c.getColor(R.color.mobile_text_secondary)});
            if (control instanceof Switch) {
                ((Switch) control).setThumbTintList(tint);
                ((Switch) control).setTrackTintList(tint.withAlpha(100));
                ((Switch) control).setSwitchPadding(dp(c, 16));
            } else ((CompoundButton) control).setButtonTintList(tint);
        }
        control.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
    }

    static Button menuRow(Context c, CharSequence title, int iconRes, Runnable action) {
        Button row = button(c, title, action);
        menuControl(row);
        android.graphics.drawable.Drawable icon = iconRes > 0
                ? androidx.core.content.ContextCompat.getDrawable(c, iconRes).mutate() : null;
        if (icon != null) {
            icon.setBounds(0, 0, dp(c, 24), dp(c, 24));
            icon.setTint(Color.WHITE);
        }
        MobilePlayerIcon arrow = new MobilePlayerIcon("chevron-right");
        arrow.setBounds(0, 0, dp(c, 18), dp(c, 18));
        arrow.setTint(c.getColor(R.color.mobile_text_secondary));
        row.setCompoundDrawablesRelative(icon, null, arrow, null);
        row.setCompoundDrawablePadding(dp(c, 16));
        return row;
    }

    static LinearLayout collectionHeading(Context c, CharSequence title, int actionName, Runnable select) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(0, dp(c, 4), dp(c, 12), dp(c, 4));
        TextView text = text(c, title, 18);
        text.setMinHeight(dp(c, 48));
        text.setTypeface(null, android.graphics.Typeface.BOLD);
        text.setGravity(Gravity.CENTER_VERTICAL);
        text.setOnClickListener(v -> select.run());
        pillTouchFeedback(text);
        androidx.core.view.ViewCompat.setAccessibilityHeading(text, true);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        Button open = button(c, c.getString(actionName), select);
        open.setTextSize(13);
        open.setContentDescription(c.getString(actionName) + ", " + title);
        open.setPadding(dp(c, 12), dp(c, 4), dp(c, 12), dp(c, 4));
        open.setBackground(new android.graphics.drawable.InsetDrawable(
                shapeStates(c, c.getColor(R.color.mobile_surface_raised), 0, false, 28),
                0, dp(c, 6), 0, dp(c, 6)));
        row.addView(open, new LinearLayout.LayoutParams(-2, -2));
        return row;
    }

    static void menuDivider(LinearLayout parent) {
        Context c = parent.getContext();
        View divider = new View(c);
        divider.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        divider.setBackgroundColor(c.getColor(R.color.mobile_divider));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(c, 1));
        params.setMargins(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        parent.addView(divider, params);
    }

    static void settingsControl(TextView control) {
        Context c = control.getContext();
        control.setTextSize(15);
        control.setTextColor(Color.WHITE);
        control.setGravity(Gravity.CENTER_VERTICAL);
        control.setMinHeight(dp(c, 56));
        control.setPaddingRelative(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        control.setBackground(shapeStates(c, c.getColor(R.color.mobile_surface_raised), 0, false, 12));
        if (control instanceof CompoundButton)
            ((CompoundButton) control).setButtonTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{accent(c), c.getColor(R.color.mobile_text_secondary)}));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(c, 4), 0, dp(c, 4));
        control.setLayoutParams(params);
    }

    static void addNavigation(LinearLayout row, Button button) {
        int height = row.getResources().getDimensionPixelSize(R.dimen.mobile_nav_min_height);
        row.addView(button, new LinearLayout.LayoutParams(0, height, 1f));
    }

    static void styleInput(EditText input) {
        Context c = input.getContext();
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(c.getColor(R.color.mobile_text_secondary));
        input.setTextSize(16);
        input.setMinHeight(dp(c, 48));
        input.setPaddingRelative(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        input.setBackground(rounded(c, c.getColor(R.color.mobile_surface)));
    }
}
