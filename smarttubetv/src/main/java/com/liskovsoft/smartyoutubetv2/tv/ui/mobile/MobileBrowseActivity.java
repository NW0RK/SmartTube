package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.*;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.*;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.*;
import io.reactivex.disposables.CompositeDisposable;

public class MobileBrowseActivity extends MobileActivity implements BrowseView {
    private static final int[] TOPICS = {MediaGroup.TYPE_HOME, MediaGroup.TYPE_LIVE,
            MediaGroup.TYPE_GAMING, MediaGroup.TYPE_NEWS, MediaGroup.TYPE_SPORTS, MediaGroup.TYPE_TRENDING};
    private final List<BrowseSection> sections = new ArrayList<>();
    private final Map<Integer, MobileFeedAdapter.Content> cache = new LinkedHashMap<>();
    private final CompositeDisposable previews = new CompositeDisposable();
    private final Runnable rebuildLibrary = this::refreshYou;
    private Bundle positions = new Bundle();
    private BrowsePresenter presenter;
    private MobileFeedView feed;
    private LinearLayout content;
    private FrameLayout toolbar;
    private MobileTopicStrip topics;
    private MobileShelf channels;
    private int selected = -1, requestedDestination = -1, parent = MediaGroup.TYPE_HOME;
    private boolean you, initializing, paused;
    private MobileNavigationShell shell;
    private Button homeTab, musicTab, youTab;
    private ScrollView youScroller;
    private MobileYouView library;

    @Override public boolean usesTabNavigation() { return true; }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        presenter = BrowsePresenter.instance(this);
        presenter.setView(this);
        LinearLayout root = MobileUi.column(this);
        toolbar = new FrameLayout(this);
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        content = MobileUi.column(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        feed = new MobileFeedView(this, this::open, presenter::onVideoItemLongClicked, presenter::onScrollEnd);
        feed.setRetry(presenter::refresh);
        LinearLayout bar = MobileNavigationShell.destinations(this, id -> {
            if (id != MobileNavigationShell.YOU) navigate(id, MediaGroup.TYPE_HOME);
            else if (you && youScroller != null) youScroller.smoothScrollTo(0, 0);
            else showYou();
        });
        homeTab = bar.findViewById(R.id.mobile_nav_home);
        musicTab = bar.findViewById(R.id.mobile_nav_music);
        youTab = bar.findViewById(R.id.mobile_nav_you);
        shell = new MobileNavigationShell(this, root, bar);
        setContentView(shell);
        requestedDestination = MobileNavigationShell.requestedDestination(state, getIntent());
        if (state != null) {
            requestedDestination = state.getInt("section", -1);
            parent = state.getInt("parent", MediaGroup.TYPE_HOME);
            if (state.getInt("profile") == profileId() && state.getBundle("positions") != null)
                positions = state.getBundle("positions");
        }
        initializing = true;
        presenter.onViewInitialized();
        initializing = false;
        if (state != null && state.getBoolean("you") || requestedDestination == MobileNavigationShell.YOU)
            showYou();
        consumeDestination();
    }

    private Account account() { return MediaServiceManager.instance().getSelectedAccount(); }
    private int profileId() { Account profile = account(); return profile == null ? -1 : profile.getId(); }

    private void consumeDestination() {
        getIntent().removeExtra(MobileNavigationShell.DESTINATION);
        requestedDestination = -1;
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        int id = intent.getIntExtra(MobileNavigationShell.DESTINATION, -1);
        if (id == MobileNavigationShell.YOU) showYou();
        else if (section(id) != null) navigate(id, MediaGroup.TYPE_HOME);
        consumeDestination();
    }

    private void open(Video video) {
        if (video.belongsToChannelUploads() && !video.hasVideo()) ChannelPresenter.instance(this).openChannel(video);
        else presenter.onVideoItemClicked(video);
    }

    private BrowseSection section(int id) {
        for (BrowseSection section : sections)
            if (section.getId() == id && section.isEnabled()) return section;
        return null;
    }

    private static boolean isTopic(int id) {
        for (int topic : TOPICS) if (id == topic) return true;
        return false;
    }

    private static boolean isMainFeed(int id) {
        return isTopic(id) || id == MediaGroup.TYPE_MUSIC;
    }

    private static boolean isCachedFeed(int id) {
        return isMainFeed(id) || id == MediaGroup.TYPE_SUBSCRIPTIONS;
    }

    private void navigate(int id, int from) {
        if (section(id) == null) return;
        if (!you && selected == id) {
            if (feed.list.canScrollVertically(-1)) feed.list.scrollToPosition(0);
            else presenter.refresh();
            return;
        }
        parent = from;
        presenter.selectSection(id);
    }

    private void updateTab(Button button, int destination, int current) {
        boolean enabled = section(destination) != null;
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : .4f);
        MobileUi.navigationState(button, enabled && !you && destination == current);
    }

    private void updateNavigation() {
        if (youTab == null) return;
        int current = isCachedFeed(selected) ? selected : parent;
        if (isTopic(current)) current = MediaGroup.TYPE_HOME;
        MobileUi.navigationState(youTab, you || current == MobileNavigationShell.YOU
                || current == MediaGroup.TYPE_SUBSCRIPTIONS);
        updateTab(homeTab, MediaGroup.TYPE_HOME, current);
        updateTab(musicTab, MediaGroup.TYPE_MUSIC, current);
    }

    private void showToolbar() {
        toolbar.removeAllViews();
        boolean main = you || isMainFeed(selected);
        boolean brand = main && !you;
        BrowseSection current = section(selected);
        CharSequence title = brand ? getString(selected == MediaGroup.TYPE_MUSIC
                ? R.string.header_music : R.string.mobile_brand_name) :
                you || current == null ? "" : current.getTitle();
        LinearLayout bar = MobileUi.toolbar(this, title, main ? null : this::onBackPressed);
        bar.setPaddingRelative(MobileUi.dp(this, 8), 0, MobileUi.dp(this, 4), 0);
        TextView name = bar.findViewById(R.id.mobile_toolbar_title);
        name.setPaddingRelative(MobileUi.dp(this, brand ? 1 : 8), 0, 0, 0);
        if (brand) {
            name.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            name.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            name.setTextSize(19);
            name.setLetterSpacing(-.04f);
            ImageView mark = new ImageView(this);
            mark.setImageResource(R.drawable.mobile_top_left);
            mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            bar.addView(mark, 0, new LinearLayout.LayoutParams(MobileUi.dp(this, 36), MobileUi.dp(this, 36)));
        }
        if (main && section(MediaGroup.TYPE_NOTIFICATIONS) != null) {
            addTool(bar, R.drawable.mobile_bell, R.string.header_notifications,
                    () -> navigate(MediaGroup.TYPE_NOTIFICATIONS, you ? MobileNavigationShell.YOU : selected));
        }
        if (current == null || current.getType() != BrowseSection.TYPE_ERROR)
            addTool(bar, R.drawable.mobile_search, R.string.action_search,
                    () -> SearchPresenter.instance(this).startSearch(null));
        if (you && section(MediaGroup.TYPE_SETTINGS) != null)
            addTool(bar, R.drawable.icon_settings, R.string.header_settings,
                    () -> navigate(MediaGroup.TYPE_SETTINGS, MobileNavigationShell.YOU));
        toolbar.addView(bar, new FrameLayout.LayoutParams(-1, -2));
    }

    private void addTool(LinearLayout bar, int icon, int label, Runnable action) {
        int size = getResources().getDimensionPixelSize(R.dimen.mobile_touch_target);
        bar.addView(MobileUi.iconButton(this, icon, getString(label), action), new LinearLayout.LayoutParams(size, size));
    }

    private void feedHeader() {
        topics = null;
        channels = null;
        View header = null;
        if (isTopic(selected)) {
            topics = new MobileTopicStrip(this);
            for (int id : TOPICS) {
                BrowseSection section = section(id);
                if (section == null) continue;
                String title = id == MediaGroup.TYPE_HOME ? getString(R.string.mobile_all) : section.getTitle();
                topics.topic(title, id == selected, () -> navigate(id, MediaGroup.TYPE_HOME));
            }
            header = topics;
            restoreHorizontal(topics, "topics");
        } else if (selected == MediaGroup.TYPE_SUBSCRIPTIONS && section(MediaGroup.TYPE_CHANNEL_UPLOADS) != null) {
            LinearLayout top = MobileUi.column(this);
            channels = new MobileShelf(this, R.id.mobile_channels_row);
            top.addView(channels, new LinearLayout.LayoutParams(-1, -2));
            top.addView(MobileUi.collectionHeading(this, getString(R.string.mobile_recent_uploads),
                    R.string.mobile_manage, () -> navigate(MediaGroup.TYPE_CHANNEL_UPLOADS, MediaGroup.TYPE_SUBSCRIPTIONS)));
            header = top;
            loadChannels(channels);
        }
        feed.adapter.omitFirstHeading(true);
        feed.adapter.setHeader(header);
    }

    private void loadChannels(MobileShelf shelf) {
        previews.add(presenter.preview(MediaGroup.TYPE_CHANNEL_UPLOADS).subscribe(group -> {
            if (channels != shelf || you) return;
            shelf.bind(group, this::open, presenter::onVideoItemLongClicked);
            restoreHorizontal(shelf, "channels");
        }, error -> shelf.setVisibility(View.GONE)));
    }

    private void showYou() {
        if (!you) shell.showNavigation();
        rememberScroll();
        previews.clear();
        you = true;
        updateNavigation();
        showToolbar();
        content.removeAllViews();
        youScroller = new ScrollView(this);
        youScroller.setNestedScrollingEnabled(true);
        youScroller.setFillViewport(true);
        library = new MobileYouView(this, account(), sections, () -> AccountSelectionPresenter.instance(this).show(true),
                section -> navigate(section.getId(), MobileNavigationShell.YOU));
        youScroller.addView(library);
        content.addView(youScroller);
        loadCollection(MediaGroup.TYPE_HISTORY);
        loadCollection(MediaGroup.TYPE_USER_PLAYLISTS);
        restoreLibraryPosition();
    }

    private void loadCollection(int id) {
        MobileYouView target = library;
        if (!target.hasCollection(id)) return;
        if (id == MediaGroup.TYPE_USER_PLAYLISTS && account() == null) {
            target.showCollection(id, null, this::open, presenter::onVideoItemLongClicked);
            return;
        }
        previews.add(presenter.preview(id).subscribe(group -> {
            if (!you || library != target) return;
            target.showCollection(id, group, this::open, presenter::onVideoItemLongClicked);
            boolean history = id == MediaGroup.TYPE_HISTORY;
            restoreHorizontal(target.findViewById(history ? R.id.mobile_history_row : R.id.mobile_playlists_row),
                    history ? "history" : "playlists");
            restoreLibraryPosition();
        }, error -> target.collectionError(id, () -> loadCollection(id))));
    }

    private void restoreLibraryPosition() {
        ScrollView current = youScroller;
        int y = positions.getInt("you");
        if (current != null && y > 0) current.post(() -> current.scrollTo(0, y));
    }

    private void restoreHorizontal(HorizontalScrollView row, String key) {
        if (row != null && positions.containsKey(key)) row.post(() -> row.scrollTo(positions.getInt(key), 0));
    }

    private void refreshYou() {
        if (you && content != null) showYou();
    }

    private void rememberScroll() {
        if (you && youScroller != null) {
            positions.putInt("you", youScroller.getScrollY());
            rememberHorizontal(library.findViewById(R.id.mobile_history_row), "history");
            rememberHorizontal(library.findViewById(R.id.mobile_playlists_row), "playlists");
        } else if (selected != -1 && feed.getParent() == content) {
            Bundle state = feed.savePosition();
            if (state != null) positions.putBundle(String.valueOf(selected), state);
            rememberHorizontal(topics, "topics");
            rememberHorizontal(channels, "channels");
        }
    }

    private void rememberHorizontal(HorizontalScrollView row, String key) {
        if (row != null && row.getWidth() > 0) positions.putInt(key, row.getScrollX());
    }

    private void sectionsChanged() {
        updateNavigation();
        if (you) {
            content.removeCallbacks(rebuildLibrary);
            content.post(rebuildLibrary);
        }
    }

    @Override public void addSection(int index, BrowseSection s) {
        sections.removeIf(x -> x.getId() == s.getId());
        sections.add(index >= 0 && index <= sections.size() ? index : sections.size(), s);
        sectionsChanged();
    }

    @Override public void removeSection(BrowseSection s) {
        if (s != null) {
            sections.removeIf(x -> x.getId() == s.getId());
            cache.remove(s.getId());
        }
        sectionsChanged();
    }

    @Override public void removeAllSections() {
        sections.clear();
        previews.clear();
        cache.clear();
        if (!initializing) {
            positions.clear();
            feed.idle();
            library = null;
            youScroller = null;
        }
        sectionsChanged();
    }

    private void cacheCurrent() {
        if (!isCachedFeed(selected) || feed.adapter.isEmpty()) return;
        cache.put(selected, new MobileFeedAdapter.Content(feed.adapter));
        if (cache.size() > 5) cache.remove(cache.keySet().iterator().next());
    }

    @Override public void selectSection(int index, boolean focus) {
        if (sections.isEmpty() || index < 0 || initializing && !focus) return;
        BrowseSection next = initializing ? section(requestedDestination) : null;
        if (next == null) next = sections.get(Math.min(index, sections.size() - 1));
        if (next.getId() == MediaGroup.TYPE_SHORTS) next = section(MediaGroup.TYPE_HOME);
        if (next == null) return;
        content.removeCallbacks(rebuildLibrary);
        if (you && !focus && next.getType() != BrowseSection.TYPE_ERROR) {
            refreshYou();
            return;
        }
        rememberScroll();
        boolean changed = selected != next.getId();
        boolean returning = you || changed;
        if (returning) shell.showNavigation();
        if (changed) cacheCurrent();
        previews.clear();
        selected = next.getId();
        you = false;
        library = null;
        youScroller = null;
        MobileFeedAdapter.Content saved = cache.remove(selected);
        boolean restore = returning && focus && saved != null && !saved.expired();
        boolean kept = returning && !changed && !feed.adapter.isEmpty() && isCachedFeed(selected);
        content.removeAllViews();
        content.addView(feed, new LinearLayout.LayoutParams(-1, 0, 1));
        if (!kept) feed.idle();
        feed.setPaginationIndicatorVisible(!isMainFeed(selected));
        feed.setEmptyText(getString(selected == MediaGroup.TYPE_SUBSCRIPTIONS
                ? R.string.mobile_subscriptions_empty : isTopic(selected)
                ? R.string.mobile_home_empty : R.string.mobile_empty));
        showToolbar();
        feedHeader();
        if (restore) feed.adapter.restore(saved);
        if (returning) MobileMotion.enter(feed);
        updateNavigation();
        feed.restorePosition(positions.getBundle(String.valueOf(selected)));
        presenter.onSectionFocused(selected, restore || kept);
    }

    @Override public void updateSection(VideoGroup g) {
        if (g == null || g.getType() == MediaGroup.TYPE_SHORTS
                || g.getSection() != null && g.getSection().getId() != selected) return;
        // Row and grid presenters send an empty replacement before emitting new groups.
        if (g.getAction() == VideoGroup.ACTION_REPLACE && g.isEmpty()) feed.clear();
        else feed.update(g);
        if (g.getAction() == VideoGroup.ACTION_REMOVE || g.getAction() == VideoGroup.ACTION_REMOVE_AUTHOR) {
            if (channels != null && !you) loadChannels(channels);
            if (you) refreshYou();
        }
    }

    @Override public void updateSection(SettingsGroup g) {
        if (g == null || you) return;
        content.removeAllViews();
        ScrollView view = new ScrollView(this);
        view.setNestedScrollingEnabled(true);
        LinearLayout settings = MobileUi.column(this);
        settings.setPadding(0, MobileUi.dp(this, 8), 0, MobileUi.dp(this, 24));
        view.addView(settings);
        content.addView(view);
        MobileMotion.enter(view);
        settings.addView(MobileUi.menuRow(this, getString(MobileUpdates.available(this)
                ? R.string.mobile_update_available : R.string.mobile_app_updates), R.drawable.action_info,
                () -> MobileUpdates.show(this)));
        for (SettingsItem item : g.getItems()) {
            if (settings.getChildCount() > 1) MobileUi.menuDivider(settings);
            settings.addView(MobileUi.menuRow(this, item.title.replace("SmartTube", "NikoTube"), item.imageResId, item.onClick));
        }
    }

    @Override public void clearSection(BrowseSection s) {
        if (s == null || s.getId() == selected) feed.clear();
        if (s != null) cache.remove(s.getId());
    }

    @Override public void selectSectionItem(int index) {
        if (index >= 0 && !positions.containsKey(String.valueOf(selected))) feed.list.scrollToPosition(index);
    }

    @Override public void selectSectionItem(Video v) {
        if (v != null) selectSectionItem(feed.adapter.indexOf(v));
    }

    @Override public void showError(ErrorFragmentData error) {
        if (error != null) feed.error(error.getMessage(), error.getActionText(), error::onAction);
    }

    @Override public void showProgressBar(boolean show) { runOnUiThread(() -> feed.loading(show)); }
    @Override public boolean isProgressBarShowing() { return feed.loading(); }
    @Override public void focusOnContent() {}
    @Override public boolean isEmpty() { return feed.adapter.isEmpty(); }
    @Override public void updateBadge() {}

    @Override public void onBackPressed() {
        if (!you && !isMainFeed(selected)
                && (parent == MobileNavigationShell.YOU || selected == MediaGroup.TYPE_SUBSCRIPTIONS)) showYou();
        else if (!you && !isMainFeed(selected) && section(parent) != null && selected != parent)
            navigate(parent, parent == MediaGroup.TYPE_SUBSCRIPTIONS ? MobileNavigationShell.YOU : MediaGroup.TYPE_HOME);
        else if ((you || selected != MediaGroup.TYPE_HOME) && section(MediaGroup.TYPE_HOME) != null)
            navigate(MediaGroup.TYPE_HOME, MediaGroup.TYPE_HOME);
        else super.onBackPressed();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        feed.resize();
        refreshYou();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        rememberScroll();
        state.putInt("section", selected);
        state.putBoolean("you", you);
        state.putInt("parent", parent);
        state.putInt("profile", profileId());
        state.putBundle("positions", new Bundle(positions));
    }

    @Override protected void onResume() {
        super.onResume();
        MobileUpdates.check(this, false);
        presenter.onViewResumed();
        MobileNavigationShell.accountAvatar(youTab);
        if (paused && you) refreshYou();
        else if (paused && channels != null) loadChannels(channels);
        else if (paused && !feed.adapter.isEmpty()) feed.adapter.notifyDataSetChanged();
        paused = false;
    }

    @Override protected void onPause() {
        rememberScroll();
        paused = true;
        presenter.onViewPaused();
        super.onPause();
    }

    @Override protected void onDestroy() {
        previews.dispose();
        content.removeCallbacks(rebuildLibrary);
        if (presenter != null && presenter.getView() == this) {
            presenter.onViewDestroyed();
            presenter.setView(null);
        }
        super.onDestroy();
    }
}
