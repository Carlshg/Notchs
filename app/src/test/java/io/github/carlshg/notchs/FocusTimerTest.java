package io.github.carlshg.notchs;

import org.junit.Test;
import static org.junit.Assert.*;

public class FocusTimerTest {
    @Test public void pauseAndResumePreserveOnlyTheRemainingTime() {
        FocusTimer ready = FocusTimer.ready(25);
        FocusTimer running = ready.toggle(100_000);
        FocusTimer paused = running.toggle(130_000);
        assertEquals(FocusTimer.PAUSED,paused.phase);
        assertEquals(1_470_000,paused.remaining(300_000));
        FocusTimer resumed = paused.toggle(300_000);
        assertEquals(1_470_000,resumed.remaining(300_000));
        assertEquals(0,resumed.remaining(1_900_000));
        assertEquals(FocusTimer.FINISHED,resumed.toggle(1_900_000).phase);
    }

    @Test public void aNewBootDiscardsAnOldElapsedRealtimeDeadline() {
        FocusTimer running = FocusTimer.ready(15).toggle(50_000);
        assertEquals(FocusTimer.READY,running.afterBootChange().phase);
        assertEquals(15,running.afterBootChange().minutes);
        FocusTimer paused = running.toggle(60_000);
        assertSame(paused,paused.afterBootChange());
    }

    @Test public void displayRoundsUpAndRestartsAFinishedSession() {
        assertEquals("1:00",FocusTimer.label(59_001));
        assertEquals("0:01",FocusTimer.label(1));
        assertEquals("0:00",FocusTimer.label(-1));
        FocusTimer done = new FocusTimer(FocusTimer.FINISHED,45,0);
        assertEquals(2_700_000,done.toggle(1234).remaining(1234));
    }
}
