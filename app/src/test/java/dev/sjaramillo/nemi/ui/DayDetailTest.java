package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.*;

import dev.sjaramillo.nemi.data.HourlySteps;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.junit.Test;

public class DayDetailTest {
    @Test
    public void
            givenUsAndUkLocales_whenFormattingTheDateSelector_thenDateOrderIsLocalAndWeekdayIsOmitted() {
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
    public void givenOnlySomeHoursAreRecorded_whenShowingTheHourlyTotal_thenAddsOnlyThoseHours() {
        // Given
        var start = OffsetDateTime.parse("2026-11-01T01:00:00-07:00");
        var first = new HourlySteps(start, start.plusHours(1), 1200, true);
        var later = new HourlySteps(start.plusHours(6), start.plusHours(7), 300, true);
        var detail = new DayDetail(List.of(first, later));

        // When
        var total = detail.hourlyTotal();

        // Then
        assertEquals(BigInteger.valueOf(1500), total);
    }

    @Test
    public void
            givenAbsentHoursAndRecordedZero_whenShowingTheHourlyTotal_thenDistinguishesZeroFromMissing() {
        // Given
        var start = OffsetDateTime.parse("2026-11-01T01:00:00-07:00");
        var hour = new HourlySteps(start, start.plusHours(1), 0, true);
        var missing = new DayDetail(List.of());
        var zero = new DayDetail(List.of(hour));

        // When
        var missingTotal = missing.hourlyTotal();
        var zeroTotal = zero.hourlyTotal();

        // Then
        assertNull(missingTotal);
        assertEquals(BigInteger.ZERO, zeroTotal);
        assertEquals(24, zero.rows().size());
        assertNull(zero.rows().get(0).interval());
        assertEquals(0, zero.rows().get(1).interval().steps());
    }

    @Test
    public void givenRepeatedHour_whenBuildingChart_thenKeepsBothOffsetsInInstantOrder() {
        // Given
        var first = OffsetDateTime.parse("2026-11-01T01:00:00-07:00");
        var second = OffsetDateTime.parse("2026-11-01T01:00:00-08:00");
        var intervals =
                List.of(
                        new HourlySteps(first, second, 700, true),
                        new HourlySteps(second, second.plusHours(1), 500, true));

        // When
        var detail = new DayDetail(intervals);
        var rows = detail.rows();

        // Then
        assertEquals(25, rows.size());
        assertEquals(intervals.get(0), rows.get(1).interval());
        assertEquals(intervals.get(1), rows.get(2).interval());
        assertEquals(2, rows.get(3).hour());
        assertEquals(BigInteger.valueOf(1200), detail.hourlyTotal());
    }

    @Test
    public void
            givenRepeatedAndCrossMidnightHours_whenFormattingSpokenTime_thenIncludesOffsetAndEndDate() {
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
