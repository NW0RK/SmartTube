package com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

/** Link and playback position captured when the viewer opens the share menu. */
public final class VideoShare {
    public final int action;
    public final int seconds;
    private final String videoId;
    private boolean includeTime;

    public VideoShare(String videoId, int seconds, int action) {
        this.videoId = videoId;
        this.seconds = Math.max(0, seconds);
        this.action = action;
    }

    public void setIncludeTime(boolean includeTime) {
        this.includeTime = includeTime && seconds > 0;
    }

    public Uri url() {
        Uri url = action == R.string.share_embed_link
                ? Utils.convertToEmbedVideoUrl(videoId, seconds) : Utils.convertToFullVideoUrl(videoId, seconds);
        return includeTime ? url : url.buildUpon().clearQuery().build();
    }

    public OptionItem option(Context context, AppDialogPresenter dialog) {
        return UiOptionItem.from(context.getString(action), item -> {
            Uri url = url();
            if (action == R.string.share_qr_link) {
                dialog.closeDialog();
                Utils.openLink(context, Utils.toQrCodeLink(url.toString()));
            } else {
                Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, url.toString());
                try {
                    context.startActivity(Intent.createChooser(send, context.getString(action)));
                } catch (ActivityNotFoundException unavailable) {
                    Utils.showMultiChooser(context, url);
                }
            }
        }, false, this);
    }
}
