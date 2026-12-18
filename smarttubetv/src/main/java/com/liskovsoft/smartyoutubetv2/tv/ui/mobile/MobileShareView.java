package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.VideoShare;
import com.liskovsoft.smartyoutubetv2.tv.R;
import java.util.List;

import static com.liskovsoft.smartyoutubetv2.tv.ui.mobile.MobileUi.dp;

/** The same timestamp choice applies to the clipboard, Android sharesheet, QR and embed links. */
final class MobileShareView extends LinearLayout {
    MobileShareView(Context c, List<OptionItem> options, boolean startAt, Runnable close) {
        super(c);
        setOrientation(VERTICAL);
        int gap = dp(c, 8);
        setPadding(gap, gap, gap, gap);
        VideoShare link = (VideoShare) options.get(0).getData();
        for (OptionItem option : options) {
            VideoShare data = (VideoShare) option.getData();
            if (data.action == R.string.share_link) link = data;
        }
        VideoShare video = link;
        CheckBox time = new CheckBox(c);
        time.setId(R.id.mobile_share_time);
        MobileUi.menuControl(time);
        time.setText(c.getString(R.string.mobile_start_at, MobileUi.clock(video.seconds * 1000L)));
        time.setChecked(startAt && video.seconds > 0);
        time.setVisibility(video.seconds > 0 ? VISIBLE : GONE);

        int columns = getResources().getConfiguration().fontScale > 1.3f
                || getResources().getConfiguration().screenWidthDp < 360 ? 2 : 4;
        LinearLayout row = newRow();
        addChoice(row, R.string.mobile_copy_link, "link", () -> {
            video.setIncludeTime(time.isChecked());
            ClipboardManager clipboard = c.getSystemService(ClipboardManager.class);
            clipboard.setPrimaryClip(ClipData.newPlainText(c.getString(R.string.mobile_copy_link), video.url().toString()));
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(c, R.string.mobile_link_copied, Toast.LENGTH_SHORT).show();
            close.run();
        });
        for (OptionItem option : options) {
            if (row.getChildCount() == columns) row = newRow();
            VideoShare data = (VideoShare) option.getData();
            boolean qr = data.action == R.string.share_qr_link;
            boolean embed = data.action == R.string.share_embed_link;
            addChoice(row, qr ? R.string.mobile_share_qr : embed ? R.string.mobile_share_embed : R.string.mobile_watch_share,
                    qr ? "qr" : embed ? "embed" : "share", () -> {
                        data.setIncludeTime(time.isChecked());
                        option.onSelect(true);
                    });
        }
        if (video.seconds > 0) MobileUi.menuDivider(this);
        addView(time);
    }

    private LinearLayout newRow() {
        LinearLayout row = new LinearLayout(getContext());
        row.setBaselineAligned(false);
        addView(row, new LayoutParams(-1, -2));
        return row;
    }

    private void addChoice(LinearLayout row, int label, String icon, Runnable action) {
        Context c = getContext();
        LinearLayout choice = new LinearLayout(c) {
            @Override public CharSequence getAccessibilityClassName() {
                return android.widget.Button.class.getName();
            }
        };
        choice.setOrientation(VERTICAL);
        choice.setGravity(Gravity.CENTER_HORIZONTAL);
        choice.setContentDescription(c.getString(label));
        choice.setFocusable(true);
        choice.setOnClickListener(v -> action.run());
        choice.setPadding(dp(c, 2), dp(c, 10), dp(c, 2), dp(c, 8));
        MobileUi.pillTouchFeedback(choice);
        ImageView picture = new ImageView(c);
        picture.setImageDrawable(new MobilePlayerIcon(icon));
        int inset = dp(c, 14);
        picture.setPadding(inset, inset, inset, inset);
        picture.setBackground(MobileUi.circle(c, c.getColor(R.color.mobile_surface_raised)));
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        choice.addView(picture, new LayoutParams(dp(c, 52), dp(c, 52)));
        TextView name = MobileUi.text(c, c.getString(label), 13);
        name.setGravity(Gravity.CENTER);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        name.setPadding(0, dp(c, 8), 0, 0);
        choice.addView(name, new LayoutParams(-1, -2));
        row.addView(choice, new LayoutParams(0, -2, 1));
    }
}
