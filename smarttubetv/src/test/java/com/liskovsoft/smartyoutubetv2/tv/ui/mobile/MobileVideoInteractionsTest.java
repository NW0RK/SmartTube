package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.fragment.app.FragmentActivity;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.*;
import com.liskovsoft.smartyoutubetv2.tv.R;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 28, qualifiers = "w360dp-h800dp-port-mdpi")
public class MobileVideoInteractionsTest {
    // Exercise the real action buttons and video binding without starting network playback.
    public static class TestPlayer extends MobilePlaybackFragment {
        Button like, share, save;
        int panelWidth;
        int videoBottom;
        private Video current;
        @Override public Video getVideo() { return current; }
        @Override public void setVideo(Video video) {
            current = video;
            super.setVideo(video);
        }
        @Override public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
            surface = new com.google.android.exoplayer2.ui.PlayerView(requireContext());
            ReflectionHelpers.setField(this, "overlay", new com.github.vkay94.dtpv.youtube.YouTubeOverlay(requireContext(), null));
            ReflectionHelpers.setField(this, "storyboard", new com.liskovsoft.smartyoutubetv2.tv.ui.playback.previewtimebar.StoryboardManager(requireContext()));
            LinearLayout row = new LinearLayout(requireContext());
            like = addButton(row, R.id.action_thumbs_up, "Like");
            share = addButton(row, R.id.action_share, "Share");
            save = addButton(row, R.id.action_playlist_add, "Save");
            return row;
        }
        private Button addButton(LinearLayout row, int id, String label) {
            return ReflectionHelpers.callInstanceMethod(this, "actionButton",
                    ReflectionHelpers.ClassParameter.from(LinearLayout.class, row),
                    ReflectionHelpers.ClassParameter.from(int.class, id),
                    ReflectionHelpers.ClassParameter.from(String.class, label));
        }
        @Override public void onActivityCreated(Bundle state) {
            // Complete Fragment's lifecycle without initializing network playback.
            ReflectionHelpers.setField(this, "mCalled", true);
        }
        @Override void setCommentsPanelWidth(int width) { panelWidth = width; }
        @Override int getVideoBottomOnScreen() { return videoBottom; }
        @Override public boolean isInPIPMode() { return false; }
    }

    private org.robolectric.android.controller.ActivityController<FragmentActivity> host(TestPlayer player) {
        org.robolectric.android.controller.ActivityController<FragmentActivity> host =
                Robolectric.buildActivity(FragmentActivity.class).setup();
        host.get().setTheme(R.style.MobileTheme);
        host.get().getSupportFragmentManager().beginTransaction().add(android.R.id.content, player).commitNow();
        player.mPlaybackPresenter.setView(player);
        player.getView().measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY));
        player.getView().layout(0, 0, 360, 100);
        return host;
    }

    @Test public void likeCountsRefreshWithoutBeingOverwrittenByLikeStateOrTvPreferences() {
        TestPlayer player = new TestPlayer();
        org.robolectric.android.controller.ActivityController<FragmentActivity> host = host(player);
        Video video = Video.from("first");
        player.setVideo(video);
        assertEquals("Like", player.like.getText().toString());
        video.likeCount = "12.3K";
        player.setVideo(video);
        player.setButtonState(R.id.action_thumbs_up, PlayerUI.BUTTON_ON);
        assertEquals("12.3K", player.like.getText().toString());
        assertTrue(player.like.isSelected());
        assertTrue(player.like.getContentDescription().toString().contains("12.3K"));
        video.likeCount = null;
        player.setVideo(video);
        player.setButtonState(R.id.action_thumbs_up, PlayerUI.BUTTON_OFF);
        assertEquals("12.3K", player.like.getText().toString());
        assertFalse(player.like.isSelected());
        video.likeCount = "0";
        player.setVideo(video);
        assertEquals("0", player.like.getText().toString());
        Video next = Video.from("next");
        next.likeCount = " ";
        player.setVideo(next);
        assertEquals("Like", player.like.getText().toString());
        next.likeCount = "42";
        player.setVideo(next);
        assertEquals("42", player.like.getText().toString());
        player.setVideo(null);
        assertEquals("Like", player.like.getText().toString());
        host.destroy();
    }

    @Test public void shareSheetPreservesCallbacksAndUsesTheSelectedTimestampForEveryLink() {
        TestPlayer player = new TestPlayer();
        org.robolectric.android.controller.ActivityController<FragmentActivity> host = host(player);
        Video video = Video.from("first");
        video.title = "Video title";
        player.setVideo(video);
        ReflectionHelpers.setField(player.mPlaybackPresenter, "mVideo", new java.lang.ref.WeakReference<>(video));
        player.share.performClick();
        org.robolectric.android.controller.ActivityController<MobileDialogActivity> dialog =
                Robolectric.buildActivity(MobileDialogActivity.class).create();
        MobileDialogActivity popup = dialog.get();
        int[] clicks = {0, 0, 0};
        List<OptionItem> choices = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            final int index = i;
            int label = new int[]{R.string.share_link, R.string.share_qr_link, R.string.share_embed_link}[i];
            choices.add(UiOptionItem.from(popup.getString(label), option -> clicks[index]++, false,
                    new VideoShare(video.videoId, 83, label)));
        }
        popup.show(Collections.singletonList(OptionCategory.stringList(null, choices)),
                video.getTitle(), false, false, false, 1);
        WindowManager.LayoutParams window = popup.getWindow().getAttributes();
        assertEquals(360, window.width);
        assertEquals(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, window.gravity);
        assertTrue(window.height > 0 && window.height < 520);
        assertTrue(window.x >= 0 && window.x + window.width <= 360);
        assertTrue(window.y >= 0 && window.y + window.height <= 800);
        assertTrue(popup.isOverlay());
        CheckBox time = popup.findViewById(R.id.mobile_share_time);
        assertEquals("Start at 1:23", time.getText().toString());
        assertFalse(time.isChecked());
        time.performClick();
        for (String action : new String[]{"Share", "QR code", "Embed"})
            findAction(popup.getWindow().getDecorView(), action).performClick();
        assertArrayEquals(new int[]{1, 1, 1}, clicks);
        assertEquals("https://youtu.be/first?t=83", ((VideoShare) choices.get(0).getData()).url().toString());
        assertEquals("https://youtu.be/first?t=83", ((VideoShare) choices.get(1).getData()).url().toString());
        assertEquals("https://www.youtube.com/embed/first?start=83",
                ((VideoShare) choices.get(2).getData()).url().toString());
        time.performClick();
        findAction(popup.getWindow().getDecorView(), "Embed").performClick();
        assertEquals("https://www.youtube.com/embed/first",
                ((VideoShare) choices.get(2).getData()).url().toString());
        android.view.MotionEvent outside = android.view.MotionEvent.obtain(0, 0,
                android.view.MotionEvent.ACTION_OUTSIDE, -10, -10, 0);
        popup.onTouchEvent(outside);
        outside.recycle();
        assertTrue(popup.isFinishing());
        dialog.destroy();
        host.destroy();
    }

    @Test public void presenterUpdatesDoNotReplaceTheCompactShareAndSaveLabels() {
        TestPlayer player = new TestPlayer();
        org.robolectric.android.controller.ActivityController<FragmentActivity> host = host(player);
        player.setButtonState(R.id.action_share, PlayerUI.BUTTON_OFF);
        player.setButtonState(R.id.action_playlist_add, PlayerUI.BUTTON_ON);
        assertEquals("Share", player.share.getText().toString());
        assertEquals("Save", player.save.getText().toString());
        assertTrue(player.save.isSelected());
        assertEquals("Remove from playlist", player.save.getContentDescription().toString());
        player.setButtonState(R.id.action_playlist_add, PlayerUI.BUTTON_OFF);
        assertEquals("Add to playlist", player.save.getContentDescription().toString());
        assertEquals("Save", player.save.getText().toString());
        host.destroy();
    }

    private View findAction(View view, String label) {
        if (label.equals(view.getContentDescription())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View action = findAction(group.getChildAt(i), label);
                if (action != null) return action;
            }
        }
        return null;
    }

    private MobileWatchActionStrip watchActions() {
        android.content.Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.MobileTheme);
        return new MobileWatchActionStrip(context, (row, id, label) -> {
            Button button = MobileUi.button(context, label, () -> {});
            button.setId(id);
            MobileUi.addButton(row, button);
            return button;
        }, () -> {});
    }

    @Test public void shareKeepsItsAccessibleNameWhenTheLikeCountLeavesRoomOnlyForAnIcon() {
        MobileWatchActionStrip strip = watchActions();
        strip.findViewById(R.id.action_thumbs_up).setLayoutParams(new LinearLayout.LayoutParams(101, 48));
        Button button = strip.findViewById(R.id.action_share);
        for (int width : new int[]{230, 480, 230}) {
            layoutStrip(strip, width);
            assertEquals("Share", button.getContentDescription().toString());
            assertTrue(button.getRight() <= width - strip.getPaddingLeft() - strip.getPaddingRight());
            if (width == 230) {
                assertEquals("", button.getText().toString());
                assertNotNull(button.getCompoundDrawablesRelative()[0]);
                assertEquals(48, button.getPaddingStart() + button.getPaddingEnd()
                        + button.getCompoundDrawablesRelative()[0].getBounds().width());
                assertEquals(48, button.getLayoutParams().width);
            } else {
                assertEquals("Share", button.getText().toString());
                assertEquals(12, button.getPaddingStart());
                assertEquals(12, button.getPaddingEnd());
                assertNotNull(button.getCompoundDrawablesRelative()[0]);
            }
        }
    }

    @Test public void rtlReactionsStayInViewWhenCountsArriveUntilTheViewerScrollsAway() {
        MobileWatchActionStrip strip = watchActions();
        strip.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        View like = strip.findViewById(R.id.action_thumbs_up);
        like.setLayoutParams(new LinearLayout.LayoutParams(100, 48));
        layoutStrip(strip, 240);
        assertEquals(View.LAYOUT_DIRECTION_RTL, strip.getLayoutDirection());
        // Android 9 sets its initial RTL offset directly. Robolectric 4.6 only
        // tracks subsequent scrollTo calls, so start its shadow at that offset.
        int original = ReflectionHelpers.getField(strip, "mScrollX");
        assertEquals(strip.getChildAt(0).getWidth() + strip.getPaddingLeft() + strip.getPaddingRight() - 240, original);
        Shadows.shadowOf((View) strip).scrollToCoordinates = new android.graphics.Point(original, 0);
        like.setLayoutParams(new LinearLayout.LayoutParams(165, 48));
        layoutStrip(strip, 240);
        assertEquals(original + 65, strip.getScrollX());
        strip.scrollTo(42, 0);
        like.setLayoutParams(new LinearLayout.LayoutParams(175, 48));
        layoutStrip(strip, 240);
        assertEquals(42, strip.getScrollX());
    }

    private void layoutStrip(MobileWatchActionStrip strip, int width) {
        strip.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(60, View.MeasureSpec.EXACTLY));
        strip.layout(0, 0, width, 60);
    }

    @Test public void videoMetadataOmitsTheChannelWithoutStrippingDirectionMarksFromOtherText() {
        Video video = Video.from("first");
        video.author = "Blender";
        video.secondTitle = "\u200f\u202aBlender\u202c\u200f • \u200f23M views · 12 years ago";
        assertEquals("\u200f23M views · 12 years ago", MobilePlaybackFragment.videoMetadata(video));
        video.secondTitle = null;
        assertEquals("", MobilePlaybackFragment.videoMetadata(video));
    }

    @Test public void copyAndAndroidSharesheetUseTheSameLinkAndOmitAnUnselectedStartTime() {
        org.robolectric.android.controller.ActivityController<FragmentActivity> host =
                Robolectric.buildActivity(FragmentActivity.class).setup();
        FragmentActivity activity = host.get();
        activity.setTheme(R.style.MobileTheme);
        VideoShare data = new VideoShare("first", 90, R.string.share_link);
        List<OptionItem> options = Collections.singletonList(data.option(activity, null));
        int[] closes = {0};
        MobileShareView view = new MobileShareView(activity, options, false, () -> closes[0]++);
        activity.setContentView(view);
        ClipboardManager clipboard = activity.getSystemService(ClipboardManager.class);
        findAction(view, "Copy link").performClick();
        assertEquals("https://youtu.be/first", clipboard.getPrimaryClip().getItemAt(0).getText().toString());
        assertEquals(1, closes[0]);
        view.findViewById(R.id.mobile_share_time).performClick();
        findAction(view, "Share").performClick();
        Intent chooser = Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
        Intent send = chooser.getParcelableExtra(Intent.EXTRA_INTENT);
        assertEquals(Intent.ACTION_SEND, send.getAction());
        assertEquals("text/plain", send.getType());
        assertEquals("https://youtu.be/first?t=90", send.getStringExtra(Intent.EXTRA_TEXT));
        findAction(view, "Copy link").performClick();
        assertEquals(send.getStringExtra(Intent.EXTRA_TEXT), clipboard.getPrimaryClip().getItemAt(0).getText());
        assertEquals(2, closes[0]);
        VideoShare beginning = new VideoShare("first", -1, R.string.share_link);
        MobileShareView noTime = new MobileShareView(activity,
                Collections.singletonList(beginning.option(activity, null)), true, () -> {});
        assertEquals(View.GONE, noTime.findViewById(R.id.mobile_share_time).getVisibility());
        assertEquals("https://youtu.be/first", beginning.url().toString());
        host.destroy();
    }

    @Test public void playbackSubmenusStayInTheSheetAndBackReturnsToTheMainChoices() {
        TestPlayer player = new TestPlayer();
        org.robolectric.android.controller.ActivityController<FragmentActivity> host = host(player);
        org.robolectric.android.controller.ActivityController<MobileDialogActivity> dialog =
                Robolectric.buildActivity(MobileDialogActivity.class).create();
        MobileDialogActivity sheet = dialog.get();
        ReflectionHelpers.callInstanceMethod(player, "playbackOptions");
        assertEquals(R.id.mobile_playback_actions, sheet.getViewId());
        assertEquals("More options", ((TextView) sheet.findViewById(R.id.mobile_sheet_heading)).getText().toString());
        LinearLayout choices = ReflectionHelpers.getField(sheet, "body");
        assertTrue(choices.getChildCount() <= 9);
        assertEquals("Playback speed", ((Button) choices.getChildAt(0)).getText().toString());
        Button advanced = (Button) choices.getChildAt(choices.getChildCount() - 1);
        assertNotNull(advanced.getCompoundDrawablesRelative()[2]);
        advanced.performClick();
        assertTrue(sheet.canGoBack());
        assertEquals("Advanced controls", ((TextView) sheet.findViewById(R.id.mobile_sheet_heading)).getText().toString());
        sheet.onBackPressed();
        assertEquals("More options", ((TextView) sheet.findViewById(R.id.mobile_sheet_heading)).getText().toString());
        int[] clicks = {0};
        sheet.show(Collections.singletonList(OptionCategory.radioList("Video speed",
                Collections.singletonList(UiOptionItem.from("1.25", option -> clicks[0]++)))),
                "Video speed", false, false, false, 0);
        assertTrue(sheet.isOverlay());
        assertTrue(sheet.canGoBack());
        assertEquals(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, sheet.getWindow().getAttributes().gravity);
        LinearLayout body = ReflectionHelpers.getField(sheet, "body");
        assertEquals(1, body.getChildCount());
        ((RadioGroup) body.getChildAt(0)).getChildAt(0).performClick();
        assertEquals(1, clicks[0]);
        sheet.onBackPressed();
        assertEquals(R.id.mobile_playback_actions, sheet.getViewId());
        sheet.finish();
        dialog.destroy();
        host.destroy();
    }

    @Test public void descriptionUsesPlayerSheetAndOtherLongTextRemainsModal() {
        TestPlayer player = new TestPlayer();
        org.robolectric.android.controller.ActivityController<FragmentActivity> host = host(player);
        player.setVideo(Video.from("first"));
        com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter.instance(host.get()).setView(player);
        org.robolectric.android.controller.ActivityController<MobileDialogActivity> dialog =
                Robolectric.buildActivity(MobileDialogActivity.class).create();
        MobileDialogActivity sheet = dialog.get();
        player.getVideo().title = "Video title";
        String content = "Description https://example.com at 1:23";
        OptionCategory description = OptionCategory.longText("Video title",
                UiOptionItem.from(content, null, false, player.getVideo()));
        sheet.show(Collections.singletonList(description), "Video title", false, false, false, 1);
        TextView text = sheet.findViewById(R.id.mobile_description_text);
        assertEquals(content, text.getText().toString());
        assertTrue(text.isTextSelectable());
        assertEquals(2, text.getUrls().length);
        player.videoBottom = 268;
        MobileDialogActivity.updateCommentsLayout(sheet);
        assertEquals(532, sheet.getWindow().getAttributes().height);
        assertTrue(sheet.isOverlay());
        assertTrue(sheet.isTransparent());
        RuntimeEnvironment.setQualifiers("w800dp-h360dp-land-mdpi");
        sheet.onConfigurationChanged(sheet.getResources().getConfiguration());
        assertTrue(player.panelWidth > 0);
        ScrollView scroll = ReflectionHelpers.getField(sheet, "scroller");
        sheet.show(Collections.singletonList(OptionCategory.longText("Unrelated text", UiOptionItem.from(content))),
                "Unrelated text", false, false, false, 2);
        assertEquals(0, player.panelWidth);
        assertEquals(WindowManager.LayoutParams.MATCH_PARENT, sheet.getWindow().getAttributes().height);
        assertFalse(sheet.isOverlay());
        sheet.onBackPressed();
        assertTrue(sheet.isOverlay());
        assertTrue(player.panelWidth > 0);
        MobileDialogActivity.dismissComments(sheet);
        assertTrue(sheet.isFinishing());
        assertEquals(0, player.panelWidth);
        dialog.destroy();
        host.destroy();
    }

    @Test
    @Config(qualifiers = "ar-rEG-ldrtl-w800dp-h360dp-land-mdpi")
    public void fullscreenReadingPanelsStayOppositeTheVideoInRtl() {
        TestPlayer player = new TestPlayer();
        org.robolectric.android.controller.ActivityController<FragmentActivity> host = host(player);
        Video video = Video.from("first");
        player.setVideo(video);
        org.robolectric.android.controller.ActivityController<MobileDialogActivity> dialog =
                Robolectric.buildActivity(MobileDialogActivity.class).create();
        MobileDialogActivity sheet = dialog.get();
        assertEquals(View.LAYOUT_DIRECTION_RTL, sheet.getResources().getConfiguration().getLayoutDirection());
        OptionCategory comments = OptionCategory.from(1, OptionCategory.TYPE_COMMENTS,
                "Comments", Collections.emptyList());
        OptionCategory description = OptionCategory.longText("Video title", UiOptionItem.from("Details", null, false, video));
        for (OptionCategory category : Arrays.asList(comments, description)) {
            sheet.show(Collections.singletonList(category), "Video title", false, false, false, 1);
            WindowManager.LayoutParams window = sheet.getWindow().getAttributes();
            assertEquals(Gravity.TOP | Gravity.LEFT, window.gravity);
            assertEquals(window.width, player.panelWidth);
            assertTrue(player.panelWidth > 0 && player.panelWidth <= 400);
        }
        sheet.finish();
        assertEquals(0, player.panelWidth);
        dialog.destroy();
        host.destroy();
    }

    @Test public void commentsPreserveScrollAndResizePlayerAcrossFullscreenThenCloseOnVideoChange() {
        TestPlayer player = new TestPlayer();
        org.robolectric.android.controller.ActivityController<FragmentActivity> host = host(player);
        player.setVideo(Video.from("first"));
        org.robolectric.android.controller.ActivityController<MobileDialogActivity> dialog =
                Robolectric.buildActivity(MobileDialogActivity.class).create();
        MobileDialogActivity sheet = dialog.get();
        OptionCategory comments = OptionCategory.from(1, OptionCategory.TYPE_COMMENTS,
                "Comments", Collections.emptyList());
        sheet.show(Collections.singletonList(comments), "Comments", false, true, true, 1);
        player.videoBottom = 260;
        MobileDialogActivity.updateCommentsLayout(sheet);
        assertEquals(540, sheet.getWindow().getAttributes().height);
        ScrollView scroll = ReflectionHelpers.getField(sheet, "scroller");
        LinearLayout body = ReflectionHelpers.getField(sheet, "body");
        TextView longComment = new TextView(sheet);
        longComment.setMinHeight(2000);
        body.addView(longComment);
        scroll.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY));
        scroll.layout(0, 0, 360, 500);
        scroll.scrollTo(0, 250);
        MotionEvent outside = MotionEvent.obtain(0, 0, MotionEvent.ACTION_OUTSIDE, 0, -100, 0);
        sheet.onTouchEvent(outside);
        outside.recycle();
        assertFalse(sheet.isFinishing());
        assertEquals(250, scroll.getScrollY());
        sheet.onPause();
        assertFalse(sheet.isFinishing());
        RuntimeEnvironment.setQualifiers("w800dp-h360dp-land-mdpi");
        sheet.onConfigurationChanged(sheet.getResources().getConfiguration());
        sheet.onResume();
        assertEquals(sheet.getWindow().getAttributes().width, player.panelWidth);
        assertEquals(250, scroll.getScrollY());
        assertSame(scroll, ReflectionHelpers.getField(sheet, "scroller"));
        RuntimeEnvironment.setQualifiers("w360dp-h800dp-port-mdpi");
        sheet.onConfigurationChanged(sheet.getResources().getConfiguration());
        assertEquals(0, player.panelWidth);
        assertEquals(250, scroll.getScrollY());
        player.setVideo(Video.from("next"));
        assertTrue(sheet.isFinishing());
        assertEquals(0, player.panelWidth);
        dialog.destroy();
        host.destroy();
    }
}
