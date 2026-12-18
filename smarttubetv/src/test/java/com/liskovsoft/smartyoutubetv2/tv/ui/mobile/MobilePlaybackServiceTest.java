package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowPowerManager;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class MobilePlaybackServiceTest {
    public static class BackgroundService extends MobilePlaybackService {
        @Override public ComponentName startForegroundService(Intent intent) {
            throw new IllegalStateException("Foreground service start rejected");
        }
    }

    @Test public void rejectedLateServiceStartDoesNotCrashPlayback() {
        ServiceController<BackgroundService> controller = Robolectric.buildService(BackgroundService.class).create();
        try {
            controller.get().updateProtection(true, null);
            assertFalse(ShadowPowerManager.getLatestWakeLock().isHeld());
            assertNull(shadowOf(controller.get()).getLastForegroundNotification());
        } finally {
            controller.destroy();
        }
    }

    @Test public void staleCommandDoesNotStartEmptyEngine() {
        ServiceController<MobilePlaybackService> controller = Robolectric.buildService(MobilePlaybackService.class).create();
        try {
            assertEquals(Service.START_NOT_STICKY,
                    controller.get().onStartCommand(new Intent().setAction("play"), 0, 1));
            assertFalse(MobilePlaybackService.hasSession());
            assertFalse(ShadowPowerManager.getLatestWakeLock().isHeld());
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void playbackProtectionSurvivesScreenOffAndReleasesOnStop() {
        ServiceController<MobilePlaybackService> controller =
                Robolectric.buildService(MobilePlaybackService.class).create();
        MobilePlaybackService service = controller.get();
        try {
            service.updateProtection(true, null);
            PowerManager.WakeLock lock = ShadowPowerManager.getLatestWakeLock();
            assertTrue(lock.isHeld());
            assertNotNull(shadowOf(service).getLastForegroundNotification());
            PowerManager power = RuntimeEnvironment.getApplication()
                    .getSystemService(PowerManager.class);
            shadowOf(power).setIsInteractive(false);
            assertTrue(lock.isHeld());
            service.updateProtection(false, null);
            assertFalse(lock.isHeld());
            service.updateProtection(true, null);
            assertTrue(lock.isHeld());
            service.stopPlayback();
            assertFalse(lock.isHeld());
        } finally {
            controller.destroy();
            shadowOf(RuntimeEnvironment.getApplication().getSystemService(PowerManager.class))
                    .setIsInteractive(true);
        }
    }
}
