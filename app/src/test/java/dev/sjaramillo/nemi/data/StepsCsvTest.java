package dev.sjaramillo.nemi.data;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import java.util.List;
import org.junit.Test;

public class StepsCsvTest {
    @Test
    public void givenASingleDigitMonthAndDay_whenNamingAnExport_thenIncludesThePaddedLocalDate() {
        // Given
        var date = LocalDate.of(2026, 2, 3);

        // When
        var filename = StepsCsv.fileName(date);

        // Then
        assertEquals("Nemi_2026-02-03.csv", filename);
    }

    @Test
    public void
            givenUnsupportedEpochDays_whenImporting_thenIgnoresThemAndKeepsValidBoundaryDates() {
        // Given
        var lastDay = LocalDate.MAX.toEpochDay();
        var csv =
                "1,100\n0,200\n"
                        + lastDay
                        + ",300\n"
                        + (lastDay + 1)
                        + ",400\n1795392000000,1234\n";

        // When
        var imported = StepsCsv.decode(csv);

        // Then
        assertEquals(
                List.of(new DailySteps(1, 100, true), new DailySteps(lastDay, 300, true)),
                imported.dailySteps());
        assertEquals(3, imported.ignoredRows());
    }

    @Test
    public void
            givenUnsortedTotalsFromBothSources_whenExporting_thenWritesDailyRowsInAscendingDayOrder() {
        // Given
        var totals = List.of(new DailySteps(20, 200, true), new DailySteps(10, 100, false));

        // When
        var exported = StepsCsv.encode(totals);

        // Then
        assertEquals(
                "period,start,end,steps\nday,1970-01-11,,100\nday,1970-01-21,,200\n", exported);
    }

    @Test
    public void givenValidAndInvalidCSVRows_whenImporting_thenMarksValidRowsAsBackupTotals() {
        // Given
        var csv = "20,50\n20,200\ninvalid\n10,-1\n30,300\n";

        // When
        var imported = StepsCsv.decode(csv);

        // Then
        assertEquals(
                List.of(new DailySteps(20, 200, true), new DailySteps(30, 300, true)),
                imported.dailySteps());
        assertEquals(2, imported.ignoredRows());
    }

    @Test
    public void givenNoTotals_whenExporting_thenWritesOnlyTheHeader() {
        // Given
        List<DailySteps> totals = List.of();

        // When
        var csv = StepsCsv.encode(totals);

        // Then
        assertEquals("period,start,end,steps\n", csv);
    }

    @Test
    public void givenTimezoneChange_whenRestoringExport_thenPreservesCalendarDate() {
        // Given
        long day = LocalDate.of(2026, 12, 5).toEpochDay();
        var originalZone = java.util.TimeZone.getDefault();
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Los_Angeles"));
            var csv = StepsCsv.encode(List.of(new DailySteps(day, 3200, false)));

            // When
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Tokyo"));
            var restored = StepsCsv.decode(csv);

            // Then
            assertEquals("period,start,end,steps\nday,2026-12-05,,3200\n", csv);
            assertEquals(
                    new StepsCsv.Import(List.of(new DailySteps(day, 3200, true)), List.of(), 0),
                    restored);
        } finally {
            java.util.TimeZone.setDefault(originalZone);
        }
    }

    @Test
    public void givenMixedPeriods_whenRestoring_thenKeepsLastValidDailyTotalAndCountsSkippedRows() {
        // Given
        var csv =
                """
                period,start,end,steps
                day,2026-12-05,,100
                hour,2026-12-05T23:30:00-08:00,2026-12-06T00:30:00-08:00,500
                day,2026-12-05,,3200
                day,2026-02-30,,100
                day,2026-12-05,unexpected,400
                day,2026-12-05,,-1
                """;

        // When
        var restored = StepsCsv.decode(csv);

        // Then
        var expected = new DailySteps(LocalDate.of(2026, 12, 5).toEpochDay(), 3200, true);
        assertEquals(List.of(expected), restored.dailySteps());
        assertEquals(1, restored.hours().size());
        assertEquals(3, restored.ignoredRows());
    }

    @Test
    public void givenOnlyHourlyDetail_whenRestoring_thenRestoresHourWithoutCreatingDailyTotal() {
        // Given
        var csv = "period,start,end,steps\nhour,2026-12-05T09:00Z,2026-12-05T10:00Z,100\n";

        // When
        var restored = StepsCsv.decode(csv);

        // Then
        assertEquals(List.of(), restored.dailySteps());
        assertEquals(100, restored.hours().get(0).steps());
        assertEquals(0, restored.ignoredRows());
    }

    @Test
    public void
            givenRepeatedClockHours_whenRoundTripping_thenPreservesInstantsOffsetsAndRecordedZero() {
        // Given
        String csv =
                """
                period,start,end,steps
                day,2026-11-01,,3200
                hour,2026-11-01T01:00:00-07:00,2026-11-01T01:00:00-08:00,700
                hour,2026-11-01T01:00:00-08:00,2026-11-01T02:00:00-08:00,0
                """;

        // When
        var imported = StepsCsv.decode(csv + "hour,2026-11-01T09:00Z,2026-11-01T10:00Z,-1\n");
        var exported =
                StepsCsv.encode(
                        new StepsRepository.History(imported.dailySteps(), imported.hours()));

        // Then
        assertEquals(csv, exported);
        assertEquals(1, imported.ignoredRows());
    }
}
