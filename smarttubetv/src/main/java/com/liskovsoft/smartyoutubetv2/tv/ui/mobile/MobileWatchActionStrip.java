package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import com.liskovsoft.smartyoutubetv2.tv.R;

import static com.liskovsoft.smartyoutubetv2.tv.ui.mobile.MobileUi.dp;

/** Scrollable watch actions. The player owns presenter bindings and button state. */
final class MobileWatchActionStrip extends HorizontalScrollView {
    interface Buttons {
        Button add(LinearLayout row, int action, String label);
    }

    private final LinearLayout row, reactions;
    private final Button share;
    private final int target, iconSize;
    private int labelWidth, previousRange;

    MobileWatchActionStrip(Context c, Buttons buttons, Runnable download) {
        super(c);
        setHorizontalScrollBarEnabled(false);
        setHorizontalFadingEdgeEnabled(true);
        setFadingEdgeLength(dp(c, 20));
        setPaddingRelative(dp(c, 8), 0, dp(c, 4), 0);
        target = getResources().getDimensionPixelSize(R.dimen.mobile_touch_target);
        iconSize = dp(c, 22);
        row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBaselineAligned(false);
        addView(row);

        reactions = new LinearLayout(c);
        reactions.setBaselineAligned(false);
        reactions.setGravity(Gravity.CENTER_VERTICAL);
        reactions.setBackground(MobileUi.actionSurface(c, false));
        reactions.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.setMargins(dp(c, 4), 0, dp(c, 4), 0);
        row.addView(reactions, params);
        Button like = buttons.add(reactions, R.id.action_thumbs_up, c.getString(R.string.action_like));
        decorate(like, "like", true);
        like.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        View divider = new View(c);
        divider.setBackgroundColor(c.getColor(R.color.mobile_divider));
        reactions.addView(divider, new LinearLayout.LayoutParams(dp(c, 1), dp(c, 24)));
        Button dislike = buttons.add(reactions, R.id.action_thumbs_down, "");
        dislike.setContentDescription(c.getString(R.string.mobile_watch_dislike));
        dislike.setBackground(MobileUi.actionSurface(c, true));
        dislike.setLayoutParams(new LinearLayout.LayoutParams(target, target));
        MobileUi.centerIcon(dislike, "dislike", 22);

        share = buttons.add(row, R.id.action_share, c.getString(R.string.mobile_watch_share));
        decorate(share, "share", false);
        share.setContentDescription(share.getText());
        share.setTooltipText(share.getText());
        share.setMinimumWidth(target);
        decorate(buttons.add(row, R.id.action_playlist_add, c.getString(R.string.mobile_watch_save)), "save", false);
        Button downloadButton = MobileUi.button(c, c.getString(R.string.mobile_download), download);
        decorate(downloadButton, "download", false);
        MobileUi.addButton(row, downloadButton);
    }

    private void decorate(Button button, String name, boolean grouped) {
        Context c = getContext();
        // Some Android versions copy the inset background's padding when it is applied.
        button.setBackground(MobileUi.actionSurface(c, grouped));
        MobilePlayerIcon icon = new MobilePlayerIcon(name);
        icon.setBounds(0, 0, iconSize, iconSize);
        button.setCompoundDrawablesRelative(icon, null, null, null);
        button.setCompoundDrawablePadding(dp(c, 8));
        button.setPaddingRelative(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        button.setSingleLine(true);
        button.setStateListAnimator(null);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        super.onMeasure(widthSpec, heightSpec);
        if (MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED) return;
        // The count may arrive later and the user's text scale may vary. Keep
        // the full arrow in view even when there isn't room for its label.
        boolean iconOnly = share.length() == 0;
        if (!iconOnly) labelWidth = share.getMeasuredWidth();
        int available = getMeasuredWidth() - getPaddingLeft() - getPaddingRight()
                - reactions.getMeasuredWidth() - margins(reactions) - margins(share);
        boolean compact = available < labelWidth + getHorizontalFadingEdgeLength();
        if (compact == iconOnly) return;

        share.getLayoutParams().width = compact ? target : ViewGroup.LayoutParams.WRAP_CONTENT;
        int inset = compact ? (target - iconSize) / 2 : dp(getContext(), 12);
        share.setCompoundDrawablePadding(compact ? 0 : dp(getContext(), 8));
        share.setPaddingRelative(inset, share.getPaddingTop(), inset, share.getPaddingBottom());
        share.setText(compact ? "" : share.getContentDescription());
        super.onMeasure(widthSpec, heightSpec);
    }

    private int margins(View child) {
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
        return params.leftMargin + params.rightMargin;
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        // In RTL the leading edge moves when the like count arrives. Preserve
        // deliberate scrolling towards Save or Download.
        boolean atStart = getScrollX() >= previousRange;
        super.onLayout(changed, left, top, right, bottom);
        previousRange = Math.max(0, row.getWidth() + getPaddingLeft() + getPaddingRight() - getWidth());
        if (atStart && getLayoutDirection() == LAYOUT_DIRECTION_RTL) scrollTo(previousRange, 0);
    }
}
