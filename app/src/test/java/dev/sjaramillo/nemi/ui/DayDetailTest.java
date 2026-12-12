package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.*;
import dev.sjaramillo.nemi.data.DailySteps;
import dev.sjaramillo.nemi.data.HourlySteps;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.junit.Test;

public class DayDetailTest {
    @Test
    public void givenPartialAndCompleteDays_whenOpeningDetails_thenKeepsIndependentDailyTotal() {
        // Given
        var start = OffsetDateTime.parse("2026-11-01T01:00:00-07:00");
        var hour = new HourlySteps(start, start.plusHours(1), 1200, true);
        var date = start.toLocalDate();
        var day = new WeekDay(date, new DailySteps(date.toEpochDay(), 3200, true));
        var complete = new WeekDay(date, new DailySteps(date.toEpochDay(), 1200, true));

        // When
        var partial = new DayDetail(day, List.of(hour)).message(Locale.US);
        var full = new DayDetail(complete, List.of(hour)).message(Locale.US);

        // Then
        assertTrue(partial.contains("3,200 steps"));
        assertTrue(partial.contains("1,200 steps have hourly detail. The daily total is saved separately, and some hourly detail may be missing."));
        assertFalse(full.contains("missing"));
    }

    @Test
    public void givenAbsentDailyOrHourlyRows_whenOpeningDetails_thenDistinguishesZeroFromMissing() {
        // Given
        var start = OffsetDateTime.parse("2026-11-01T01:00:00-07:00");
        var empty = new WeekDay(start.toLocalDate(), null);
        var zero = new WeekDay(start.toLocalDate(), new DailySteps(start.toLocalDate().toEpochDay(), 0, false));
        var hour = new HourlySteps(start, start.plusHours(1), 0, true);

        // When
        var missing = new DayDetail(empty, List.of()).message(Locale.US);
        var daily = new DayDetail(zero, List.of()).message(Locale.US);
        var hourly = new DayDetail(empty, List.of(hour)).message(Locale.US);

        // Then
        assertTrue(missing.contains("No step data is available for this day."));
        assertTrue(daily.contains("0 steps\n\nNo hourly breakdown is available for this day."));
        assertTrue(hourly.contains("The daily total is unavailable."));
        assertTrue(hourly.contains("0 steps"));
    }
}
