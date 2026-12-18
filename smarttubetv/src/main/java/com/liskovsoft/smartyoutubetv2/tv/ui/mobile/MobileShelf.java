package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.function.Consumer;

/** Short, horizontally scrollable previews. Full collections use the paged feed. */
final class MobileShelf extends HorizontalScrollView {
    private final LinearLayout row;
    private final boolean channels;
    private final int space;
    // Video keeps a weak link to its originating group. Retain it for menu and playlist actions.
    private VideoGroup group;

    MobileShelf(Context context, int id) {
        super(context);
        setId(id);
        channels = id == R.id.mobile_channels_row;
        space = MobileUi.dp(context, 8);
        setClipToPadding(false);
        setHorizontalScrollBarEnabled(false);
        setPadding(space, 0, space, space);
        row = new LinearLayout(context);
        addView(row);
        setVisibility(GONE);
    }

    void bind(VideoGroup videos, Consumer<Video> open, Consumer<Video> menu) {
        group = videos;
        int old = getScrollX();
        row.removeAllViews();
        if (group != null && group.getVideos() != null) {
            for (Video item : group.getVideos()) {
                if (item.isExcluded()) continue;
                View card = channels ? channel(item) : video(item);
                card.setOnClickListener(v -> open.accept(item));
                card.setOnLongClickListener(v -> {
                    MobileDialogActivity.requestPopup(v, item.getTitle());
                    menu.accept(item);
                    return true;
                });
                MobileUi.pillTouchFeedback(card);
                row.addView(card);
                if (row.getChildCount() == (channels ? 24 : 12)) break;
            }
        }
        setVisibility(row.getChildCount() == 0 ? GONE : VISIBLE);
        if (old > 0) post(() -> scrollTo(old, 0));
    }

    private LinearLayout channel(Video item) {
        Context c = getContext();
        LinearLayout card = MobileUi.column(c);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(space / 2, space, space / 2, 0);
        card.setLayoutParams(new LinearLayout.LayoutParams(MobileUi.dp(c, 84), -2));
        ImageView avatar = new ImageView(c);
        avatar.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(avatar, new LinearLayout.LayoutParams(MobileUi.dp(c, 60), MobileUi.dp(c, 60)));
        Glide.with(avatar).asBitmap().load(item.getCardImageUrl()).circleCrop()
                .placeholder(R.drawable.mobile_account).error(R.drawable.mobile_account).into(avatar);
        TextView label = label(item.getTitleFull(), 12, 1);
        label.setGravity(Gravity.CENTER);
        card.addView(label, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    private LinearLayout video(Video item) {
        Context c = getContext();
        LinearLayout card = MobileUi.column(c);
        card.setPadding(space / 2, space / 2, space / 2, space);
        int width = Math.min(224, Math.max(164, c.getResources().getConfiguration().screenWidthDp / 2));
        card.setLayoutParams(new LinearLayout.LayoutParams(MobileUi.dp(c, width), -2));
        FrameLayout photo = new FrameLayout(c);
        photo.setBackground(MobileUi.rounded(c, c.getColor(R.color.mobile_surface)));
        photo.setClipToOutline(true);
        MobileThumbnailView image = new MobileThumbnailView(c, null);
        photo.addView(image, new FrameLayout.LayoutParams(-1, -2));
        TextView badge = label("", 11, 1);
        badge.setPadding(space / 2, 0, space / 2, 0);
        badge.setBackgroundResource(R.drawable.mobile_badge_bg);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.BOTTOM);
        params.setMarginEnd(space);
        params.bottomMargin = space;
        photo.addView(badge, params);
        MobileFeedAdapter.bindThumbnail(image, badge, item);
        card.addView(photo, new LinearLayout.LayoutParams(-1, -2));
        card.addView(label(item.getTitleFull(), 14, 2));
        if (item.hasVideo() && !TextUtils.isEmpty(item.getAuthor())) {
            TextView author = label(item.getAuthor(), 12, 1);
            author.setTextColor(c.getColor(R.color.mobile_text_secondary));
            card.addView(author);
        }
        return card;
    }

    private TextView label(CharSequence name, int size, int lines) {
        TextView text = MobileUi.text(getContext(), name, size);
        text.setMaxLines(lines);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setPadding(0, space / 2, 0, 0);
        text.setIncludeFontPadding(false);
        return text;
    }
}
