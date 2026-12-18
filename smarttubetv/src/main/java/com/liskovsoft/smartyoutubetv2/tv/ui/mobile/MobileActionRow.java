package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.widget.Button;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.Action;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.tv.R;

/** Flat icon rows. Presenter ordering, localization and option callbacks stay intact. */
final class MobileActionRow {
    private MobileActionRow() {}

    static Button create(Context c, OptionItem item, CharSequence label, Runnable select) {
        CharSequence title = item.getTitle();
        if (matches(c, title, R.string.dialog_add_to_playlist)) label = c.getString(R.string.mobile_save_playlist_action);
        if (matches(c, title, R.string.add_video_to_watch_later)) label = c.getString(R.string.mobile_watch_later_action);
        if (matches(c, title, R.string.subscribe_unsubscribe_from_channel)) label = c.getString(R.string.mobile_subscription_action);
        Button row = MobileUi.button(c, label, select);
        MobileUi.menuControl(row);
        row.setTextAlignment(android.view.View.TEXT_ALIGNMENT_VIEW_START);
        row.setStateListAnimator(null);
        row.setPaddingRelative(MobileUi.dp(c, 18), MobileUi.dp(c, 12), MobileUi.dp(c, 16), MobileUi.dp(c, 12));
        Drawable icon = icon(c, item);
        int size = c.getResources().getDimensionPixelSize(R.dimen.mobile_icon_size);
        icon.setBounds(0, 0, size, size);
        icon.setTint(c.getColor(R.color.mobile_text_primary));
        Drawable end = null;
        if (matches(c, title, R.string.mobile_video_actions, R.string.mobile_advanced_actions)) {
            end = new MobilePlayerIcon("chevron-right");
            end.setTint(c.getColor(R.color.mobile_text_secondary));
            end.setBounds(0, 0, MobileUi.dp(c, 18), MobileUi.dp(c, 18));
        }
        row.setCompoundDrawablesRelative(icon, null, end, null);
        row.setCompoundDrawablePadding(MobileUi.dp(c, 20));
        return row;
    }

    private static Drawable icon(Context c, OptionItem item) {
        if (item.getData() instanceof Action) {
            Action action = (Action) item.getData();
            int id = (int) action.getId();
            if (id == R.id.action_share) return new MobilePlayerIcon("share");
            if (id == R.id.action_info) return new MobilePlayerIcon("info");
            if (id == R.id.action_thumbs_up) return new MobilePlayerIcon("like");
            if (id == R.id.action_thumbs_down) return new MobilePlayerIcon("dislike");
            if (id == R.id.action_playback_queue) return new MobilePlayerIcon("queue");
            if (id == R.id.action_chat) return new MobilePlayerIcon("comment");
            if (id == R.id.action_playlist_add) return new MobilePlayerIcon("save");
            if (id == R.id.action_pip) return new MobilePlayerIcon("pip");
            if (id == R.id.action_video_speed) return new MobilePlayerIcon("speed");
            if (id == R.id.lb_control_closed_captioning) return new MobilePlayerIcon("captions");
            if (id == R.id.action_search) return new MobilePlayerIcon("search");
            if (id == R.id.action_channel) return ContextCompat.getDrawable(c, R.drawable.mobile_account).mutate();
            if (id == R.id.action_subscribe) return ContextCompat.getDrawable(c, R.drawable.mobile_subscriptions).mutate();
            if (id == R.id.lb_control_high_quality) return new MobilePlayerIcon("settings");
            Drawable source = action.getIcon();
            if (source != null && source.getConstantState() != null)
                return source.getConstantState().newDrawable(c.getResources()).mutate();
        }
        // The shared video menu uses anonymous OptionItems. Match the app's own
        // translated resources only for artwork, never to decide what a tap does.
        CharSequence title = item.getTitle();
        if (matches(c, title, R.string.mobile_advanced_actions)) return new MobilePlayerIcon("settings");
        if (matches(c, title, R.string.mobile_video_actions)) return new MobilePlayerIcon("video");
        if (matches(c, title, R.string.action_high_quality)) return new MobilePlayerIcon("quality");
        if (matches(c, title, R.string.pin_channel, R.string.pin_playlist, R.string.pin_unpin_from_sidebar,
                R.string.pin_unpin_playlist, R.string.pin_unpin_channel, R.string.unpin_from_sidebar))
            return new MobilePlayerIcon("pin");
        if (matches(c, title, R.string.add_video_to_watch_later)) return new MobilePlayerIcon("clock");
        if (matches(c, title, R.string.dialog_add_to_playlist, R.string.action_playlist_add,
                R.string.save_playlist)) return new MobilePlayerIcon("save");
        if (matches(c, title, R.string.add_video_to_new_playlist, R.string.create_playlist,
                R.string.add_to_playback_queue)) return new MobilePlayerIcon("playlist");
        if (matches(c, title, R.string.open_playlist, R.string.action_playback_queue,
                R.string.remove_from_playback_queue)) return new MobilePlayerIcon("queue");
        if (matches(c, title, R.string.play_next)) return new MobilePlayerIcon("next");
        if (matches(c, title, R.string.play_video, R.string.play_video_incognito, R.string.play_from_start,
                R.string.return_to_background_video)) return new MobilePlayerIcon("play");
        if (matches(c, title, R.string.share_link)) return new MobilePlayerIcon("share");
        if (matches(c, title, R.string.share_qr_link)) return new MobilePlayerIcon("qr");
        if (matches(c, title, R.string.share_embed_link)) return new MobilePlayerIcon("embed");
        if (matches(c, title, R.string.open_channel, R.string.open_channel_uploads))
            return ContextCompat.getDrawable(c, R.drawable.mobile_account).mutate();
        if (matches(c, title, R.string.subscribe_to_channel, R.string.unsubscribe_from_channel,
                R.string.subscribe_unsubscribe_from_channel))
            return ContextCompat.getDrawable(c, R.drawable.mobile_subscriptions).mutate();
        if (matches(c, title, R.string.open_comments)) return new MobilePlayerIcon("comment");
        if (matches(c, title, R.string.action_video_info)) return new MobilePlayerIcon("info");
        if (matches(c, title, R.string.not_interested, R.string.not_recommend_channel,
                R.string.dialog_block_channel, R.string.dialog_unblock_channel)) return new MobilePlayerIcon("block");
        if (matches(c, title, R.string.remove_from_history)) return ContextCompat.getDrawable(c, R.drawable.mobile_history).mutate();
        if (matches(c, title, R.string.mark_as_watched)) return new MobilePlayerIcon("check");
        return new MobilePlayerIcon("chevron-right");
    }

    private static boolean matches(Context c, CharSequence title, int... labels) {
        for (int label : labels) if (TextUtils.equals(title, c.getText(label))) return true;
        return false;
    }
}
