package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import com.liskovsoft.mediaserviceinterfaces.ContentService;

import io.reactivex.Observable;

/** Follow continuation tokens until the group gains a visible item or reaches the end. */
public final class VideoPages {
    private VideoPages() {}

    public static Observable<VideoGroup> first(ContentService service, VideoGroup group) {
        return group.isEmpty() ? next(service, group).defaultIfEmpty(group) : Observable.just(group);
    }

    public static Observable<VideoGroup> next(ContentService service, VideoGroup group) {
        return Observable.defer(() -> {
            int size = group.getSize();
            // A page can consist entirely of excluded or already loaded items. Repeating the
            // subscription keeps cancellation effective and doesn't recurse on synchronous sources.
            return Observable.defer(() -> {
                String token = group.getNextPageKey();
                if (!group.claimPage(token)) return Observable.<VideoGroup>empty();
                return service.continueGroupObserve(group.getMediaGroup())
                        .map(page -> VideoGroup.from(group, page))
                        .doOnError(error -> group.retryPage(token))
                        .doOnDispose(() -> group.retryPage(token));
            }).repeatUntil(() -> group.getSize() > size || group.getNextPageKey() == null)
                    .filter(updated -> updated.getSize() > size);
        });
    }
}
