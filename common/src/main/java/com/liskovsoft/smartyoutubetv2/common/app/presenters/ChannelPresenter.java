package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import android.annotation.SuppressLint;
import android.content.Context;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoPages;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.VideoActionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelView;
import com.liskovsoft.smartyoutubetv2.common.misc.BrowseProcessorManager;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.utils.LoadingManager;
import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;

import java.util.ArrayList;
import java.util.List;

public class ChannelPresenter extends BasePresenter<ChannelView> implements VideoGroupPresenter {
    private static final String TAG = ChannelPresenter.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static ChannelPresenter sInstance;
    private final BrowseProcessorManager mBrowseProcessor;
    private String mChannelId;
    private final List<List<MediaGroup>> mPendingGroups = new ArrayList<>();
    private Disposable mUpdateAction;
    private Disposable mScrollAction;
    private final io.reactivex.disposables.CompositeDisposable mRowActions =
            new io.reactivex.disposables.CompositeDisposable();
    public static final int SORTED_GROUP = 144;
    public static final int SEARCH_GROUP = 112;
    private int mSortIdx;
    private Disposable mInteractiveAction;
    private Video mChannel;

    private interface OnChannelId {
        void onChannelId(String channelId);
    }

    public interface OnUploadsRow {
        void onUploadsRow(Observable<MediaGroup> row);
    }

    public ChannelPresenter(Context context) {
        super(context);
        mBrowseProcessor = new BrowseProcessorManager(getContext(), this::syncItem);
    }

    public static ChannelPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new ChannelPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    @Override
    public void onViewInitialized() {
        super.onViewInitialized();

        if (mChannelId != null) {
            getView().clear();
            updateRows(obtainChannelObservable(mChannelId));
        } else if (!mPendingGroups.isEmpty()) {
            getView().clear();
            for (List<MediaGroup> group : mPendingGroups) {
                updateRows(group);
            }
            mPendingGroups.clear();
        }
    }

    @Override
    public void onViewDestroyed() {
        super.onViewDestroyed();
        disposeActions();
    }

    @Override
    public void onFinish() {
        super.onFinish();

        // Destroy the cache only (!) when user pressed back (e.g. wants to explicitly kill the activity)
        // Otherwise keep the cache to easily restore in case activity is killed by the system.
        mChannelId = null;
        mPendingGroups.clear();
        disposeActions();
    }

    @Override
    public void onVideoItemSelected(Video item) {
        // NOP
    }

    @Override
    public void onVideoItemClicked(Video item) {
        VideoActionPresenter.instance(getContext()).apply(item);
    }

    @Override
    public void onVideoItemLongClicked(Video item) {
        VideoMenuPresenter.instance(getContext()).showMenu(item);
    }

    @Override
    public void onScrollEnd(Video item) {
        if (item == null) {
            Log.e(TAG, "Can't scroll. Video is null.");
            return;
        }

        if (item.getGroup() == null) {
            Log.e(TAG, "Can't scroll. Video group is null.");
            return;
        }

        VideoGroup group = item.getGroup();

        Log.d(TAG, "onScrollEnd: Group title: " + group.getTitle());

        continueGroup(group);
    }

    @Override
    public boolean hasPendingActions() {
        return RxHelper.isAnyActionRunning(mScrollAction, mUpdateAction);
    }

    public static boolean canOpenChannel(Video item) {
        if (item == null) {
            return false;
        }

        return item.videoId != null || item.channelId != null || item.belongsToChannelUploads();
    }

    public void openChannel(Video item) {
        mChannel = item;
        extractChannelId(item, this::openChannel);
    }

    public void openChannel(String channelId) {
        if (channelId == null) {
            return;
        }

        disposeActions();
        if (mChannel != null && mChannel.channelId != null && !channelId.equals(mChannel.channelId))
            mChannel = null;
        mChannelId = channelId;

        if (getView() != null) {
            getView().clear();
            updateRows(obtainChannelObservable(channelId));
            // Fix double results. Prevent from doing the same in onViewInitialized()
            //mChannelId = null;
        }

        getViewManager().startView(ChannelView.class);
    }

    public String getChannelId() {
        return mChannel != null && mChannel.channelId != null ? mChannel.channelId : mChannelId;
    }

    public void setChannelId(String channelId) {
        mChannelId = channelId;
    }

    public Video getChannel() {
        return mChannel;
    }

    public void setChannel(Video channel) {
        mChannel = channel;
    }

    private void disposeActions() {
        RxHelper.disposeActions(mUpdateAction, mScrollAction, mInteractiveAction);
        mRowActions.clear();
        getServiceManager().disposeActions();
        mSortIdx = 0;
        mBrowseProcessor.dispose();
    }

    private void updateRows(Observable<List<MediaGroup>> group) {
        Log.d(TAG, "updateRows: Start loading...");

        disposeActions();

        getView().showProgressBar(true);

        mUpdateAction = group
                .subscribe(
                        this::updateRows,
                        error -> {
                            Log.e(TAG, "updateRows error: %s", error.getMessage());
                            getView().showProgressBar(false);
                        }
                 );
    }

    public Observable<List<MediaGroup>> obtainChannelObservable(String channelId) {
        return getContentService().getChannelObserve(channelId);
    }

    public void updateRows(List<MediaGroup> mediaGroups) {
        if (getView() == null) { // starting from outside (e.g. MediaServiceManager)
            mChannelId = null;
            mPendingGroups.add(mediaGroups);
            getViewManager().startView(ChannelView.class);
            return;
        }

        // The view could be running in the background
        getViewManager().startView(ChannelView.class);

        for (MediaGroup mediaGroup : mediaGroups) {
            if (mediaGroup == null || mediaGroup.getType() == MediaGroup.TYPE_SHORTS ||
                    (mediaGroup.getMediaItems() == null && mediaGroup.getNextPageKey() == null)) {
                Log.d(TAG, "Skipping absent or excluded channel row");
                continue;
            }

            mRowActions.add(VideoPages.first(getContentService(), VideoGroup.from(mediaGroup)).subscribe(group -> {
                if (getView() == null) return;
                getView().update(group);
                mBrowseProcessor.process(group);
            }, error -> Log.e(TAG, "Channel row: %s", error.getMessage())));
        }

        getView().showProgressBar(false);
    }

    private void continueGroup(VideoGroup group) {
        boolean scrollInProgress = mScrollAction != null && !mScrollAction.isDisposed();

        if (scrollInProgress) {
            return;
        }

        if (getView() == null) {
            Log.e(TAG, "Can't continue group. The view is null.");
            return;
        }

        if (group == null) {
            Log.e(TAG, "Can't continue group. The group is null.");
            return;
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.getTitle());

        getView().showProgressBar(true);

        mScrollAction = VideoPages.next(getContentService(), group)
                .subscribe(
                        newGroup -> {
                            getView().update(newGroup);
                            mBrowseProcessor.process(newGroup);
                        },
                        error -> {
                            Log.e(TAG, "continueGroup error: %s", error.getMessage());
                            if (getView() != null) {
                                getView().showProgressBar(false);
                            }
                        },
                        () -> getView().showProgressBar(false)
                );
    }

    /**
     * Sort channel content: move Uploads on top.
     */
    private void moveToTopIfNeeded(List<MediaGroup> mediaGroups) {
        moveToTop(mediaGroups, R.string.playlists_row_name);
        moveToTop(mediaGroups, R.string.popular_uploads_row_name);
        moveToTop(mediaGroups, R.string.uploads_row_name);
        moveToTop(mediaGroups, R.string.live_now_row_name);
    }

    private void moveToTop(List<MediaGroup> mediaGroups, int rowNameResId) {
        if (rowNameResId <= 0) {
            return;
        }

        String rowName = getContext().getString(rowNameResId);

        List<MediaGroup> group = Helpers.removeIf(mediaGroups, value -> rowName.equals(value.getTitle()));

        if (group != null) {
            mediaGroups.addAll(0, group);
        }
    }

    public void clear() {
        if (getView() != null) {
            getView().clear();
        }
        mChannel = null;
        mChannelId = null;
    }

    private void extractChannelId(Video item, OnChannelId callback) {
        if (item != null) {
            if (item.channelId != null) {
                callback.onChannelId(item.channelId);
            } else if (item.videoId != null) {
                LoadingManager.showLoading(getContext(), true);
                getServiceManager().loadMetadata(item, metadata -> {
                    LoadingManager.showLoading(getContext(), false);
                    callback.onChannelId(metadata.getChannelId());
                    item.channelId = metadata.getChannelId();
                },
                e -> LoadingManager.showLoading(getContext(), false),
                () -> LoadingManager.showLoading(getContext(), false));
            } else if (item.belongsToChannelUploads()) {
                LoadingManager.showLoading(getContext(), true);
                // Maybe this is subscribed items view
                ChannelUploadsPresenter.instance(getContext())
                        .obtainGroup(item, group -> {
                            LoadingManager.showLoading(getContext(), false);
                            // Some uploads groups doesn't contain channel button.
                            // Use data from first item instead.
                            if (group.getChannelId() == null) {
                                List<MediaItem> mediaItems = group.getMediaItems();

                                // Filter collaborative items
                                MediaItem first = Helpers.findFirst(mediaItems, mediaItem -> Helpers.startsWith(mediaItem.getAuthor(), item.getAuthor()));

                                if (first == null && mediaItems != null && !mediaItems.isEmpty()) {
                                    first = mediaItems.get(0);
                                }

                                if (first != null) {
                                    extractChannelId(Video.from(first), callback);
                                }

                                return;
                            }

                            callback.onChannelId(group.getChannelId());
                            item.channelId = group.getChannelId();
                        },
                        e -> LoadingManager.showLoading(getContext(), false),
                        () -> LoadingManager.showLoading(getContext(), false));
            }
        }
    }

    public void onSearchSettingsClicked() {
        loadSortingOptions(null);
    }

    public int selectedSort() { return mSortIdx; }

    public void restoreSort(int index) {
        loadSortingOptions(index);
    }

    private void loadSortingOptions(Integer restoreIndex) {
        RxHelper.disposeActions(mInteractiveAction);
        mInteractiveAction = getContentService().getChannelSortingOptionsObserve(getChannelId()).subscribe(items -> {
            if (getView() == null) return;
            if (items.isEmpty()) {
                getView().sortingUnavailable();
                return;
            }
            if (restoreIndex != null && restoreIndex >= 0 && restoreIndex < items.size()) {
                sort(items.get(restoreIndex), restoreIndex);
                return;
            }
            AppDialogPresenter dialog = AppDialogPresenter.instance(getContext());
            List<OptionItem> options = new ArrayList<>();
            for (int i = 0; i < items.size(); i++) {
                final int index = i;
                MediaGroup group = items.get(i);
                if (group == null || group.getTitle() == null) continue;
                options.add(UiOptionItem.from(group.getTitle(), option -> {
                    if (!option.isSelected()) return;
                    dialog.closeDialog();
                    sort(group, index);
                }, mSortIdx == index));
            }
            if (options.isEmpty()) {
                getView().sortingUnavailable();
                return;
            }
            dialog.appendRadioCategory(getContext().getString(R.string.search_sorting), options);
            dialog.showDialog();
        }, error -> {
            Log.e(TAG, "Channel sort options: %s", error.getMessage());
            if (getView() != null) getView().sortingUnavailable();
        });
    }

    private void sort(MediaGroup group, int index) {
        loadSelection(getContentService().continueGroupObserve(group), SORTED_GROUP, group.getTitle(), index);
    }

    public boolean onSearchSubmit(String query) {
        if (query == null || query.trim().isEmpty()) return false;
        loadSelection(getContentService().getChannelSearchObserve(getChannelId(), query),
                SEARCH_GROUP, query, mSortIdx);
        return true;
    }

    private void loadSelection(Observable<MediaGroup> source, int id, String title, int sortIndex) {
        if (getView() == null) return;
        RxHelper.disposeActions(mInteractiveAction);
        getView().showProgressBar(true);
        mInteractiveAction = source.concatMap(page -> VideoPages.first(getContentService(), VideoGroup.from(page)))
                .subscribe(group -> {
                    if (getView() == null) return;
                    getView().showProgressBar(false);
                    if (group.isEmpty()) {
                        MessageHelpers.showMessage(getContext(), R.string.nothing_found);
                        return;
                    }
                    mSortIdx = sortIndex;
                    group.setId(id);
                    group.setPosition(0);
                    group.setTitle(title);
                    group.setAction(VideoGroup.ACTION_REPLACE);
                    getView().update(group);
                    mBrowseProcessor.process(group);
                    getView().setPosition(1);
                }, error -> {
                    Log.e(TAG, "Channel results: %s", error.getMessage());
                    if (getView() != null) {
                        getView().showProgressBar(false);
                        MessageHelpers.showMessage(getContext(), R.string.nothing_found);
                    }
                }, () -> { if (getView() != null) getView().showProgressBar(false); });
    }
}
