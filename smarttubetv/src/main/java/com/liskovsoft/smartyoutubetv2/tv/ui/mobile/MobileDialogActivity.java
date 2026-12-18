package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.graphics.Color;
import android.os.Bundle;
import android.content.res.Configuration;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;
import android.widget.*;
import androidx.core.view.OneShotPreDrawListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.*;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.AppDialogView;

import java.util.*;

/** Touch renderer for existing option categories, including nested menus and comment threads. */
public class MobileDialogActivity extends MobileActivity implements AppDialogView {
    private AppDialogPresenter presenter;
    private LinearLayout root, body;
    private ScrollView scroller;
    private MobileSheetHeader sheetHeader;
    private static PopupRequest pendingPopup;
    private boolean restoreMenu, restoreTime;
    private int restoreOffset, barInset;
    private MobileCommentList.Parent pendingParent;

    private static final class PopupRequest {
        final java.lang.ref.WeakReference<View> anchor;
        final String title;

        PopupRequest(View anchor, String title) {
            this.anchor = new java.lang.ref.WeakReference<>(anchor);
            this.title = title;
        }
    }

    static void requestPopup(View anchor, String title) {
        pendingPopup = new PopupRequest(anchor, title);
    }
    private final Deque<Page> backstack = new ArrayDeque<>();
    private Page page;
    private boolean paused, closing;
    private MobileCommentList comments;
    private ChatReceiver chat;
    private final Map<OptionCategory, OptionItem> selectedRadios = new IdentityHashMap<>();
    private final Map<OptionItem, CompoundButton> optionButtons = new IdentityHashMap<>();
    private static final class Page {
        final List<OptionCategory> categories;
        final CharSequence title;
        final boolean transparent, overlay, menu, share, comments, playbackMenu;
        final Video description;
        final MobileCommentList.Parent parent;
        final int id;
        int offset;
        boolean startAt;

        Page(List<OptionCategory> items, CharSequence title, boolean transparent, boolean overlay,
                int id, boolean menu, MobileCommentList.Parent parent, Page previous) {
            categories = items == null ? Collections.emptyList() : new ArrayList<>(items);
            this.transparent = transparent;
            this.overlay = overlay;
            this.id = id;
            comments = categories.stream().anyMatch(category -> category.type == OptionCategory.TYPE_COMMENTS);
            this.parent = comments ? parent : null;
            OptionCategory first = categories.isEmpty() ? null : categories.get(0);
            Object data = first == null || first.options == null || first.options.isEmpty()
                    ? null : first.options.get(0).getData();
            description = data instanceof Video && first.type == OptionCategory.TYPE_LONG_TEXT ? (Video) data : null;
            share = data instanceof VideoShare;
            boolean options = !comments && categories.stream().noneMatch(category ->
                    category.type == OptionCategory.TYPE_CHAT || category.type == OptionCategory.TYPE_LONG_TEXT);
            playbackMenu = options && !share && (id == R.id.mobile_playback_actions
                    || previous != null && previous.playbackMenu);
            this.menu = options && (menu || playbackMenu || share);
            this.title = this.menu && TextUtils.isEmpty(title) && categories.size() == 1 ? first.title : title;
        }
    }

    @Override
    protected void initTheme() {
        setTheme(R.style.MobileDialogTheme);
    }

    private boolean isPlayerSheet() {
        return page != null && (page.comments || page.description != null);
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            restoreMenu = state.getBoolean("menu_sheet");
            restoreTime = state.getBoolean("share_time");
            restoreOffset = state.getInt("sheet_offset");
        }
        root = MobileUi.column(this);
        root.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
            if (insets == null || closing) return;
            int bottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            if (bottom == barInset) return;
            barInset = bottom;
            if (page != null && page.menu) updateWindow(false);
        });
        setContentView(root);
        presenter = AppDialogPresenter.instance(this);
        presenter.setView(this);
        presenter.onViewInitialized();
    }

    @Override
    public void show(
            List<OptionCategory> categories,
            CharSequence title,
            boolean expandable,
            boolean transparent,
            boolean overlay,
            int id) {
        boolean menu = restoreMenu;
        if (pendingPopup != null && categories != null) {
            PopupRequest request = pendingPopup;
            pendingPopup = null;
            View anchor = request.anchor.get();
            menu |= anchor != null && Objects.equals(request.title, title == null ? null : title.toString());
        }
        if (page != null && !page.categories.isEmpty()) {
            rememberPage();
            backstack.push(page);
        }
        detachReceivers();
        page = new Page(categories, title, transparent, overlay, id, menu, pendingParent, page);
        page.offset = restoreOffset;
        page.startAt = restoreTime;
        pendingParent = null;
        restoreMenu = restoreTime = false;
        restoreOffset = 0;
        render();
    }

    private void rememberPage() {
        if (scroller != null) page.offset = scroller.getScrollY();
        CheckBox time = root.findViewById(R.id.mobile_share_time);
        if (time != null) page.startAt = time.isChecked();
    }

    private void restoreScroll() {
        if (page.comments || page.offset <= 0) return;
        ScrollView target = scroller;
        int offset = page.offset;
        OneShotPreDrawListener.add(target, () -> {
            if (target == scroller) target.scrollTo(0, offset);
        });
    }

    private MobileSheetHeader header() {
        CharSequence title = page.title;
        int close = R.string.mobile_video_options_close;
        if (page.description != null) {
            title = getString(R.string.mobile_description_title);
            close = R.string.mobile_description_close;
        } else if (page.comments) {
            title = getString(page.parent == null ? R.string.mobile_watch_comments : R.string.mobile_replies);
            close = R.string.mobile_comments_close;
        } else if (page.share) {
            title = getString(R.string.mobile_watch_share);
            close = R.string.mobile_share_close;
        } else if (TextUtils.isEmpty(title)) title = getString(R.string.mobile_more);
        return new MobileSheetHeader(root, title, close, canGoBack() ? this::goBack : null, this::finish);
    }

    private void render() {
        optionButtons.clear();
        root.removeAllViews();
        boolean sheet = isPlayerSheet() || page.menu;
        boolean ordinaryMenu = !sheet && page.categories.stream()
                .noneMatch(category -> category.type == OptionCategory.TYPE_CHAT);
        sheetHeader = null;
        root.animate().cancel();
        root.setTranslationY(0);
        root.setClipToOutline(sheet);
        root.setBackgroundColor(MobileUi.background(this));
        if (sheet) {
            sheetHeader = header();
            root.addView(sheetHeader, new LinearLayout.LayoutParams(-1, -2));
            updateCommentPanel();
        } else {
            root.addView(MobileUi.toolbar(this, page.title == null ? getString(R.string.mobile_brand_name)
                    : page.title.toString().replace("SmartTube", "NikoTube"), this::onBackPressed));
        }
        scroller = new ScrollView(this);
        body = MobileUi.column(this);
        body.setPadding(0, 0, 0, MobileUi.dp(this, 24));
        if (sheet) {
            body.setBackgroundColor(Color.TRANSPARENT);
            body.setPadding(0, MobileUi.dp(this, 6), 0, MobileUi.dp(this, 16));
            scroller.setVerticalScrollBarEnabled(false);
        } else if (!ordinaryMenu) {
            body.setPadding(MobileUi.dp(this, 12), MobileUi.dp(this, 8), MobileUi.dp(this, 12), MobileUi.dp(this, 16));
        }
        scroller.addView(body);
        root.addView(scroller, new LinearLayout.LayoutParams(-1, 0, 1));
        if (page.share) {
            List<OptionItem> choices = new ArrayList<>();
            for (OptionCategory group : page.categories) {
                if (group.options != null) for (OptionItem item : group.options)
                    if (item.getData() instanceof VideoShare) choices.add(item);
            }
            body.addView(new MobileShareView(this, choices, page.startAt, this::finish));
        } else renderCategories(ordinaryMenu);
        updateWindow(isPlayerSheet());
        restoreScroll();
    }

    private void renderCategories(boolean ordinaryMenu) {
        boolean firstCategory = true;
        for (OptionCategory category : page.categories) {
            if (ordinaryMenu && !firstCategory) MobileUi.menuDivider(body);
            firstCategory = false;
            if (category.title != null && category.type != OptionCategory.TYPE_COMMENTS && page.description == null
                    && !(page.menu && TextUtils.equals(page.title, category.title))) {
                TextView heading = MobileUi.text(this, category.title, 13);
                heading.setTextColor(ordinaryMenu || page.menu ? getColor(R.color.mobile_text_secondary) : MobileUi.accent(this));
                heading.setTypeface(null, android.graphics.Typeface.BOLD);
                heading.setPaddingRelative(MobileUi.dp(this, ordinaryMenu || page.menu ? 16 : 4), MobileUi.dp(this, page.menu ? 12 : 24), MobileUi.dp(this, 16), MobileUi.dp(this, 8));
                body.addView(heading);
            }
            if (category.options == null) continue;
            if (category.type == OptionCategory.TYPE_RADIO_LIST) {
                RadioGroup radio = new RadioGroup(this);
                if (page.menu) radio.setPaddingRelative(MobileUi.dp(this, 16), 0, 0, 0);
                body.addView(radio);
                for (OptionItem item : category.options) {
                    RadioButton button = new RadioButton(this);
                    button.setText(label(item));
                    if (ordinaryMenu || page.menu) MobileUi.menuControl(button);
                    else MobileUi.settingsControl(button);
                    button.setId(android.view.View.generateViewId());
                    radio.addView(button);
                    optionButtons.put(item, button);
                    button.setChecked(
                            selectedRadios.containsKey(category)
                                    ? selectedRadios.get(category) == item
                                    : item.isSelected());
                    button.setOnClickListener(
                            v -> {
                                selectedRadios.put(category, item);
                                select(item, true);
                            });
                }
            } else
                for (OptionItem item : category.options) {
                    if (category.type == OptionCategory.TYPE_CHECKBOX_LIST
                            || category.type == OptionCategory.TYPE_SINGLE_SWITCH) {
                        CompoundButton button = (ordinaryMenu || page.menu) && category.type == OptionCategory.TYPE_SINGLE_SWITCH
                                ? new Switch(this) : new CheckBox(this);
                        button.setText(label(item));
                        if (ordinaryMenu || page.menu) MobileUi.menuControl(button);
                        else MobileUi.settingsControl(button);
                        if (page.menu && button instanceof CheckBox) {
                            ((LinearLayout.LayoutParams) button.getLayoutParams()).setMarginStart(MobileUi.dp(this, 16));
                        }
                        optionButtons.put(item, button);
                        button.setChecked(item.isSelected());
                        body.addView(button);
                        button.setOnClickListener(
                                v -> {
                                    if (!select(item, button.isChecked()))
                                        optionButtons.put(item, button);
                                    button.setChecked(item.isSelected());
                                });
                    } else if (category.type == OptionCategory.TYPE_LONG_TEXT) {
                        if (page.description != null) {
                            body.addView(new MobileDescriptionView(this, page.description, item.getTitle()));
                        } else {
                            TextView text = MobileUi.text(this, item.getTitle(), 16);
                            text.setTextIsSelectable(true);
                            text.setMovementMethod(LinkMovementMethod.getInstance());
                            body.addView(text);
                        }
                    } else if (category.type == OptionCategory.TYPE_COMMENTS
                            && item.getCommentsReceiver() != null)
                        bindComments(item.getCommentsReceiver());
                    else if (category.type == OptionCategory.TYPE_CHAT
                            && item.getChatReceiver() != null) bindChat(item.getChatReceiver());
                    else if (page.menu) {
                        body.addView(MobileActionRow.create(this, item, label(item), () -> select(item, true)));
                    } else {
                        Button option = MobileUi.button(this, label(item), () -> select(item, true));
                        if (ordinaryMenu) MobileUi.menuControl(option);
                        else MobileUi.settingsControl(option);
                        body.addView(option);
                    }
                }
        }
    }

    private void updateWindow(boolean commentSheet) {
        // Only the sheet belongs to this window. Android delivers touches above it
        // directly to the watch window, including complete seek gestures.
        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.width = WindowManager.LayoutParams.MATCH_PARENT;
        params.x = params.y = 0;
        params.gravity = commentSheet ? Gravity.BOTTOM : Gravity.TOP;
        params.flags &= ~(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH | WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        if (commentSheet) {
            android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
            getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
            if (fullscreenComments()) {
                params.width = Math.min(MobileUi.dp(this, 400), metrics.widthPixels / 2);
                params.height = WindowManager.LayoutParams.MATCH_PARENT;
                // The video occupies the start of the watch layout. WindowManager
                // needs the physical edge opposite the player, including in RTL.
                params.gravity = Gravity.getAbsoluteGravity(Gravity.END | Gravity.TOP,
                        getResources().getConfiguration().getLayoutDirection());
            } else {
                int videoHeight = Math.min(metrics.heightPixels / 2,
                        metrics.widthPixels * 9 / 16 + MobileUi.dp(this, 56));
                com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView player =
                        com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter.instance(this).getPlayer();
                if (player instanceof MobilePlaybackSession) player = ((MobilePlaybackSession) player).ui();
                if (player instanceof MobilePlaybackFragment) {
                    int bottom = ((MobilePlaybackFragment) player).getVideoBottomOnScreen();
                    if (bottom > 0 && bottom < metrics.heightPixels) videoHeight = bottom;
                }
                params.height = metrics.heightPixels - videoHeight;
            }
            params.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        } else if (page.menu) {
            android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
            params.width = Math.min(getResources().getDimensionPixelSize(R.dimen.mobile_sheet_max_width), metrics.widthPixels);
            params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            root.measure(View.MeasureSpec.makeMeasureSpec(params.width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            params.height = Math.min(root.getMeasuredHeight() + barInset, Math.round(metrics.heightPixels * .82f));
            params.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
            params.dimAmount = .5f;
        } else {
            params.height = WindowManager.LayoutParams.MATCH_PARENT;
        }
        getWindow().setAttributes(params);
        getWindow().getDecorView().setSystemUiVisibility(commentSheet && fullscreenComments()
                ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
        setFinishOnTouchOutside(page.menu);
        updatePlayerCommentsWidth(commentSheet && fullscreenComments() ? params.width : 0);
    }

    private void updatePlayerCommentsWidth(int width) {
        com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView player =
                com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter.instance(this).getPlayer();
        if (player instanceof MobilePlaybackSession) player = ((MobilePlaybackSession) player).ui();
        if (player instanceof MobilePlaybackFragment)
            ((MobilePlaybackFragment) player).setCommentsPanelWidth(width);
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent event) {
        if (event.getActionMasked() == android.view.MotionEvent.ACTION_OUTSIDE) {
            if (page != null && page.menu) finish();
            return true;
        }
        return super.onTouchEvent(event);
    }

    private boolean fullscreenComments() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private void updateCommentPanel() {
        if (sheetHeader != null) sheetHeader.update(isPlayerSheet() && fullscreenComments(), page.menu);
    }

    @Override
    public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        if (page == null) return;
        if (page.menu) {
            rememberPage();
            render();
        } else {
            updateWindow(isPlayerSheet());
            updateCommentPanel();
        }
    }

    private CharSequence label(OptionItem item) {
        String title = item.getTitle() == null ? "" : item.getTitle().toString().replace("SmartTube", "NikoTube");
        if (item.getDescription() == null) return title;
        android.text.SpannableString text = new android.text.SpannableString(
                title + "\n" + item.getDescription());
        text.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.mobile_text_secondary)),
                title.length(), text.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new android.text.style.RelativeSizeSpan(0.85f),
                title.length(), text.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private boolean select(OptionItem item, boolean checked) {
        if (checked && item.getRequired() != null)
            for (OptionItem required : item.getRequired())
                if (!required.isSelected()) {
                    Toast.makeText(
                                    this,
                                    getString(
                                            com.liskovsoft.smartyoutubetv2.tv.R.string
                                                    .require_checked,
                                            required.getTitle()),
                                    Toast.LENGTH_LONG)
                            .show();
                }
        item.onSelect(checked);
        if (checked && item.getRadio() != null)
            for (OptionItem other : item.getRadio())
                if (other != item && other.isSelected()) other.onSelect(false);
        for (Map.Entry<OptionItem, CompoundButton> entry : optionButtons.entrySet())
            if (!(entry.getValue() instanceof RadioButton))
                entry.getValue().setChecked(entry.getKey().isSelected());
        return true;
    }

    private void bindComments(CommentsReceiver receiver) {
        comments = new MobileCommentList(this, scroller, receiver, page.parent, page.parent == null ? parent -> {
            pendingParent = parent;
            try {
                receiver.onCommentClicked(parent.item);
            } finally {
                pendingParent = null;
            }
        } : null);
        body.addView(comments, new LinearLayout.LayoutParams(-1, -2));
        comments.start();
    }

    private void bindChat(ChatReceiver receiver) {
        chat = receiver;
        LinearLayout list = MobileUi.column(this);
        body.addView(list);
        receiver.setCallback(
                item ->
                        runOnUiThread(
                                () -> {
                                    if (chat != receiver || closing) return;
                                    list.addView(
                                            MobileUi.text(
                                                    this,
                                                    item.getAuthorName() + "\n" + item.getMessage(),
                                                    16));
                                    while (list.getChildCount() > 100) list.removeViewAt(0);
                                }));
    }

    private void detachReceivers() {
        if (comments != null) {
            comments.detach();
            comments = null;
        }
        if (chat != null) {
            chat.setCallback(null);
            chat = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (canGoBack()) goBack();
        else finish();
    }

    @Override
    public void goBack() {
        if (!backstack.isEmpty()) {
            detachReceivers();
            page = backstack.pop();
            render();
        } else finish();
    }

    @Override
    public void clearBackstack() {
        backstack.clear();
    }

    @Override
    public boolean canGoBack() {
        return !backstack.isEmpty();
    }

    @Override
    public boolean isShown() {
        return !isFinishing() && !paused;
    }

    @Override
    public boolean isTransparent() {
        return page != null && (page.transparent || isPlayerSheet() || page.menu);
    }

    @Override
    public boolean isOverlay() {
        // The portrait player is already above the sheet; TV dialog fitting would shrink it.
        return page != null && (page.overlay || isPlayerSheet() || page.menu);
    }

    @Override
    public boolean isPaused() {
        return paused;
    }

    @Override
    public int getViewId() {
        return page == null ? 0 : page.id;
    }

    @Override
    protected void onResume() {
        super.onResume();
        paused = false;
    }

    @Override
    protected void onPause() {
        paused = true;
        // Fullscreen can temporarily pause this window while the watch Activity rotates.
        // Watch navigation, video replacement and explicit dismissal own comment closure.
        if (page != null && page.menu && !isChangingConfigurations()) finish();
        super.onPause();
    }

    static void dismissComments(android.content.Context context) {
        AppDialogView dialog = AppDialogPresenter.instance(context).getView();
        if (dialog instanceof MobileDialogActivity && ((MobileDialogActivity) dialog).isPlayerSheet())
            dialog.finish();
    }

    static void updateCommentsLayout(android.content.Context context) {
        AppDialogView dialog = AppDialogPresenter.instance(context).getView();
        if (dialog instanceof MobileDialogActivity && ((MobileDialogActivity) dialog).isPlayerSheet()
                && !((MobileDialogActivity) dialog).closing) {
            MobileDialogActivity sheet = (MobileDialogActivity) dialog;
            sheet.updateWindow(true);
            sheet.updateCommentPanel();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (page != null) {
            rememberPage();
            state.putBoolean("menu_sheet", page.menu);
            state.putBoolean("share_time", page.startAt);
            state.putInt("sheet_offset", page.offset);
        }
    }

    @Override
    public void finish() {
        if (closing) return;
        closing = true;
        updatePlayerCommentsWidth(0);
        detachReceivers();
        presenter.onFinish();
        super.finish();
    }

    @Override
    protected void onDestroy() {
        detachReceivers();
        if (presenter != null && presenter.getView() == this) {
            presenter.onViewDestroyed();
            presenter.setView(null);
        }
        super.onDestroy();
    }
}
