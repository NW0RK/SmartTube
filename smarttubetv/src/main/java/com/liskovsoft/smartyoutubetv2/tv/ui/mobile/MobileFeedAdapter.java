package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.view.*;
import android.widget.*;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.*;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.*;
import java.util.function.Consumer;

/** Keeps groups strongly referenced: Video's pagination group is a weak reference. */
public final class MobileFeedAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private final List<VideoGroup> groups = new ArrayList<>();
    private final List<VideoGroup> retainedPages = new ArrayList<>();
    private final Set<VideoGroup> postedRequests = new HashSet<>();
    private final Map<Integer, List<Video>> videos = new LinkedHashMap<>();
    private View header;
    private boolean omitFirstHeading;
    private Integer visibleGroup;
    private final Set<Integer> separateGroups = new HashSet<>();

    void separateGroup(int id) { separateGroups.add(id); }

    /** Keep models and original continuation owners, never a view or activity. */
    static final class Content {
        private final List<VideoGroup> groups, pages;
        private final Map<Integer, List<Video>> videos = new LinkedHashMap<>();
        private final long savedAt = android.os.SystemClock.elapsedRealtime();

        Content(MobileFeedAdapter source) {
            groups = new ArrayList<>(source.groups);
            pages = new ArrayList<>(source.retainedPages);
            for (Map.Entry<Integer, List<Video>> row : source.videos.entrySet())
                videos.put(row.getKey(), new ArrayList<>(row.getValue()));
        }

        boolean expired() {
            return android.os.SystemClock.elapsedRealtime() - savedAt > 30 * 60 * 1000L;
        }
    }

    void restore(Content content) {
        groups.clear();
        groups.addAll(content.groups);
        retainedPages.clear();
        retainedPages.addAll(content.pages);
        videos.clear();
        for (Map.Entry<Integer, List<Video>> row : content.videos.entrySet())
            videos.put(row.getKey(), new ArrayList<>(row.getValue()));
        postedRequests.clear();
        rebuild();
    }

    void showGroup(Integer id) {
        visibleGroup = id;
        rebuild();
    }

    void omitFirstHeading(boolean omit) {
        omitFirstHeading = omit;
        rebuild();
    }

    private final List<Object> rows = new ArrayList<>();
    private final Consumer<Video> click, menu, more;

    MobileFeedAdapter(Consumer<Video> click, Consumer<Video> menu, Consumer<Video> more) {
        this.click = click;
        this.menu = menu;
        this.more = more;
    }

    public void update(VideoGroup group) {
        if (group == null || group.getType() == com.liskovsoft.mediaserviceinterfaces.data.MediaGroup.TYPE_SHORTS
                || group.getVideos() == null) return;
        if (group.getAction() == VideoGroup.ACTION_SYNC
                || group.getAction() == VideoGroup.ACTION_REMOVE
                || group.getAction() == VideoGroup.ACTION_REMOVE_AUTHOR) {
            for (List<Video> list : videos.values()) {
                if (group.getAction() == VideoGroup.ACTION_SYNC) {
                    for (Video v : list)
                        for (Video fresh : group.getVideos()) if (v.equals(fresh)) v.sync(fresh);
                } else
                    list.removeIf(
                            v ->
                                    group.getVideos().stream()
                                            .anyMatch(
                                                    x ->
                                                            group.getAction()
                                                                            == VideoGroup
                                                                                    .ACTION_REMOVE
                                                                    ? v.equals(x)
                                                                    : Objects.equals(
                                                                            v.getAuthor(),
                                                                            x.getAuthor())));
            }
            rebuild();
            return;
        }
        if (!retainedPages.contains(group)) retainedPages.add(group);
        List<Video> items = videos.get(group.getId());
        int action = group.getAction();
        if (items == null) {
            int pos = group.getPosition();
            groups.add(pos >= 0 && pos <= groups.size() ? pos : groups.size(), group);
            items = new ArrayList<>();
            videos.put(group.getId(), items);
        }
        if (action == VideoGroup.ACTION_REPLACE) {
            items.clear();
            int previous = groupIndex(group);
            if (previous >= 0) groups.set(previous, group);
            postedRequests.remove(group);
        }
        List<Video> added = new ArrayList<>();
        for (Video video : group.getVideos()) {
            if (!video.isExcluded() && !items.contains(video) && !added.contains(video)) added.add(video);
        }
        if (action == VideoGroup.ACTION_PREPEND) items.addAll(0, added);
        else items.addAll(added);
        rebuild();
    }

    private void rebuild() {
        rows.clear();
        if (header != null) rows.add(header);
        boolean first = true;
        for (VideoGroup g : groups) {
            if (visibleGroup == null ? separateGroups.contains(g.getId()) : visibleGroup != g.getId()) continue;
            List<Video> list = videos.get(g.getId());
            if (list == null || list.isEmpty()) continue;
            if (visibleGroup == null && !(first && omitFirstHeading)
                    && g.getTitle() != null && !g.getTitle().isEmpty()) rows.add(g.getTitle());
            rows.addAll(list);
            first = false;
        }
        notifyDataSetChanged();
    }

    public void setHeader(View view) {
        header = view;
        rebuild();
    }

    public void clear() {
        groups.clear();
        retainedPages.clear();
        postedRequests.clear();
        visibleGroup = null;
        videos.clear();
        rebuild();
    }

    public int groupIndex(VideoGroup g) {
        for (int i = 0; i < groups.size(); i++) if (groups.get(i).getId() == g.getId()) return i;
        return -1;
    }

    public VideoGroup groupAt(int i) {
        return i >= 0 && i < groups.size() ? groups.get(i) : null;
    }

    public int indexOf(Video v) {
        return rows.indexOf(v);
    }

    public boolean isEmpty() {
        return rows.size() == (header == null ? 0 : 1);
    }

    List<VideoGroup> snapshotGroups() {
        List<VideoGroup> result = new ArrayList<>();
        for (VideoGroup original : groups) {
            List<Video> items = videos.get(original.getId());
            if (items == null || items.isEmpty()) continue;
            VideoGroup copy = VideoGroup.from(new ArrayList<>(items));
            copy.setId(original.getId());
            copy.setTitle(original.getTitle());
            copy.setType(original.getType());
            copy.setPosition(original.getPosition());
            result.add(copy);
        }
        return result;
    }

    public boolean isHeading(int p) {
        return !(rows.get(p) instanceof Video);
    }

    @Override
    public int getItemViewType(int p) {
        return rows.get(p) instanceof View ? 2 : isHeading(p) ? 0 : 1;
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        if (type == 2) {
            FrameLayout container = new FrameLayout(parent.getContext());
            container.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new RecyclerView.ViewHolder(container) {};
        }
        if (type == 0) {
            TextView heading = MobileUi.text(parent.getContext(), "", 18);
            heading.setTypeface(null, android.graphics.Typeface.BOLD);
            androidx.core.view.ViewCompat.setAccessibilityHeading(heading, true);
            return new RecyclerView.ViewHolder(heading) {};
        }
        Card card = new Card(
                LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.mobile_video_card, parent, false));
        MobileUi.moreIcon((Button) card.menu);
        card.itemView.setForeground(MobileUi.shapeStates(parent.getContext(), 0, 0, false, 12));
        return card;
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int p) {
        if (rows.get(p) instanceof View) {
            FrameLayout container = (FrameLayout) holder.itemView;
            if (header.getParent() != container) {
                if (header.getParent() != null) ((ViewGroup) header.getParent()).removeView(header);
                container.removeAllViews();
                container.addView(header, new FrameLayout.LayoutParams(-1, -2));
            }
            return;
        }
        if (isHeading(p)) {
            ((TextView) holder.itemView).setText((String) rows.get(p));
            return;
        }
        Card c = (Card) holder;
        Video v = (Video) rows.get(p);
        c.title.setText(v.getTitleFull());
        bindRecommendationMetadata(c, v);
        bindThumbnail(c.image, c.badge, v);
        if (v.authorImageUrl == null || v.authorImageUrl.isEmpty()) {
            Glide.with(c.avatar).clear(c.avatar);
            c.avatar.setImageDrawable(null);
            c.avatar.setVisibility(View.GONE);
        } else {
            c.avatar.setVisibility(View.VISIBLE);
            Glide.with(c.avatar).asBitmap().load(v.authorImageUrl).circleCrop().into(c.avatar);
        }
        c.itemView.setOnClickListener(view -> click.accept(v));
        c.itemView.setOnLongClickListener(
                view -> {
                    MobileDialogActivity.requestPopup(view, v.getTitle());
                    menu.accept(v);
                    return true;
                });
        c.menu.setOnClickListener(view -> {
            MobileDialogActivity.requestPopup(view, v.getTitle());
            menu.accept(v);
        });
    }

    static void bindThumbnail(MobileThumbnailView image, TextView badge, Video video) {
        String text = video.badge;
        if ((text == null || text.isEmpty()) && video.hasVideo() && video.getDurationMs() > 0
                && !video.isLive && !video.isUpcoming) text = MobileUi.clock(video.getDurationMs());
        badge.setText(text);
        badge.setVisibility(text == null || text.isEmpty() ? View.GONE : View.VISIBLE);
        image.setWatched(video.percentWatched);
        // Even animated thumbnails are decoded as a single bitmap.
        Glide.with(image).asBitmap().load(video.getCardImageUrl()).centerCrop().into(image);
    }

    static void bindRecommendationMetadata(Card card, Video video) {
        String author = video.getAuthor();
        boolean hasAuthor = author != null && !author.trim().isEmpty();
        card.channel.setText(hasAuthor ? author : "");
        card.channel.setVisibility(hasAuthor ? View.VISIBLE : View.GONE);
        CharSequence subtitle = video.getSecondTitleFull();
        List<String> details = new ArrayList<>();
        if (subtitle != null) {
            for (String part : subtitle.toString().split("[•·]")) {
                String text = part.trim();
                if (!text.isEmpty() && (!hasAuthor || !text.equals(author.trim()))) details.add(text);
            }
        }
        card.meta.setText(android.text.TextUtils.join(" · ", details));
        card.meta.setVisibility(details.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onViewAttachedToWindow(@NonNull RecyclerView.ViewHolder holder) {
        int p = holder.getAdapterPosition();
        if (p < 0 || p >= rows.size() || isHeading(p)) return;
        Video v = (Video) rows.get(p);
        VideoGroup g = v.getGroup();
        if (g != null) {
            List<Video> list = videos.get(g.getId());
            if (list != null && !list.isEmpty() && g.getNextPageKey() != null
                    && list.indexOf(v) >= Math.max(0, list.size() - 3)
                    && postedRequests.add(g)) {
                Video last = list.get(list.size() - 1);
                holder.itemView.post(() -> {
                    if (postedRequests.remove(g) && videos.get(g.getId()) == list && !list.isEmpty()
                            && list.get(list.size() - 1) == last && g.getNextPageKey() != null) {
                        more.accept(last);
                    }
                });
            }
        }
    }

    static final class Card extends RecyclerView.ViewHolder {
        final MobileThumbnailView image;
        final ImageView avatar;
        final TextView title, channel, meta, badge;
        final View menu;

        Card(View v) {
            super(v);
            image = v.findViewById(R.id.mobile_thumbnail);
            avatar = v.findViewById(R.id.mobile_card_avatar);
            title = v.findViewById(R.id.mobile_card_title);
            channel = v.findViewById(R.id.mobile_card_channel);
            meta = v.findViewById(R.id.mobile_card_meta);
            badge = v.findViewById(R.id.mobile_duration);
            menu = v.findViewById(R.id.mobile_card_menu);
        }
    }
}
