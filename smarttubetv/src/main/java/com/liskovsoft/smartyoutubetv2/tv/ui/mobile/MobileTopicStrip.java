package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.graphics.drawable.InsetDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import com.liskovsoft.smartyoutubetv2.tv.R;

/** Compact visual chips with the full 48dp hit area. */
final class MobileTopicStrip extends HorizontalScrollView {
    private final LinearLayout topics;
    private final int gap;

    MobileTopicStrip(Context context) {
        super(context);
        setId(R.id.mobile_topic_list);
        setHorizontalScrollBarEnabled(false);
        setClipToPadding(false);
        gap = MobileUi.dp(context, 4);
        setPadding(gap * 3, 0, gap * 3, gap);
        topics = new LinearLayout(context);
        topics.setGravity(Gravity.CENTER_VERTICAL);
        addView(topics);
    }

    Button topic(CharSequence title, boolean selected, Runnable action) {
        Context c = getContext();
        Button button = MobileUi.browseButton(c, title, action);
        button.setPadding(gap * 3, gap * 2, gap * 3, gap * 2);
        button.setBackground(new InsetDrawable(MobileUi.shapeStates(c,
                c.getColor(R.color.mobile_surface_raised), c.getColor(R.color.mobile_text_primary),
                true, 10), 0, gap, 0, gap));
        button.setSelected(selected);
        button.setSingleLine();
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.setMargins(gap, 0, gap, 0);
        topics.addView(button, params);
        if (selected) button.post(() -> {
            if (button.getWidth() == 0) return;
            int left = button.getLeft() - getScrollX();
            int right = left + button.getWidth();
            int available = getWidth() - getPaddingLeft() - getPaddingRight();
            if (left < 0) scrollBy(left - gap, 0);
            else if (right > available) scrollBy(right - available + gap, 0);
        });
        return button;
    }
}
