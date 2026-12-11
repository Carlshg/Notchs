package io.github.carlshg.notchs;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.widget.EditText;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PhoneTest {
    private static final long WAIT = 10_000;
    private static final String PKG = "io.github.carlshg.notchs";
    private UiDevice device;
    private Context context;
    private Notchs app;

    @Before public void setup() throws Exception {
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        app = (Notchs) context.getApplicationContext();
        device.wakeUp();
        device.executeShellCommand("wm dismiss-keyguard");
        device.setOrientationNatural();
        device.executeShellCommand("appops set " + PKG + " SYSTEM_ALERT_WINDOW allow");
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            app.setting(Notchs.ENABLED,false);
            context.stopService(new Intent(context,OverlayService.class));
            app.resetTimer(25);
        });
        launch();
    }
    private void launch() {
        Intent launch = new Intent(context,MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context.startActivity(launch);
        get(By.text("Live preview"));
    }
    @After public void cleanUp() throws Exception {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            app.setting(Notchs.ENABLED,false);
            context.stopService(new Intent(context,OverlayService.class));
            app.resetTimer(25);
        });
        device.unfreezeRotation();
    }
    private UiObject2 get(BySelector selector) {
        UiObject2 found = device.wait(Until.findObject(selector),WAIT);
        assertNotNull("Missing " + selector,found);
        return found;
    }
    private void tap(BySelector selector) { get(selector).click(); }

    @Test public void timerAndChecklistWorkOnTheLauncher() throws Exception {
        tap(By.text("Focus"));
        tap(By.text("15 min"));
        tap(By.text("Start focus"));
        tap(By.text("Pause timer"));
        get(By.text("Resume timer"));
        tap(By.text("Day"));
        tap(By.text("Add a task"));
        get(By.clazz(EditText.class)).setText("Pack headphones");
        tap(By.desc("Save task"));
        tap(By.text("Done"));
        get(By.text("Pack headphones"));
        tap(By.text("Enable notch"));
        device.pressHome();

        UiObject2 pill = get(By.descStartsWith("Open notch,"));
        Rect hit = pill.getVisibleBounds();
        int y = hit.bottom - Math.round(18 * context.getResources().getDisplayMetrics().density);
        device.click(hit.centerX(),y);
        get(By.text("Paused")); // The current focus session takes priority in the compact notch.
        tap(By.text("Resume timer"));
        get(By.text("Pause timer"));
        tap(By.text("Day"));
        tap(By.desc("Incomplete, Pack headphones"));
        get(By.desc("Completed, Pack headphones"));
        device.click(4,device.getDisplayHeight()/2);
        get(By.descStartsWith("Open notch,"));
        device.setOrientationLeft();
        assertTrue("Overlay should hide in landscape",device.wait(Until.gone(By.descStartsWith("Open notch,")),WAIT));
        device.setOrientationNatural();
        get(By.descStartsWith("Open notch,"));
    }

    @Test public void controlsReachAnActiveAndroidMediaSession() throws Exception {
        device.executeShellCommand("cmd notification allow_listener " + PKG + "/.MediaAccess");
        CountDownLatch paused = new CountDownLatch(1);
        MediaSession session = new MediaSession(context,"Notchs phone test");
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                session.setCallback(new MediaSession.Callback() {
                    @Override public void onPause() { paused.countDown(); }
                });
                session.setMetadata(new MediaMetadata.Builder()
                        .putString(MediaMetadata.METADATA_KEY_TITLE,"Soundcheck")
                        .putString(MediaMetadata.METADATA_KEY_ARTIST,"Notchs test player").build());
                session.setPlaybackState(new PlaybackState.Builder()
                        .setActions(PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY)
                        .setState(PlaybackState.STATE_PLAYING,0,1).build());
                session.setActive(true);
            });
            tap(By.text("Music"));
            get(By.text("Soundcheck"));
            get(By.text("Notchs test player"));
            tap(By.desc("Pause"));
            assertTrue("Session received the transport command",paused.await(5,TimeUnit.SECONDS));
        } finally {
            session.release();
            device.executeShellCommand("cmd notification disallow_listener " + PKG + "/.MediaAccess");
        }
    }
}
