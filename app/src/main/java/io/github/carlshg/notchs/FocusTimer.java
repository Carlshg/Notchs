package io.github.carlshg.notchs;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** All deadlines use elapsed realtime, which includes time spent in deep sleep. */
final class FocusTimer {
    static final int READY = 0, RUNNING = 1, PAUSED = 2, FINISHED = 3;
    final int phase;
    final int minutes;
    final long value; // Deadline when running, remaining milliseconds when paused.

    FocusTimer(int phase, int minutes, long value) {
        this.phase = phase;
        this.minutes = minutes;
        this.value = value;
    }

    static FocusTimer ready(int minutes) {
        return new FocusTimer(READY, minutes, 0);
    }

    long duration() {
        return TimeUnit.MINUTES.toMillis(minutes);
    }

    long remaining(long now) {
        if (phase == RUNNING) return Math.max(0, Math.min(duration(), value - now));
        if (phase == PAUSED) return value;
        return phase == FINISHED ? 0 : duration();
    }

    FocusTimer toggle(long now) {
        if (phase == RUNNING) {
            long left = remaining(now);
            return new FocusTimer(left == 0 ? FINISHED : PAUSED, minutes, left);
        }
        long left = phase == PAUSED ? value : duration();
        return new FocusTimer(RUNNING, minutes, now + left);
    }

    FocusTimer afterBootChange() {
        return phase == RUNNING ? ready(minutes) : this;
    }

    static String label(long millis) {
        long seconds = (Math.max(0, millis) + 999) / 1000;
        return String.format(Locale.getDefault(), "%d:%02d", seconds / 60, seconds % 60);
    }
}
