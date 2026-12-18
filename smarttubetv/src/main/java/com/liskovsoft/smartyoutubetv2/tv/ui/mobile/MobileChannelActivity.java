package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.res.Configuration;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelView;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class MobileChannelActivity extends MobileActivity implements ChannelView {
    private ChannelPresenter presenter;
    private MobileFeedView feed;
    private EditText channelSearch;
    private LinearLayout toolbar;
    private FrameLayout tabs;
    private final Map<Integer, String> titles = new LinkedHashMap<>();
    private Integer selected;
    private String restoreTab;
    private Bundle positions = new Bundle();
    private boolean restoringSelection;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        presenter = ChannelPresenter.instance(this);
        presenter.setView(this);
        if (state != null) {
            presenter.setChannel(Video.fromString(state.getString("channel")));
            presenter.setChannelId(state.getString("channelId"));
            if (state.getBundle("positions") != null) positions = state.getBundle("positions");
            restoreTab = state.getString("tab");
        }

        LinearLayout root = MobileUi.column(this);
        toolbar = MobileUi.toolbar(this, "", this::onBackPressed);
        int target = getResources().getDimensionPixelSize(R.dimen.mobile_touch_target);
        toolbar.addView(MobileUi.iconButton(this, R.drawable.mobile_search, getString(R.string.mobile_channel_search),
                this::search), new LinearLayout.LayoutParams(target, target));
        toolbar.addView(MobileUi.iconButton(this, R.drawable.mobile_sort, getString(R.string.search_sorting),
                presenter::onSearchSettingsClicked), new LinearLayout.LayoutParams(target, target));
        if (presenter.getChannel() != null) {
            Button menu = MobileUi.button(this, "", () -> {});
            MobileUi.moreIcon(menu);
            menu.setContentDescription(getString(R.string.mobile_channel_menu));
            menu.setOnClickListener(v -> {
                Video channel = presenter.getChannel();
                if (channel == null) return;
                MobileDialogActivity.requestPopup(v, MobileChannelHeader.name(this, channel, presenter.getChannelId()).toString());
                presenter.onVideoItemLongClicked(channel);
            });
            toolbar.addView(menu, new LinearLayout.LayoutParams(target, target));
        }
        root.addView(toolbar);

        channelSearch = new EditText(this);
        MobileUi.styleInput(channelSearch);
        channelSearch.setSingleLine(true);
        channelSearch.setHint(getString(R.string.mobile_channel_search));
        channelSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        channelSearch.setVisibility(View.GONE);
        channelSearch.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH && (event == null || event.getKeyCode() != KeyEvent.KEYCODE_ENTER
                    || event.getAction() != KeyEvent.ACTION_UP)) return false;
            String text = channelSearch.getText().toString().trim();
            if (presenter.onSearchSubmit(text)) closeSearch();
            return true;
        });
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, -2);
        int gap = MobileUi.dp(this, 12);
        searchParams.setMargins(gap, 0, gap, gap);
        root.addView(channelSearch, searchParams);
        feed = new MobileFeedView(this, presenter::onVideoItemClicked, presenter::onVideoItemLongClicked,
                presenter::onScrollEnd);
        feed.adapter.separateGroup(ChannelPresenter.SEARCH_GROUP);
        feed.adapter.separateGroup(ChannelPresenter.SORTED_GROUP);
        root.addView(feed, new LinearLayout.LayoutParams(-1, 0, 1));
        profile();
        setContentView(new MobileNavigationShell(this, root, MobileNavigationShell.destinations(this)));
        feed.setRetry(presenter::onViewInitialized);
        presenter.onViewInitialized();
        if (state != null) {
            channelSearch.setText(state.getString("query"));
            if (state.getBoolean("editing")) search();
            if (state.containsKey("sort")) presenter.restoreSort(state.getInt("sort"));
            else if (state.containsKey("search")) presenter.onSearchSubmit(state.getString("search"));
            else if (restoreTab == null) feed.restorePosition(positions.getBundle(""));
        }
    }

    private void profile() {
        Video channel = presenter.getChannel();
        String id = presenter.getChannelId();
        TextView title = toolbar.findViewById(R.id.mobile_toolbar_title);
        title.setText(MobileChannelHeader.name(this, channel, id));
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPaddingRelative(0, 0, 0, 0);
        title.setTextSize(16);
        LinearLayout header = MobileChannelHeader.create(this, channel, id);
        header.setPadding(0, MobileUi.dp(this, 8), 0, MobileUi.dp(this, 8));
        tabs = new FrameLayout(this);
        header.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
        feed.adapter.setHeader(header);
        showTabs();
    }

    private void search() {
        channelSearch.setVisibility(View.VISIBLE);
        channelSearch.requestFocus();
        channelSearch.setSelection(channelSearch.length());
        channelSearch.post(() -> ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .showSoftInput(channelSearch, InputMethodManager.SHOW_IMPLICIT));
    }

    private void closeSearch() {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(channelSearch.getWindowToken(), 0);
        channelSearch.clearFocus();
        channelSearch.setVisibility(View.GONE);
    }

    private void showTabs() {
        tabs.removeAllViews();
        if (titles.isEmpty()) return;
        MobileTopicStrip strip = new MobileTopicStrip(this);
        strip.topic(getString(R.string.mobile_all), selected == null, () -> select(null));
        for (Map.Entry<Integer, String> tab : titles.entrySet()) {
            int id = tab.getKey();
            strip.topic(tab.getValue(), Objects.equals(selected, id), () -> select(id));
        }
        tabs.addView(strip);
    }

    private String key() { return selected == null ? "" : titles.get(selected); }

    private void select(Integer id) {
        if (restoreTab == null) positions.putBundle(key(), feed.savePosition());
        restoreTab = null;
        selected = id;
        feed.adapter.showGroup(id);
        showTabs();
        feed.list.scrollToPosition(0);
        feed.restorePosition(positions.getBundle(key()));
    }

    @Override public void update(VideoGroup group) {
        if (group == null) return;
        int id = group.getId();
        boolean replacement = group.getAction() == VideoGroup.ACTION_REPLACE
                && (id == ChannelPresenter.SEARCH_GROUP || id == ChannelPresenter.SORTED_GROUP);
        feed.update(group);
        if (group.isEmpty() || group.getAction() == VideoGroup.ACTION_SYNC) return;
        String title = group.getTitle();
        if (TextUtils.isEmpty(title)) return;
        String old = titles.put(id, title);
        if (replacement || title.equals(restoreTab)) {
            restoringSelection = restoreTab != null;
            select(id);
        } else if (!title.equals(old)) showTabs();
    }

    @Override public void setPosition(int i) {
        // Channel results have a full-width profile and a tab strip before the first item.
        if (!restoringSelection) feed.list.scrollToPosition(0);
        restoringSelection = false;
    }

    @Override public void sortingUnavailable() {
        Toast.makeText(this, R.string.mobile_sort_unavailable, Toast.LENGTH_SHORT).show();
    }

    @Override public void clear() {
        titles.clear();
        selected = null;
        feed.clear();
        profile();
    }

    @Override public void showProgressBar(boolean show) { runOnUiThread(() -> feed.loading(show)); }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        feed.resize();
    }

    @Override public void onBackPressed() {
        if (channelSearch.getVisibility() == View.VISIBLE) closeSearch();
        else if (selected != null) select(null);
        else super.onBackPressed();
    }

    @Override public void finish() {
        presenter.onFinish();
        super.finish();
    }

    @Override protected void onResume() {
        super.onResume();
        if (presenter != null) presenter.onViewResumed();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (presenter.getChannel() != null) state.putString("channel", presenter.getChannel().toString());
        state.putString("channelId", presenter.getChannelId());
        state.putString("query", channelSearch.getText().toString());
        state.putBoolean("editing", channelSearch.getVisibility() == View.VISIBLE);
        if (selected != null) state.putString("tab", key());
        if (Objects.equals(selected, ChannelPresenter.SEARCH_GROUP)) state.putString("search", key());
        if (Objects.equals(selected, ChannelPresenter.SORTED_GROUP)) state.putInt("sort", presenter.selectedSort());
        positions.putBundle(key(), feed.savePosition());
        state.putBundle("positions", new Bundle(positions));
    }

    @Override protected void onDestroy() {
        if (presenter != null && presenter.getView() == this) {
            presenter.onViewDestroyed();
            presenter.setView(null);
        }
        super.onDestroy();
    }
}
