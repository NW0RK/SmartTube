package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.Intent;
import android.net.Uri;

import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper;
import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.sharedutils.prefs.GlobalPreferences;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Playlist;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SimpleMediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoPages;
import com.liskovsoft.smartyoutubetv2.common.utils.IntentExtractor;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import io.reactivex.Observable;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class MobileContentTest {
    @Before public void setup() {
        GlobalPreferences.instance(RuntimeEnvironment.getApplication());
    }

    private Video shortVideo(String id) {
        Video video = Video.from(id);
        video.isShorts = true;
        return video;
    }

    private MediaGroup page(int type, String key, Video... videos) {
        List<MediaItem> items = new ArrayList<>();
        for (Video video : videos) items.add(SimpleMediaItem.from(video));
        return (MediaGroup) Proxy.newProxyInstance(MediaGroup.class.getClassLoader(),
                new Class[]{MediaGroup.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getNextPageKey": return key;
                        case "getType": return type;
                        case "getMediaItems": return items;
                        case "isEmpty": return items.isEmpty();
                        default: return null;
                    }
                });
    }

    private ContentService service(Function<String, Observable<MediaGroup>> fetch) {
        return (ContentService) Proxy.newProxyInstance(ContentService.class.getClassLoader(),
                new Class[]{ContentService.class}, (proxy, method, args) -> {
                    assertEquals("continueGroupObserve", method.getName());
                    return fetch.apply(((MediaGroup) args[0]).getNextPageKey());
                });
    }

    @Test public void mixedPagesKeepGenuineVideosEvenAfterEightShorts() {
        Video[] items = new Video[12];
        for (int i = 0; i < 9; i++) items[i] = shortVideo("reel" + i);
        items[9] = Video.from("sponsor");
        items[9].isPromoted = true;
        items[10] = Video.from("ad");
        items[10].badge = "Sponsored";
        items[11] = Video.from("ordinary");
        items[11].title = "Shorts, Ads and #tags";
        items[11].badge = "0:18";
        for (int type : new int[]{MediaGroup.TYPE_HOME, MediaGroup.TYPE_SEARCH, MediaGroup.TYPE_HISTORY,
                MediaGroup.TYPE_USER_PLAYLISTS, MediaGroup.TYPE_CHANNEL, MediaGroup.TYPE_SUGGESTIONS,
                MediaGroup.TYPE_SUBSCRIPTIONS, MediaGroup.TYPE_CHANNEL_UPLOADS}) {
            VideoGroup group = VideoGroup.from(page(type, null, items));
            assertFalse(group.isShorts());
            assertEquals(1, group.getSize());
            assertEquals("ordinary", group.get(0).videoId);
        }
        VideoGroup explicit = VideoGroup.from(page(MediaGroup.TYPE_SHORTS, "more", items[11]));
        assertTrue(explicit.isEmpty());
        assertNull(explicit.getNextPageKey());
    }

    @Test public void autoplayAndShuffleCheckBareIdsAgainstOriginalShelves() {
        Video ad = Video.from("ad");
        ad.isPromoted = true;
        List<MediaGroup> shelves = Arrays.asList(null,
                page(MediaGroup.TYPE_SHORTS, null, Video.from("reel")),
                page(MediaGroup.TYPE_SUGGESTIONS, null, shortVideo("short"), ad, Video.from("normal")));
        MediaItemMetadata metadata = (MediaItemMetadata) Proxy.newProxyInstance(MediaItemMetadata.class.getClassLoader(),
                new Class[]{MediaItemMetadata.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getSuggestions": return shelves;
                        case "getNextVideo": return SimpleMediaItem.from(Video.from("reel"));
                        case "getShuffleVideo": return SimpleMediaItem.from(Video.from("ad"));
                        default:
                            if (method.getReturnType() == boolean.class) return false;
                            if (method.getReturnType() == long.class) return 0L;
                            return null;
                    }
                });
        Video current = Video.from("watch");
        current.sync(metadata);
        assertNull(current.nextMediaItem);
        assertNull(current.shuffleMediaItem);
        assertTrue(Video.isExcluded(SimpleMediaItem.from(Video.from("short")), metadata));
        assertFalse(Video.isExcluded(SimpleMediaItem.from(Video.from("normal")), metadata));
    }

    @Test public void legacyFilterNeverInfersFormatFromDurationOrHashtag() {
        for (long millis : new long[]{12_000, 72_000, 135_000}) {
            MediaItem item = (MediaItem) Proxy.newProxyInstance(MediaItem.class.getClassLoader(),
                    new Class[]{MediaItem.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "getTitle": return "Guitar #lesson";
                            case "getDurationMs": return millis;
                            case "isShorts": return false;
                            default: return null;
                        }
                    });
            assertFalse(YouTubeHelper.isShorts(item, true));
            assertFalse(YouTubeHelper.isShorts(item, false));
        }
    }

    @Test public void invisiblePagesContinueAndRepeatedTokensStopWithoutDuplicates() {
        int type = MediaGroup.TYPE_SEARCH;
        VideoGroup group = VideoGroup.from(page(type, "A", shortVideo("one")));
        List<String> requests = new ArrayList<>();
        ContentService content = service(token -> {
            requests.add(token);
            switch (token) {
                case "A": return Observable.just(page(type, "B", shortVideo("two")));
                case "B": return Observable.just(page(type, "C"));
                case "C": return Observable.just(page(type, "D", Video.from("visible")));
                case "D": return Observable.just(page(type, "E", Video.from("visible"), shortVideo("three")));
                case "E": return Observable.just(page(type, "D", Video.from("last")));
                default: throw new AssertionError(token);
            }
        });
        VideoPages.first(content, group).test().assertResult(group);
        assertEquals(1, group.getSize());
        assertEquals(Arrays.asList("A", "B", "C"), requests);
        VideoPages.next(content, group).test().assertResult(group);
        assertEquals(2, group.getSize());
        assertSame(group, group.get(1).getGroup());
        VideoPages.next(content, group).test().assertResult();
        assertEquals(Arrays.asList("A", "B", "C", "D", "E"), requests);
    }

    @Test public void cancelledAndFailedContinuationsCanRetryButCannotOverlap() {
        VideoGroup group = VideoGroup.from(page(MediaGroup.TYPE_HISTORY, "start", shortVideo("one")));
        ContentService delayed = service(key -> Observable.never());
        io.reactivex.disposables.Disposable pending = VideoPages.next(delayed, group).subscribe();
        VideoPages.next(delayed, group).test().assertResult();
        pending.dispose();
        assertEquals("start", group.getNextPageKey());
        VideoPages.next(service(key -> Observable.error(new IllegalStateException())), group)
                .test().assertError(IllegalStateException.class);
        assertEquals("start", group.getNextPageKey());
        VideoPages.next(service(key -> Observable.just(page(MediaGroup.TYPE_HISTORY, "start",
                shortVideo("repeated")))), group).test().assertResult();
        assertNull(group.getNextPageKey());
    }

    @Test public void explicitLinksPlayAsVideosAndStayOutOfQueueAndRestoredHistory() {
        String id = "abcD_1234-5";
        String link = "https://www.youtube.com/shorts/" + id + "?list=RDxyz&si=abc";
        for (Intent intent : new Intent[]{new Intent(Intent.ACTION_VIEW, Uri.parse(link)),
                new Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, "Watch this " + link)}) {
            assertEquals(id, IntentExtractor.extractVideoId(intent));
            assertEquals(id, IntentExtractor.extractShortsId(intent));
            assertNull(IntentExtractor.extractPlaylistId(intent));
        }
        Video reel = shortVideo(id);
        assertTrue(Video.from(reel).isExcluded());
        assertTrue(Video.from(reel.toMediaItem()).isExcluded());
        assertTrue(Video.fromString(reel.copy().toString()).isExcluded());
        Video normal = Video.from("normal");
        Video previous = Video.from("previous");
        Playlist queue = Playlist.instance();
        queue.clear();
        try {
            queue.setCurrent(previous);
            queue.add(reel);
            queue.add(normal);
            assertSame(normal, queue.getNext());
            queue.setCurrent(normal);
            assertSame(previous, queue.getPrevious());
            assertEquals(2, VideoGroup.from(queue.getAllReversed()).getSize());
        } finally {
            queue.clear();
        }
    }
}
