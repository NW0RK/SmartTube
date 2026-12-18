package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.view.OneShotPreDrawListener;
import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.CommentsReceiver;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static com.liskovsoft.smartyoutubetv2.tv.ui.mobile.MobileUi.dp;

/** One comments page or replies thread. The receiver owns loading and the parent backup. */
final class MobileCommentList extends LinearLayout implements CommentsReceiver.Callback {
    private static final int PREVIEW_LINES = 4;
    private final Activity activity;
    private final ScrollView scroll;
    private final CommentsReceiver receiver;
    private final Consumer<Parent> openReplies;
    private final Map<String, Row> rows = new LinkedHashMap<>();
    private final TextView status;
    private final Button more;
    private CommentGroup group;
    private boolean loading, failed, detached, restoring;

    static final class Parent {
        final CommentItem item;
        final boolean expanded;

        Parent(CommentItem item, boolean expanded) {
            this.item = item;
            this.expanded = expanded;
        }
    }

    private static final class Backup implements CommentsReceiver.Backup {
        final List<CommentItem> items = new ArrayList<>();
        final Set<String> expanded = new HashSet<>();
        final CommentGroup group;
        final int offset;

        Backup(MobileCommentList list) {
            group = list.group;
            offset = list.scroll.getScrollY();
            for (Row row : list.rows.values()) {
                items.add(row.item);
                if (row.expanded) expanded.add(key(row.item));
            }
        }
    }

    MobileCommentList(Activity activity, ScrollView scroll, CommentsReceiver receiver,
            Parent parent, Consumer<Parent> openReplies) {
        super(activity);
        this.activity = activity;
        this.scroll = scroll;
        this.receiver = receiver;
        this.openReplies = openReplies;
        setOrientation(VERTICAL);
        if (parent != null) {
            addView(new Row(parent.item, parent.expanded, true));
            MobileUi.menuDivider(this);
        }
        status = MobileUi.text(activity, receiver.getLoadingMessage(), 14);
        status.setTextColor(activity.getColor(R.color.mobile_text_secondary));
        status.setGravity(Gravity.CENTER);
        status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        addView(status, new LayoutParams(-1, -2));
        more = MobileUi.button(activity, activity.getString(R.string.mobile_comments_more), this::load);
        more.setTextColor(activity.getColor(R.color.mobile_link));
        MobileUi.pillTouchFeedback(more);
        more.setVisibility(GONE);
        addView(more, new LayoutParams(-1, -2));
        scroll.setOnScrollChangeListener((view, x, y, oldX, oldY) -> {
            if (y > oldY && !restoring && !failed && more.getVisibility() == VISIBLE
                    && getBottom() - y - view.getHeight() < dp(activity, 160)) load();
        });
    }

    void start() {
        receiver.setCallback(this);
        load();
    }

    void detach() {
        detached = true;
        scroll.setOnScrollChangeListener(null);
        // An interrupted first load has nothing to restore. Let a reopen retry it.
        receiver.onFinish(rows.isEmpty() ? null : new Backup(this));
        receiver.setCallback(null);
    }

    private void load() {
        if (loading || detached) return;
        loading = true;
        failed = false;
        more.setVisibility(GONE);
        status.setText(receiver.getLoadingMessage());
        status.setVisibility(VISIBLE);
        if (group == null) receiver.onStart();
        else receiver.onLoadMore(group);
    }

    private void ready() {
        loading = false;
        status.setVisibility(GONE);
        if (group != null && !TextUtils.isEmpty(group.getNextCommentsKey())) {
            more.setText(R.string.mobile_comments_more);
            more.setVisibility(VISIBLE);
        } else if (rows.isEmpty()) {
            status.setText(receiver.getErrorMessage());
            status.setVisibility(VISIBLE);
        }
    }

    @Override public void onCommentGroup(CommentGroup next) {
        activity.runOnUiThread(() -> {
            if (detached) return;
            if (next == null || next.getComments() == null) {
                loading = false;
                failed = true;
                status.setText(R.string.mobile_comments_error);
                status.setVisibility(VISIBLE);
                more.setText(R.string.mobile_retry);
                more.setVisibility(VISIBLE);
                return;
            }
            String previousToken = group == null ? null : group.getNextCommentsKey();
            group = next;
            for (CommentItem item : next.getComments()) append(item, false);
            // A repeated continuation must not trigger an endless load near the bottom.
            if (previousToken != null && previousToken.equals(next.getNextCommentsKey())) group = null;
            ready();
        });
    }

    @Override public void onBackup(CommentsReceiver.Backup saved) {
        activity.runOnUiThread(() -> {
            if (detached) return;
            if (!(saved instanceof Backup)) {
                ready();
                return;
            }
            Backup backup = (Backup) saved;
            group = backup.group;
            for (CommentItem item : backup.items) append(item, backup.expanded.contains(key(item)));
            ready();
            restoring = true;
            OneShotPreDrawListener.add(scroll, () -> {
                if (!detached) scroll.scrollTo(0, backup.offset);
                restoring = false;
            });
        });
    }

    @Override public void onSync(CommentItem item) {
        activity.runOnUiThread(() -> {
            if (detached || item == null) return;
            Row row = rows.get(key(item));
            if (row != null) {
                row.item = item;
                row.updateLike();
            }
        });
    }

    private static String key(CommentItem item) {
        if (!TextUtils.isEmpty(item.getId())) return item.getId();
        if (!TextUtils.isEmpty(item.getNestedCommentsKey())) return item.getNestedCommentsKey();
        return item.getAuthorName() + "\n" + item.getPublishedDate() + "\n" + item.getMessage();
    }

    private void append(CommentItem item, boolean expanded) {
        if (item == null || TextUtils.isEmpty(item.getMessage()) || rows.containsKey(key(item))) return;
        Row row = new Row(item, expanded, false);
        rows.put(key(item), row);
        addView(row, indexOfChild(status));
    }

    private final class Row extends LinearLayout {
        private CommentItem item;
        private final TextView message;
        private final Button expand, like;
        private boolean expanded;

        Row(CommentItem item, boolean expanded, boolean parent) {
            super(activity);
            this.item = item;
            this.expanded = expanded;
            int space = dp(activity, 8);
            int side = dp(activity, 16);
            setPaddingRelative(side, space, side, parent ? space : 0);
            ImageView avatar = new ImageView(activity);
            avatar.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            int size = dp(activity, 34);
            avatar.setBackground(MobileUi.circle(activity, activity.getColor(R.color.mobile_surface_raised)));
            avatar.setClipToOutline(true);
            addView(avatar, new LayoutParams(size, size));
            if (TextUtils.isEmpty(item.getAuthorPhoto())) avatar.setImageResource(R.drawable.mobile_account);
            else Glide.with(avatar).load(item.getAuthorPhoto()).circleCrop().placeholder(R.drawable.mobile_account)
                        .error(R.drawable.mobile_account).into(avatar);

            message = MobileUi.readingText(activity, item.getMessage());
            message.setId(R.id.mobile_comment_body);
            message.setPadding(0, 0, 0, 0);
            message.setLineSpacing(dp(activity, 2), 1);
            message.setEllipsize(TextUtils.TruncateAt.END);
            expand = textAction("", () -> {
                this.expanded = !this.expanded;
                updateExpansion();
            });
            expand.setId(R.id.mobile_comment_expand);
            updateExpansion();
            LinearLayout content = new LinearLayout(activity) {
                @Override protected void measureChildWithMargins(View child, int width, int usedWidth,
                        int height, int usedHeight) {
                    super.measureChildWithMargins(child, width, usedWidth, height, usedHeight);
                    // Measure Read more on the first pass, before restoring the thread offset.
                    if (child == message) expand.setVisibility(Row.this.expanded || clipped() ? VISIBLE : GONE);
                }
            };
            content.setOrientation(VERTICAL);
            LayoutParams params = new LayoutParams(0, -2, 1);
            params.setMarginStart(dp(activity, 12));
            addView(content, params);
            String name = item.getAuthorName(), date = item.getPublishedDate();
            if (!TextUtils.isEmpty(name) || !TextUtils.isEmpty(date)) {
                String byline = TextUtils.isEmpty(name) ? date : TextUtils.isEmpty(date) ? name : name + " · " + date;
                TextView author = MobileUi.text(activity, byline, 13);
                author.setTextColor(activity.getColor(R.color.mobile_text_secondary));
                author.setPadding(0, 0, 0, dp(activity, 3));
                content.addView(author);
            }

            content.addView(message, new LayoutParams(-1, -2));
            content.addView(expand, new LayoutParams(-2, -2));

            like = textAction("", () -> receiver.onCommentLongClicked(this.item));
            if (parent) return;
            boolean canLike = !TextUtils.isEmpty(item.getNestedCommentsKey());
            boolean hasReplies = openReplies != null && canLike && !TextUtils.isEmpty(item.getReplyCount());
            if (hasReplies) {
                setOnClickListener(v -> showReplies());
                MobileUi.pillTouchFeedback(this);
            }
            if (canLike) setOnLongClickListener(v -> {
                receiver.onCommentLongClicked(this.item);
                return true;
            });
            if (!canLike && TextUtils.isEmpty(item.getLikeCount())) {
                setPaddingRelative(side, space, side, space);
                return;
            }
            LinearLayout controls = new LinearLayout(activity);
            controls.setGravity(Gravity.CENTER_VERTICAL);
            controls.setBaselineAligned(false);
            content.addView(controls, new LayoutParams(-1, -2));
            like.setId(R.id.mobile_comment_like);
            like.setEnabled(canLike);
            updateLike();
            controls.addView(like, new LayoutParams(-2, -2));
            if (hasReplies) {
                Button replies = textAction(item.getReplyCount().replace('\u00a0', ' '), this::showReplies);
                replies.setId(R.id.mobile_comment_replies);
                replies.setTextColor(activity.getColor(R.color.mobile_link));
                MobilePlayerIcon chevron = new MobilePlayerIcon("chevron-right");
                chevron.setTint(activity.getColor(R.color.mobile_link));
                chevron.setBounds(0, 0, dp(activity, 16), dp(activity, 16));
                replies.setCompoundDrawablesRelative(null, null, chevron, null);
                replies.setCompoundDrawablePadding(dp(activity, 4));
                LayoutParams link = new LayoutParams(-2, -2);
                link.setMarginStart(space);
                controls.addView(replies, link);
            }
        }

        private void showReplies() {
            openReplies.accept(new Parent(item, expanded));
        }

        private Button textAction(CharSequence label, Runnable action) {
            Button button = MobileUi.button(activity, label, action);
            MobileUi.pillTouchFeedback(button);
            button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            button.setStateListAnimator(null);
            button.setMinimumWidth(dp(activity, 48));
            button.setSingleLine(false);
            button.setEllipsize(null);
            button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            button.setPaddingRelative(0, dp(activity, 4), dp(activity, 8), dp(activity, 4));
            return button;
        }

        private boolean clipped() {
            android.text.Layout layout = message.getLayout();
            if (layout == null || layout.getLineCount() == 0) return false;
            int last = layout.getLineCount() - 1;
            return layout.getLineCount() > PREVIEW_LINES || layout.getEllipsisCount(last) > 0
                    || layout.getLineEnd(last) < message.length();
        }

        private void updateExpansion() {
            message.setMaxLines(expanded ? Integer.MAX_VALUE : PREVIEW_LINES);
            expand.setText(expanded ? R.string.mobile_show_less : R.string.mobile_read_more);
        }

        private void updateLike() {
            like.setText(item.getLikeCount());
            MobilePlayerIcon thumb = new MobilePlayerIcon(item.isLiked() ? "like-filled" : "like");
            int size = dp(activity, 20);
            thumb.setBounds(0, 0, size, size);
            like.setCompoundDrawablesRelative(thumb, null, null, null);
            like.setCompoundDrawablePadding(dp(activity, 6));
            like.setSelected(item.isLiked());
            String action = activity.getString(item.isLiked() ? R.string.mobile_comments_unlike : R.string.mobile_comments_like);
            String count = item.getLikeCount();
            like.setContentDescription(TextUtils.isEmpty(count) ? action : action + ", " + count);
        }
    }
}
