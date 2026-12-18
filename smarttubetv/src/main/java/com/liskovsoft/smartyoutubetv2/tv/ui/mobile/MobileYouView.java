package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.tv.R;
import java.util.List;
import java.util.function.Consumer;

/** The activity owns requests and cancels them on navigation or account changes. */
final class MobileYouView extends LinearLayout {
    private MobileShelf history, playlists;
    private TextView historyStatus, playlistStatus;
    private LinearLayout library;
    private final boolean signedIn;

    MobileYouView(Context context, Account account, List<BrowseSection> sections,
            Runnable accountAction, Consumer<BrowseSection> select) {
        super(context);
        signedIn = account != null;
        setOrientation(VERTICAL);
        setBackgroundColor(MobileUi.background(context));
        setPadding(0, 0, 0, MobileUi.dp(context, 24));
        LinearLayout profile = new LinearLayout(context);
        profile.setGravity(Gravity.CENTER_VERTICAL);
        profile.setPaddingRelative(MobileUi.dp(context, 16), MobileUi.dp(context, 8), MobileUi.dp(context, 16), MobileUi.dp(context, 16));
        ImageView avatar = new ImageView(context);
        avatar.setImageResource(R.drawable.mobile_account);
        avatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        profile.addView(avatar, new LinearLayout.LayoutParams(MobileUi.dp(context, 64), MobileUi.dp(context, 64)));
        String avatarUrl = account == null ? null : account.getAvatarImageUrl();
        if (avatarUrl != null && !avatarUrl.isEmpty())
            Glide.with(avatar).load(avatarUrl).circleCrop().placeholder(R.drawable.mobile_account)
                    .error(R.drawable.mobile_account).into(avatar);
        LinearLayout identity = MobileUi.column(context);
        TextView name = MobileUi.text(context, account == null ? context.getString(R.string.mobile_you)
                : account.getName() == null ? context.getString(R.string.mobile_account) : account.getName(), 24);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        identity.addView(name);
        Button accountButton = MobileUi.button(context,
                context.getString(account == null ? R.string.mobile_sign_in : R.string.mobile_switch_account),
                accountAction);
        accountButton.setTextSize(14);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-2, -2);
        buttonParams.setMarginStart(MobileUi.dp(context, 12));
        identity.addView(accountButton, buttonParams);
        profile.addView(identity, new LinearLayout.LayoutParams(0, -2, 1));
        addView(profile);

        LinearLayout collections = MobileUi.column(context);
        for (int id : new int[]{MediaGroup.TYPE_HISTORY, MediaGroup.TYPE_USER_PLAYLISTS}) {
            for (BrowseSection section : sections) {
                if (section.getId() != id || !section.isEnabled()) continue;
                boolean recent = id == MediaGroup.TYPE_HISTORY;
                collections.addView(MobileUi.collectionHeading(context, section.getTitle(), R.string.mobile_view_all,
                        () -> select.accept(section)));
                MobileShelf shelf = new MobileShelf(context, recent ? R.id.mobile_history_row : R.id.mobile_playlists_row);
                collections.addView(shelf, new LinearLayout.LayoutParams(-1, -2));
                TextView status = MobileUi.text(context, "", 14);
                status.setTextColor(context.getColor(R.color.mobile_text_secondary));
                status.setVisibility(GONE);
                collections.addView(status);
                if (recent) {
                    history = shelf;
                    historyStatus = status;
                } else {
                    playlists = shelf;
                    playlistStatus = status;
                    library = MobileUi.column(context);
                    collections.addView(library);
                }
            }
        }
        if (collections.getChildCount() > 0) addView(collections);
        MobileUi.menuDivider(this);
        for (BrowseSection s : sections) {
            if (s.getId() == MediaGroup.TYPE_SUBSCRIPTIONS && s.isEnabled()) {
                addView(MobileUi.menuRow(context, s.getTitle(), R.drawable.mobile_subscriptions, () -> select.accept(s)));
                break;
            }
        }
        for (BrowseSection s : sections) {
            int id = s.getId();
            if (!s.isEnabled() || id == MediaGroup.TYPE_HOME || id == MediaGroup.TYPE_MUSIC || id == MediaGroup.TYPE_SUBSCRIPTIONS
                    || id == MediaGroup.TYPE_SHORTS || id == MediaGroup.TYPE_HISTORY
                    || id == MediaGroup.TYPE_USER_PLAYLISTS || id == MediaGroup.TYPE_NOTIFICATIONS) continue;
            if (id == MediaGroup.TYPE_SETTINGS) MobileUi.menuDivider(this);
            addView(MobileUi.menuRow(context, s.getTitle(), s.getResId(), () -> select.accept(s)));
        }
    }

    boolean hasCollection(int sectionId) {
        return (sectionId == MediaGroup.TYPE_HISTORY ? history : playlists) != null;
    }

    void showCollection(int id, VideoGroup group, Consumer<Video> open, Consumer<Video> menu) {
        if (!hasCollection(id)) return;
        boolean recent = id == MediaGroup.TYPE_HISTORY;
        MobileShelf shelf = recent ? history : playlists;
        TextView status = recent ? historyStatus : playlistStatus;
        shelf.bind(group, open, menu);
        status.setOnClickListener(null);
        status.setClickable(false);
        status.setText(recent ? R.string.mobile_empty_history : signedIn
                ? R.string.mobile_empty_playlists : R.string.mobile_sign_in_library);
        status.setVisibility(shelf.getVisibility() == VISIBLE ? GONE : VISIBLE);
        if (!recent && signedIn) {
            library.removeAllViews();
            libraryLink(group, "WL", R.string.mobile_watch_later, R.drawable.mobile_history, open);
            libraryLink(group, "LL", R.string.mobile_liked_videos, R.drawable.lb_ic_thumb_up_outline, open);
        }
    }

    private void libraryLink(VideoGroup group, String id, int name, int icon, Consumer<Video> open) {
        String channelId = "VL" + id;
        // These are the service's account-relative playlist IDs. Prefer its full item,
        // including any reload key, when the destination appears on the first page.
        Video fallback = new Video();
        fallback.channelId = channelId;
        fallback.title = getContext().getString(name);
        Video target = fallback;
        if (group != null && group.getVideos() != null) {
            for (Video item : group.getVideos()) {
                if (id.equals(item.getPlaylistId()) || channelId.equals(item.channelId)) {
                    target = item;
                    break;
                }
            }
        }
        Video playlist = target;
        library.addView(MobileUi.menuRow(getContext(), getContext().getString(name), icon, () -> open.accept(playlist)));
    }

    void collectionError(int id, Runnable retry) {
        TextView status = id == MediaGroup.TYPE_HISTORY ? historyStatus : playlistStatus;
        if (status == null) return;
        status.setVisibility(VISIBLE);
        status.setText(R.string.mobile_library_retry);
        status.setMinHeight(MobileUi.dp(getContext(), 48));
        status.setOnClickListener(v -> {
            status.setVisibility(GONE);
            retry.run();
        });
        MobileUi.pillTouchFeedback(status);
    }
}
