package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import static org.junit.Assert.*;

import android.app.Application;

import com.google.gson.Gson;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.sharedutils.prefs.GlobalPreferences;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.youtubeapi.common.models.gen.ItemWrapper;
import com.liskovsoft.youtubeapi.common.models.impl.mediaitem.NextMediaItem;
import com.liskovsoft.youtubeapi.common.models.impl.mediaitem.WrapperMediaItem;
import com.liskovsoft.youtubeapi.next.v2.gen.NextVideoItem;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class MobileServiceMetadataTest {
    private final Gson gson = new Gson();

    @Before public void setup() {
        GlobalPreferences.instance(RuntimeEnvironment.getApplication());
    }

    private MediaItem item(String renderer) {
        return new WrapperMediaItem(gson.fromJson("{" + renderer.replace('\'', '"') + "}", ItemWrapper.class));
    }

    @Test public void reelEndpointsAndFormatOverlaysAreExcludedAcrossClients() {
        assertTrue(item("'reelItemRenderer':{'videoId':'reel'}").isShorts());
        assertTrue(item("'shortsLockupViewModel':{}").isShorts());
        assertTrue(item("'tileRenderer':{'style':'TILE_STYLE_YTLR_SHORTS'}").isShorts());
        assertTrue(item("'gridVideoRenderer':{'navigationEndpoint':{'reelWatchEndpoint':{'videoId':'reel'}}}").isShorts());
        assertTrue(item("'playlistVideoRenderer':{'thumbnailOverlays':[" +
                "{'thumbnailOverlayTimeStatusRenderer':{'style':'DEFAULT'}}," +
                "{'thumbnailOverlayTimeStatusRenderer':{'style':'SHORTS'}}]}").isShorts());
        String next = "{\"endpoint\":{\"reelWatchEndpoint\":{\"videoId\":\"reel\"}}}";
        MediaItem autoplay = new NextMediaItem(gson.fromJson(next, NextVideoItem.class));
        assertEquals("reel", autoplay.getVideoId());
        assertTrue(Video.isExcluded(autoplay));
    }

    @Test public void explicitPromotionsAndSecondaryBadgesAreRecognized() {
        assertTrue(item("'tileRenderer':{'contentType':'TILE_CONTENT_TYPE_AD'}").isPromoted());
        assertTrue(item("'videoRenderer':{'badges':[" +
                "{'metadataBadgeRenderer':{'style':'BADGE_STYLE_TYPE_SPONSORED'}}]}").isPromoted());
        String lockup = "'lockupViewModel':{'contentImage':{'thumbnailViewModel':{'overlays':[" +
                "{'thumbnailOverlayBadgeViewModel':{'thumbnailBadges':[" +
                "{'thumbnailBadgeViewModel':{'text':'0:22'}}," +
                "{'thumbnailBadgeViewModel':{'badgeStyle':'THUMBNAIL_OVERLAY_BADGE_STYLE_MARKER'}}]}}]}}}";
        assertTrue(item(lockup.replace("MARKER", "AD")).isPromoted());
        assertTrue(item(lockup.replace("MARKER", "SHORTS")).isShorts());
        assertFalse(Video.isExcluded(item(lockup.replace("MARKER", "DEFAULT"))));
    }

    @Test public void regularVideosKeepAvatarsAndNeverMatchByTitleOrLength() {
        String url = "https://example.org/avatar.jpg";
        String avatar = "{'decoratedAvatarViewModel':{'avatar':{'avatarViewModel':" +
                "{'image':{'sources':[{'url':'" + url + "'}]}}}}}";
        MediaItem search = item("'videoRenderer':{'videoId':'normal','title':{'simpleText':'Ad #shorts'}," +
                "'lengthText':{'simpleText':'0:09'},'avatar':" + avatar + "}");
        assertEquals(url, search.getAuthorImageUrl());
        assertFalse(Video.isExcluded(search));
        assertEquals(url, item("'lockupViewModel':{'metadata':{'lockupMetadataViewModel':" +
                "{'image':" + avatar + "}}}").getAuthorImageUrl());
        assertEquals(url, item("'videoRenderer':{'channelThumbnailSupportedRenderers':" +
                "{'channelThumbnailWithLinkRenderer':{'thumbnail':{'thumbnails':[{'url':'" +
                url + "'}]}}}}").getAuthorImageUrl());
    }
}
