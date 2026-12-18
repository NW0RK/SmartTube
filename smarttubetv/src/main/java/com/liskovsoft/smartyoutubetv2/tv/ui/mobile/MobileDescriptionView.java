package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.view.ViewCompat;
import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.clickable.LinkifyCompat;

import java.util.ArrayList;
import java.util.List;

import static com.liskovsoft.smartyoutubetv2.tv.ui.mobile.MobileUi.dp;

final class MobileDescriptionView extends LinearLayout {
    MobileDescriptionView(Context c, Video video, CharSequence description) {
        super(c);
        setOrientation(VERTICAL);
        int gap = getResources().getDimensionPixelSize(R.dimen.mobile_space);
        int page = getResources().getDimensionPixelSize(R.dimen.mobile_page_padding);
        setPadding(page, gap, page, page);
        if (!TextUtils.isEmpty(video.getTitleFull())) {
            TextView title = MobileUi.text(c, video.getTitleFull(), 18);
            title.setPadding(0, 0, 0, gap);
            title.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            ViewCompat.setAccessibilityHeading(title, true);
            addView(title);
        }

        if (!TextUtils.isEmpty(video.getAuthor())) {
            LinearLayout channel = new LinearLayout(c);
            channel.setGravity(Gravity.CENTER_VERTICAL);
            if (!TextUtils.isEmpty(video.authorImageUrl)) {
                ImageView avatar = new ImageView(c);
                avatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                channel.addView(avatar, new LayoutParams(dp(c, 28), dp(c, 28)));
                Glide.with(avatar).load(video.authorImageUrl).circleCrop()
                        .placeholder(R.drawable.mobile_account).error(R.drawable.mobile_account).into(avatar);
            }
            TextView author = MobileUi.text(c, video.getAuthor(), 14);
            author.setPaddingRelative(channel.getChildCount() == 0 ? 0 : gap, 0, 0, 0);
            author.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            channel.addView(author);
            channel.setPadding(0, 0, 0, gap);
            addView(channel);
        }

        List<String> details = new ArrayList<>();
        if (!TextUtils.isEmpty(video.likeCount)) details.add(c.getString(R.string.mobile_video_like_count, video.likeCount));
        String metadata = MobilePlaybackFragment.videoMetadata(video);
        if (!metadata.isEmpty()) details.add(metadata);
        if (!details.isEmpty()) {
            TextView stats = MobileUi.text(c, TextUtils.join("  ·  ", details), 14);
            stats.setPadding(0, gap, 0, page);
            stats.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            addView(stats);
        }

        TextView text = MobileUi.readingText(c, description);
        text.setId(R.id.mobile_description_text);
        text.setBackground(MobileUi.rounded(c, c.getColor(R.color.mobile_surface_raised)));
        text.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12));
        text.setLineSpacing(dp(c, 3), 1f);
        text.setTextIsSelectable(true);
        text.setLinkTextColor(c.getColor(R.color.mobile_link));
        text.setMovementMethod(LinkMovementMethod.getInstance());
        LinkifyCompat.addLinks(text, LinkifyCompat.WEB_URLS | LinkifyCompat.TIME_CODES,
                new LinkifyCompat.LinkifyClickHandler() {
                    @Override public void onUrlClick(String link) {
                        Utils.openUrlInternally(c, Uri.parse(link));
                    }
                    @Override public void onTimeClick(String timeCode) {
                        PlaybackPresenter.instance(c).setPosition(timeCode);
                    }
                });
        addView(text, new LayoutParams(-1, -2));
    }
}
