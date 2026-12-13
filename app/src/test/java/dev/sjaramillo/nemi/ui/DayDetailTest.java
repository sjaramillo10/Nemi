package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.*;
import dev.sjaramillo.nemi.data.DailySteps;
import dev.sjaramillo.nemi.data.HourlySteps;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.junit.Test;

public class DayDetailTest {
    @Test
    public void givenUsAndUkLocales_whenFormattingTheDateSelector_thenDateOrderIsLocalAndWeekdayIsOmitted() {
        // Given
        var date = LocalDate.of(2026, 12, 13);

        // When
        var us = DailyStepsScreen.dateLabel(date, Locale.US);
        var uk = DailyStepsScreen.dateLabel(date, Locale.UK);

        // Then
        assertEquals("December 13, 2026", us);
        assertEquals("13 December 2026", uk);
    }

    @Test
    public void givenPartialAndCompleteDays_whenOpeningDetails_thenKeepsIndependentDailyTotal() {
        // Given
        var start = OffsetDateTime.parse("2026-11-01T01:00:00-07:00");
        var hour = new HourlySteps(start, start.plusHours(1), 1200, true);
        var date = start.toLocalDate();
        var day = new WeekDay(date, new DailySteps(date.toEpochDay(), 3200, true));
        var complete = new WeekDay(date, new DailySteps(date.toEpochDay(), 1200, true));

        // When
        var partial = new DayDetail(day, List.of(hour));
        var full = new DayDetail(complete, List.of(hour));

        // Then
        assertEquals("3,200 steps", partial.total(Locale.US));
        assertTrue(partial.coverage(Locale.US).contains("1,200 steps have hourly detail. The daily total is saved separately, and some hourly detail may be missing."));
        assertFalse(full.coverage(Locale.US).contains("missing"));
    }

    @Test
    public void givenAbsentDailyOrHourlyRows_whenOpeningDetails_thenDistinguishesZeroFromMissing() {
        // Given
        var start = OffsetDateTime.parse("2026-11-01T01:00:00-07:00");
        var empty = new WeekDay(start.toLocalDate(), null);
        var zero = new WeekDay(start.toLocalDate(), new DailySteps(start.toLocalDate().toEpochDay(), 0, false));
        var hour = new HourlySteps(start, start.plusHours(1), 0, true);

        // When
        var missing = new DayDetail(empty, List.of());
        var daily = new DayDetail(zero, List.of());
        var hourly = new DayDetail(empty, List.of(hour));

        // Then
        assertEquals("No step data is available for this day.", missing.total(Locale.US));
        assertEquals("0 steps", daily.total(Locale.US));
        assertEquals("No hourly breakdown is available for this day.", daily.coverage(Locale.US));
        assertEquals("The daily total is unavailable.", hourly.total(Locale.US));
        assertEquals(24, hourly.rows().size());
        assertNull(hourly.rows().get(0).interval());
        assertEquals(0, hourly.rows().get(1).interval().steps());
    }
    @Test
    public void givenRepeatedHour_whenBuildingChart_thenKeepsBothOffsetsInInstantOrder() {
        // Given
        var first = OffsetDateTime.parse("2026-11-01T01:00:00-07:00");
        var second = OffsetDateTime.parse("2026-11-01T01:00:00-08:00");
        var intervals = List.of(new HourlySteps(first, second, 700, true),
                new HourlySteps(second, second.plusHours(1), 500, true));

        // When
        var rows = new DayDetail(new WeekDay(first.toLocalDate(), null), intervals).rows();

        // Then
        assertEquals(25, rows.size());
        assertEquals(intervals.get(0), rows.get(1).interval());
        assertEquals(intervals.get(1), rows.get(2).interval());
        assertEquals(2, rows.get(3).hour());
    }
    @Test
    public void givenRepeatedAndCrossMidnightHours_whenFormattingSpokenTime_thenIncludesOffsetAndEndDate() {
        // Given
        var first = OffsetDateTime.parse("2026-11-01T01:00-07:00");
        var second = OffsetDateTime.parse("2026-11-01T01:00-08:00");

        // When
        var before = HourlyChart.spokenTime(first, Locale.US, false, true);
        var after = HourlyChart.spokenTime(second, Locale.US, false, true);
        var nextDay = HourlyChart.spokenTime(second.plusDays(1), Locale.US, true, false);

        // Then
        assertTrue(before.contains("GMT-07:00"));
        assertTrue(after.contains("GMT-08:00"));
        assertTrue(nextDay.contains("Nov 2, 2026"));
    }
}
