package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.view.View;

import androidx.recyclerview.widget.GridLayoutManager;

import com.liskovsoft.sharedutils.prefs.GlobalPreferences;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 28, qualifiers = "w360dp-h800dp-port-mdpi")
public class MobileFeedRestorationTest {
    private ActivityController<Activity> host;
    private MobileFeedView feed;

    @Before public void setup() {
        host = Robolectric.buildActivity(Activity.class).setup();
        host.get().setTheme(R.style.MobileTheme);
        GlobalPreferences.instance(host.get().getApplicationContext());
        feed = new MobileFeedView(host.get(), v -> {}, v -> {}, v -> {});
        host.get().setContentView(feed);
    }

    @After public void teardown() { host.destroy(); }

    private void layout() {
        feed.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY));
        feed.layout(0, 0, 360, 600);
    }

    private VideoGroup group(int id, int start, int count) {
        List<Video> videos = new ArrayList<>();
        for (int i = start; i < start + count; i++) {
            Video video = Video.from("video-" + id + "-" + i);
            video.title = "Video " + i;
            videos.add(video);
        }
        VideoGroup group = VideoGroup.from(videos);
        group.setId(id);
        return group;
    }

    @Test public void switchingTabsRestoresExactAnchorAndOriginalPageOwner() {
        VideoGroup first = group(1, 0, 6);
        VideoGroup page = group(1, 6, 8);
        feed.update(first);
        feed.update(page);
        layout();
        GridLayoutManager grid = (GridLayoutManager) feed.list.getLayoutManager();
        grid.scrollToPositionWithOffset(7, -45);
        layout();
        Bundle position = feed.savePosition();
        assertEquals(7, position.getInt("index"));
        MobileFeedAdapter.Content home = new MobileFeedAdapter.Content(feed.adapter);
        feed.idle();
        feed.update(group(2, 0, 5));
        layout();
        feed.idle();
        feed.adapter.restore(home);
        feed.restorePosition(position);
        layout();
        assertEquals(7, grid.findFirstVisibleItemPosition());
        assertEquals(-45, grid.findViewByPosition(7).getTop());
        assertEquals(7, feed.adapter.indexOf(page.get(1)));
        assertSame(page, page.get(1).getGroup());
        assertSame(first, feed.adapter.groupAt(0));
    }

    @Test public void recreatedFeedWaitsForEnoughVisiblePages() {
        Bundle pending = new Bundle();
        pending.putInt("index", 8);
        pending.putInt("offset", -19);
        feed.restorePosition(pending);
        feed.update(group(4, 0, 4));
        layout();
        assertSame(pending, feed.savePosition());
        feed.update(group(4, 4, 12));
        layout();
        assertEquals(8, feed.savePosition().getInt("index"));
        assertEquals(-19, feed.savePosition().getInt("offset"));
    }

    @Test public void watchDetailsCanRestoreBeforeRecommendationsArrive() {
        View details = new View(host.get());
        details.setMinimumHeight(1200);
        feed.adapter.setHeader(details);
        layout();
        feed.list.scrollBy(0, 255);
        Bundle saved = feed.savePosition();
        feed.list.scrollBy(0, -255);
        feed.restorePosition(saved);
        layout();
        assertEquals(-255, feed.savePosition().getInt("offset"));
        feed.update(group(8, 0, 4));
        layout();
        assertEquals(-255, feed.savePosition().getInt("offset"));
    }

    @Test public void channelSearchAndSortedResultsDoNotPolluteAllVideos() {
        feed.adapter.separateGroup(112);
        feed.adapter.separateGroup(144);
        feed.update(group(8, 0, 4));
        feed.update(group(112, 0, 3));
        feed.update(group(144, 0, 6));
        assertEquals(4, feed.adapter.getItemCount());
        feed.adapter.showGroup(112);
        assertEquals(3, feed.adapter.getItemCount());
        feed.adapter.showGroup(144);
        assertEquals(6, feed.adapter.getItemCount());
        feed.adapter.showGroup(null);
        assertEquals(4, feed.adapter.getItemCount());
    }
}
