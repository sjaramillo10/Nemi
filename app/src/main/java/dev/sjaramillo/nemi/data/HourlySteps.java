package dev.sjaramillo.nemi.data;

import java.time.OffsetDateTime;

public record HourlySteps(
        OffsetDateTime start, OffsetDateTime end, long steps, boolean fromBackup) {
    public long day() {
        return start.toLocalDate().toEpochDay();
    }
}
