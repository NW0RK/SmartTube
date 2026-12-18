package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.view.ViewCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

import static com.liskovsoft.smartyoutubetv2.tv.ui.mobile.MobileUi.dp;

/** Fixed heading for the watch side panel and the bottom sheets. */
final class MobileSheetHeader extends LinearLayout {
    private final View grip;
    private final View sheet;
    private final Runnable close;
    private final int slop;
    private float startY;

    MobileSheetHeader(View sheet, CharSequence title, int closeLabel, Runnable back, Runnable close) {
        super(sheet.getContext());
        this.sheet = sheet;
        this.close = close;
        Context c = getContext();
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setOrientation(VERTICAL);
        grip = new View(c);
        grip.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        grip.setBackground(MobileUi.rounded(c, c.getColor(R.color.mobile_sheet_grip)));
        LayoutParams handle = new LayoutParams(dp(c, 36), dp(c, 4));
        handle.gravity = Gravity.CENTER_HORIZONTAL;
        handle.setMargins(0, dp(c, 8), 0, dp(c, 2));
        addView(grip, handle);

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int target = getResources().getDimensionPixelSize(R.dimen.mobile_touch_target);
        if (back != null) row.addView(MobileUi.browseIcon(c, R.drawable.mobile_back,
                c.getString(R.string.mobile_back), back), new LayoutParams(target, target));
        TextView heading = MobileUi.text(c, title, closeLabel == R.string.mobile_video_options_close ? 16 : 18);
        heading.setId(R.id.mobile_sheet_heading);
        heading.setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
        heading.setPaddingRelative(back == null ? dp(c, 16) : 0, dp(c, 8), dp(c, 4), dp(c, 8));
        heading.setTypeface(null, Typeface.BOLD);
        heading.setMaxLines(2);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        ViewCompat.setAccessibilityHeading(heading, true);
        ViewCompat.setAccessibilityPaneTitle(sheet, title);
        row.addView(heading, new LayoutParams(0, -2, 1));
        row.addView(MobileUi.browseIcon(c, R.drawable.mobile_clear, c.getString(closeLabel), close),
                new LayoutParams(target, target));
        addView(row, new LayoutParams(-1, -2));
        View line = new View(c);
        line.setBackgroundColor(c.getColor(R.color.mobile_divider));
        addView(line, new LayoutParams(-1, 1));
    }

    void update(boolean side, boolean menu) {
        grip.setVisibility(side ? GONE : VISIBLE);
        float r = getResources().getDimension(R.dimen.mobile_sheet_corner);
        GradientDrawable background = MobileUi.rounded(getContext(), getContext().getColor(
                menu ? R.color.mobile_surface : R.color.mobile_player_panel));
        boolean rtl = getResources().getConfiguration().getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        if (!side) background.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        else background.setCornerRadii(rtl ? new float[]{0, 0, r, r, r, r, 0, 0}
                : new float[]{r, r, 0, 0, 0, 0, r, r});
        sheet.setBackground(background);
        sheet.setClipToOutline(true);
        sheet.setTranslationY(0);
    }

    // Beginning a drag in the header keeps scrolling, text selection and seeking independent.
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (grip.getVisibility() != VISIBLE) return super.onTouchEvent(event);
        float distance = Math.max(0, event.getRawY() - startY - slop);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                sheet.animate().cancel();
                startY = event.getRawY() - sheet.getTranslationY();
                return true;
            case MotionEvent.ACTION_MOVE:
                sheet.setTranslationY(distance);
                return true;
            case MotionEvent.ACTION_UP:
                if (distance > Math.min(dp(getContext(), 64), sheet.getHeight() * .25f)) {
                    close.run();
                    return true;
                }
                if (distance == 0) performClick();
                returnToPosition();
                return true;
            case MotionEvent.ACTION_CANCEL:
                returnToPosition();
                return true;
            default:
                return true;
        }
    }

    @Override public boolean performClick() {
        return super.performClick();
    }

    private void returnToPosition() {
        if (!ValueAnimator.areAnimatorsEnabled()) sheet.setTranslationY(0);
        else sheet.animate().translationY(0).setDuration(getResources().getInteger(R.integer.mobile_motion_controls)).start();
    }
}
