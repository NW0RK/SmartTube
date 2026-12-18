package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Application;
import android.view.View;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;

import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.AbstractCommentsReceiver;
import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 28, qualifiers = "w320dp-h640dp-port-mdpi")
public class MobileCommentListTest {
    private Activity activity;
    private ScrollView scroll;
    private Receiver receiver;
    private MobileCommentList.Parent clicked;
    private MobileCommentList list;

    private final class Receiver extends AbstractCommentsReceiver {
        int starts, requests;
        Backup saved;
        CommentItem liked;
        CommentGroup requested;

        Receiver() { super(activity); }
        @Override public void onStart() {
            starts++;
            if (saved != null) loadBackup(saved);
        }
        @Override public void onFinish(Backup backup) {
            super.onFinish(backup);
            saved = backup;
        }
        @Override public void onLoadMore(CommentGroup group) { requested = group; requests++; }
        @Override public void onCommentLongClicked(CommentItem item) { liked = item; }
    }

    private static CommentGroup page(String token, CommentItem... items) {
        return new CommentGroup() {
            @Override public List<CommentItem> getComments() { return Arrays.asList(items); }
            @Override public String getNextCommentsKey() { return token; }
        };
    }

    private static CommentItem item(String id, String message, boolean liked, boolean thread) {
        return new CommentItem() {
            @Override public String getId() { return id; }
            @Override public String getMessage() { return message; }
            @Override public String getAuthorName() { return "@viewer"; }
            @Override public String getAuthorPhoto() { return null; }
            @Override public String getPublishedDate() { return "3 days ago"; }
            @Override public String getNestedCommentsKey() { return thread ? id : null; }
            @Override public boolean isLiked() { return liked; }
            @Override public String getLikeCount() { return liked ? "13" : "12"; }
            @Override public String getReplyCount() { return thread ? "7 replies" : null; }
            @Override public boolean isEmpty() { return !thread; }
        };
    }

    @Before public void create() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.MobileTheme);
        receiver = new Receiver();
        open(null);
    }

    private void open(MobileCommentList.Parent parent) {
        scroll = new ScrollView(activity);
        list = new MobileCommentList(activity, scroll, receiver, parent, parent == null ? item -> clicked = item : null);
        scroll.addView(list);
        activity.setContentView(scroll);
        list.start();
    }

    private void layout() {
        scroll.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY));
        scroll.layout(0, 0, 320, 200);
        scroll.getViewTreeObserver().dispatchOnPreDraw();
    }

    private Button footer() { return (Button) list.getChildAt(list.getChildCount() - 1); }

    @Test public void expansionAndLikesSurviveAVisitToRepliesAndRestoreTheScrollOffset() {
        String longText = "One\nTwo\nThree\nFour\nFive\nSix\nSeven";
        CommentItem parent = item("first", longText, false, true);
        receiver.addCommentGroup(page("next", parent, item("second", "Short message", false, false)));
        layout();
        Button expand = list.findViewById(R.id.mobile_comment_expand);
        TextView body = list.findViewById(R.id.mobile_comment_body);
        assertEquals(4, body.getMaxLines());
        assertEquals(View.VISIBLE, expand.getVisibility());
        assertEquals(View.GONE, list.getChildAt(1).findViewById(R.id.mobile_comment_expand).getVisibility());
        expand.performClick();
        layout();
        assertEquals("Show less", expand.getText().toString());
        assertTrue(body.getMaxLines() > 4);
        Button like = list.findViewById(R.id.mobile_comment_like);
        like.performClick();
        assertSame(parent, receiver.liked);
        CommentItem liked = item("first", longText, true, true);
        receiver.sync(liked);
        assertTrue(like.isSelected());
        assertEquals("13", like.getText().toString());
        assertTrue(like.getContentDescription().toString().contains("Unlike comment"));
        scroll.scrollTo(0, 64);
        list.findViewById(R.id.mobile_comment_replies).performClick();
        assertSame(liked, clicked.item);
        assertTrue(clicked.expanded);
        list.detach();
        Receiver original = receiver;
        receiver = new Receiver();
        open(clicked);
        layout();
        assertEquals("Show less", ((Button) list.findViewById(R.id.mobile_comment_expand)).getText().toString());
        list.detach();
        receiver = original;
        open(null);
        layout();
        assertEquals(64, scroll.getScrollY());
        assertTrue(list.findViewById(R.id.mobile_comment_like).isSelected());
        Button restored = list.findViewById(R.id.mobile_comment_expand);
        assertEquals("Show less", restored.getText().toString());
        restored.performClick();
        assertEquals("Read more", restored.getText().toString());
        assertEquals(View.VISIBLE, footer().getVisibility());
    }

    @Test public void pageFailuresRetryTheSameTokenAndRepeatedTokensStopPagination() {
        CommentItem one = item("one", "First", false, false);
        CommentGroup first = page("A", one, one, null, item("blank", "", false, false));
        receiver.addCommentGroup(first);
        layout();
        assertEquals(3, list.getChildCount()); // One comment, status and footer.
        assertFalse(list.findViewById(R.id.mobile_comment_like).isEnabled());
        assertNull(list.findViewById(R.id.mobile_comment_replies));
        footer().performClick();
        footer().performClick();
        assertSame(first, receiver.requested);
        assertEquals(1, receiver.requests);
        receiver.addCommentGroup(null);
        assertEquals(activity.getString(R.string.mobile_retry), footer().getText().toString());
        footer().performClick();
        assertEquals(2, receiver.requests);
        assertSame(first, receiver.requested);
        receiver.addCommentGroup(page("A", one, item("two", "Second", false, true)));
        assertEquals(4, list.getChildCount());
        assertEquals(View.GONE, footer().getVisibility());
        list.detach();
        list.onCommentGroup(page(null, item("late", "Late", false, true)));
        list.onSync(item("one", "First", true, false));
        assertEquals(4, list.getChildCount());
        assertFalse(list.findViewById(R.id.mobile_comment_like).isSelected());
    }

    @Test public void closingAnInterruptedFirstPageDoesNotCacheAFailedLoad() {
        receiver.addCommentGroup(null);
        assertEquals(View.VISIBLE, footer().getVisibility());
        list.detach();
        assertNull(receiver.saved);
        open(null);
        assertEquals(2, receiver.starts);
        receiver.addCommentGroup(page(null, item("new", "No replies needed", false, false)));
        assertEquals("No replies needed", ((TextView) list.findViewById(R.id.mobile_comment_body)).getText().toString());
        assertEquals(View.GONE, footer().getVisibility());
    }

    @Test public void repliesKeepTheParentAboveTheResultsWithoutOpeningAnotherThread() {
        list.detach();
        open(new MobileCommentList.Parent(item("one", "Parent", false, true), false));
        receiver.addCommentGroup(page(null, item("two", "Response", false, true)));
        layout();
        assertEquals("Parent", ((TextView) list.findViewById(R.id.mobile_comment_body)).getText().toString());
        assertNull(list.findViewById(R.id.mobile_comment_replies));
        assertNotNull(list.findViewById(R.id.mobile_comment_like));
    }
}
