package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.*;
import android.content.res.Configuration;
import android.os.*;
import android.speech.RecognizerIntent;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;

import com.liskovsoft.mediaserviceinterfaces.data.SearchOptions;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.search.MediaServiceSearchTagProvider;
import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Tag;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.SearchView;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.*;

public class MobileSearchActivity extends MobileActivity implements SearchView {
    private SearchPresenter presenter;
    private MobileFeedView feed;
    private EditText query;
    private LinearLayout tags, results;
    private ScrollView suggestions;
    private FrameLayout filters;
    private MediaServiceSearchTagProvider provider;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable suggest = this::suggest;
    private int revision;
    private String submitted;
    private boolean editing;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        presenter = SearchPresenter.instance(this);
        presenter.setView(this);
        LinearLayout root = MobileUi.column(this);
        query = new EditText(this);
        query.setId(R.id.mobile_search_query);
        query.setSaveEnabled(false);
        query.setSingleLine(true);
        query.setHint(getString(R.string.action_search));
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        ImageButton clear = MobileUi.browseIcon(this, R.drawable.mobile_clear,
                getString(R.string.mobile_clear_search), () -> edit(""));
        clear.setVisibility(View.GONE);
        root.addView(MobileUi.searchToolbar(this, query, clear, this::onBackPressed, this::startVoiceRecognition));
        suggestions = new ScrollView(this);
        suggestions.setNestedScrollingEnabled(true);
        tags = MobileUi.column(this);
        tags.setId(R.id.mobile_search_tags);
        suggestions.addView(tags);
        root.addView(suggestions, new LinearLayout.LayoutParams(-1, 0, 1));
        results = MobileUi.column(this);
        filters = new FrameLayout(this);
        results.addView(filters);
        feed = new MobileFeedView(this, presenter::onVideoItemClicked,
                presenter::onVideoItemLongClicked, presenter::onScrollEnd);
        feed.adapter.omitFirstHeading(true);
        results.addView(feed, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(results, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(new MobileNavigationShell(this, root, MobileNavigationShell.destinations(this)));
        feed.setRetry(this::submit);
        feed.setEmptyText(getString(R.string.mobile_search_empty));
        query.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH || event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_UP) {
                submit();
                return true;
            }
            return false;
        });
        query.setOnFocusChangeListener((v, focused) -> { if (focused) showSuggestions(); });
        query.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                clear.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
                showSuggestions();
            }
            public void afterTextChanged(Editable e) {}
        });
        presenter.onViewInitialized(state == null);
        if (state != null && !isFinishing()) {
            presenter.restoreFilters(state.getIntArray("filters"));
            String search = state.getString("submitted");
            if (search != null) {
                startSearch(search);
                feed.restorePosition(state.getBundle("position"));
            }
            if (state.getBoolean("editing") || search == null) {
                edit(state.getString("query", ""));
                query.setSelection(Math.min(query.length(), state.getInt("cursor", query.length())));
            }
        }
    }

    private void showFilters() {
        filters.removeAllViews();
        MobileTopicStrip strip = new MobileTopicStrip(this);
        strip.topic(getString(R.string.mobile_filters), presenter.hasFilters(), presenter::onSearchSettingsClicked);
        strip.topic(getString(R.string.mobile_all), !presenter.hasFilters(), () -> presenter.filterByType(0));
        filter(strip, R.string.content_type_video, SearchOptions.TYPE_VIDEO);
        filter(strip, R.string.header_channels, SearchOptions.TYPE_CHANNEL);
        filter(strip, R.string.header_playlists, SearchOptions.TYPE_PLAYLIST);
        filters.addView(strip, new FrameLayout.LayoutParams(-1, -2));
    }

    private void filter(MobileTopicStrip strip, int label, int type) {
        strip.topic(getString(label), presenter.contentType() == type, () -> presenter.filterByType(type));
    }

    private void showSuggestions() {
        editing = true;
        suggestions.setVisibility(View.VISIBLE);
        results.setVisibility(View.GONE);
        clearSearchTags();
        handler.removeCallbacks(suggest);
        handler.postDelayed(suggest, 200);
    }

    private void showResults() {
        editing = false;
        clearSearchTags();
        handler.removeCallbacks(suggest);
        if (provider != null) provider.cancel();
        query.clearFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(query.getWindowToken(), 0);
        suggestions.setVisibility(View.GONE);
        results.setVisibility(View.VISIBLE);
    }

    private void submit() {
        String text = getSearchText().trim();
        if (text.isEmpty()) return;
        submitted = text;
        showResults();
        feed.restorePosition(null);
        feed.list.scrollToPosition(0);
        presenter.onSearch(text);
    }

    private void edit(String text) {
        query.setText(text);
        query.setSelection(query.length());
        query.requestFocus();
        query.post(() -> {
            if (editing && query.hasFocus()) ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .showSoftInput(query, InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private void suggest() {
        if (provider == null || !editing) return;
        int current = revision;
        provider.search(getSearchText(), items -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed() || !editing || current != revision) return;
            tags.removeAllViews();
            if (items != null) for (Tag item : items) {
                if (item != null && !TextUtils.isEmpty(item.tag)) suggestion(item);
            }
            suggestions.scrollTo(0, 0);
        }));
    }

    private void suggestion(Tag tag) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setTag(tag);
        Button search = MobileUi.menuRow(this, tag.tag,
                getSearchText().isEmpty() ? R.drawable.mobile_history : R.drawable.mobile_search,
                () -> startSearch(tag.tag));
        search.setCompoundDrawablesRelative(search.getCompoundDrawablesRelative()[0], null, null, null);
        search.setPaddingRelative(MobileUi.dp(this, 16), MobileUi.dp(this, 8), 0, MobileUi.dp(this, 8));
        search.setOnLongClickListener(v -> { presenter.onTagLongClicked(tag); return true; });
        row.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(MobileUi.browseIcon(this, R.drawable.mobile_suggest,
                getString(R.string.mobile_edit_suggestion, tag.tag), () -> edit(tag.tag)),
                new LinearLayout.LayoutParams(MobileUi.dp(this, 48), MobileUi.dp(this, 48)));
        tags.addView(row);
    }

    @Override public void startSearch(String text) {
        if (text == null || text.trim().isEmpty()) edit("");
        else {
            query.setText(text);
            query.setSelection(query.length());
            submit();
        }
    }

    @Override public void onBackPressed() {
        if (editing && submitted != null) {
            query.setText(submitted);
            query.setSelection(query.length());
            showResults();
        } else super.onBackPressed();
    }

    @Override public String getSearchText() { return query.getText().toString(); }

    @Override public void updateSearch(VideoGroup group) {
        if (submitted != null) feed.update(group);
    }

    @Override public void clearSearch() {
        feed.clear();
        showFilters();
    }

    @Override public void clearSearchTags() {
        revision++;
        tags.removeAllViews();
    }

    @Override public void removeSearchTag(Tag tag) {
        for (int i = tags.getChildCount() - 1; i >= 0; i--)
            if (tag.equals(tags.getChildAt(i).getTag())) tags.removeViewAt(i);
    }

    @Override public void setTagsProvider(MediaServiceSearchTagProvider p) {
        if (provider != null) provider.cancel();
        provider = p;
    }

    @Override public void showProgressBar(boolean show) {
        runOnUiThread(() -> { if (submitted != null) feed.loading(show); });
    }

    @Override public void startVoiceRecognition() {
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            startActivityForResult(intent, 71);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.mobile_voice_unavailable, Toast.LENGTH_SHORT).show();
            edit(getSearchText());
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 71 && result == RESULT_OK && data != null) {
            ArrayList<String> words = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (words != null && !words.isEmpty()) startSearch(words.get(0));
        } else if (request == 71 && submitted == null) edit(getSearchText());
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        feed.resize();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("query", getSearchText());
        b.putInt("cursor", Math.max(0, query.getSelectionStart()));
        b.putString("submitted", submitted);
        b.putBoolean("editing", editing);
        b.putIntArray("filters", presenter.filterState());
        b.putBundle("position", feed.savePosition());
    }

    @Override public void finish() {
        presenter.onFinish();
        super.finish();
    }

    @Override protected void onDestroy() {
        revision++;
        if (provider != null) provider.cancel();
        handler.removeCallbacksAndMessages(null);
        if (presenter != null && presenter.getView() == this) {
            presenter.onViewDestroyed();
            presenter.setView(null);
        }
        super.onDestroy();
    }
}
