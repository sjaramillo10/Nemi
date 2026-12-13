package dev.sjaramillo.nemi.ui;

import java.time.LocalDate;

/** The target and last presented fill for one calendar date. */
final class TodayProgress {
    static final int LEAD_IN_MS = 150;

    private LocalDate date;
    private float target;
    private float displayed;
    private boolean needsLeadIn;
    private long startAt = -1;

    TodayProgress(LocalDate savedDate, float savedProgress) {
        date = savedDate;
        displayed = savedProgress;
        target = savedProgress;
        needsLeadIn = savedProgress == 0;
    }

    boolean update(LocalDate nextDate, float progress) {
        boolean newDate = !nextDate.equals(date);
        if (newDate) {
            date = nextDate;
            displayed = 0;
            pause(true);
        }
        boolean changed = newDate || progress != target;
        target = progress;
        return changed;
    }

    void pause(boolean leadInOnReturn) {
        needsLeadIn |= leadInOnReturn;
        startAt = -1;
    }

    long delay(long now) {
        if (!needsLeadIn || displayed == target) {
            return 0;
        }
        if (startAt == -1) {
            startAt = now + LEAD_IN_MS;
        }
        return Math.max(0, startAt - now);
    }

    void present(float progress) {
        if (displayed != progress) {
            displayed = progress;
            needsLeadIn = false;
            startAt = -1;
        }
    }

    LocalDate date() {
        return date;
    }

    float displayed() {
        return displayed;
    }

    float target() {
        return target;
    }
}
