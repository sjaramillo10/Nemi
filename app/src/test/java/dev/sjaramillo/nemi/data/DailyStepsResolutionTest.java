package dev.sjaramillo.nemi.data;

import static dev.sjaramillo.nemi.data.DailySteps.LAST_SUPPORTED_EPOCH_DAY;
import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;

public class DailyStepsResolutionTest {
    @Test
    public void
            givenOverlappingSources_whenQueryingARange_thenHealthConnectZeroWinsAndBackupProvenanceIsRetained()
                    throws Exception {
        // Given
        var entries =
                List.of(
                        new Entry(9, 8_000, "BACKUP"),
                        new Entry(10, 900, "BACKUP"),
                        new Entry(10, 0, "HEALTH_CONNECT"),
                        new Entry(11, 500, "HEALTH_CONNECT"),
                        new Entry(11, 1000, "BACKUP"),
                        new Entry(12, 4200, "BACKUP"),
                        new Entry(13, 7_000, "BACKUP"));

        // When
        var resolved =
                read(entries, StepQueries.RESOLVED_DAYS_IN_ORDER, 10, 12).stream()
                        .map(row -> {
                            String[] columns = row.split("\\|");
                            return new DailySteps(
                                    Long.parseLong(columns[0]),
                                    Long.parseLong(columns[1]),
                                    columns[2].equals("1"));
                        })
                        .toList();

        // Then
        assertEquals(
                List.of(
                        new DailySteps(10, 0, false),
                        new DailySteps(11, 500, false),
                        new DailySteps(12, 4200, true)),
                resolved);
        assertEquals(
                "period,start,end,steps\nday,1970-01-11,,0\nday,1970-01-12,,500\nday,1970-01-13,,4200\n",
                StepsCsv.encode(resolved));
    }

    @Test
    public void
            givenDuplicateSourcesAndTiedRecords_whenQueryingHistoryStats_thenUsesResolvedDaysAndEarliestBestDay()
                    throws Exception {
        // Given
        var entries =
                List.of(
                        new Entry(0, 9999, "BACKUP"),
                        new Entry(10, 900, "BACKUP"),
                        new Entry(10, 0, "HEALTH_CONNECT"),
                        new Entry(11, 500, "BACKUP"),
                        new Entry(12, 500, "HEALTH_CONNECT"),
                        new Entry(LAST_SUPPORTED_EPOCH_DAY + 1, 9999, "BACKUP"));

        // When
        var rows = read(entries, StepQueries.RESOLVED_STEP_STATS, 1, LAST_SUPPORTED_EPOCH_DAY);

        // Then
        assertEquals(List.of("1000|11|500|1"), rows);
    }

    @Test
    public void givenEmptyHistory_whenQueryingStats_thenLifetimeIsZeroAndBestDayIsAbsent()
            throws Exception {
        // Given
        List<Entry> entries = List.of();

        // When
        var rows = read(entries, StepQueries.RESOLVED_STEP_STATS, 1, LAST_SUPPORTED_EPOCH_DAY);

        // Then
        assertEquals(List.of("0|NULL|NULL|NULL"), rows);
    }

    @Test
    public void givenVeryLargeCsvTotals_whenQueryingLifetimeSteps_thenPreservesLongArithmetic()
            throws Exception {
        // Given
        var entries =
                List.of(new Entry(10, Long.MAX_VALUE - 1, "BACKUP"), new Entry(11, 3, "BACKUP"));

        // When
        var rows = read(entries, StepQueries.RESOLVED_STEP_STATS, 1, LAST_SUPPORTED_EPOCH_DAY);

        // Then
        assertEquals(List.of((Long.MIN_VALUE + 1) + "|10|" + (Long.MAX_VALUE - 1) + "|1"), rows);
    }

    @Test
    public void givenPopulatedV1_whenMigratingAndCorrectingHours_thenPreservesDailyAndFallbackData()
            throws Exception {
        // Given
        String daily =
                StepQueries.RESOLVED_STEP_STATS.replace(":firstDay", "1").replace(":lastDay", "20");
        String hours =
                StepQueries.RESOLVED_HOURS.replace(":firstDay", "1").replace(":lastDay", "20");
        String seed =
                StepQueries.CREATE_DAILY_STEPS
                        + "; INSERT INTO daily_steps VALUES "
                        + "(10,100,'BACKUP'),(10,0,'HEALTH_CONNECT'),(11,90,'BACKUP');";
        String upgrade = StepQueries.CREATE_HOURLY_STEPS + ";" + StepQueries.INDEX_HOURS + ";";

        // When
        var rows =
                execute(
                        seed
                                + daily
                                + ";"
                                + upgrade
                                + daily
                                + ";"
                                + hours
                                + ";"
                                + "INSERT INTO hourly_steps VALUES (10,100,0,200,0,0,0,50,'BACKUP'),"
                                + "(10,150,0,250,0,0,0,0,'HEALTH_CONNECT'),(10,250,0,350,0,0,0,10,'BACKUP');"
                                + hours
                                + "; BEGIN; DELETE FROM hourly_steps WHERE source='HEALTH_CONNECT'; ROLLBACK;"
                                + hours
                                + "; DELETE FROM hourly_steps WHERE source='HEALTH_CONNECT';"
                                + hours);

        // Then
        assertEquals(
                List.of(
                        "90|11|90|1",
                        "90|11|90|1",
                        "150|0|250|0|0|0|0|0",
                        "250|0|350|0|0|0|10|1",
                        "150|0|250|0|0|0|0|0",
                        "250|0|350|0|0|0|10|1",
                        "100|0|200|0|0|0|50|1",
                        "250|0|350|0|0|0|10|1"),
                rows);
    }

    @Test
    public void givenMixedBackup_whenRestoringTwiceAndRefreshing_thenPreservesResolvedHistory()
            throws Exception {
        // Given
        var file =
                """
                period,start,end,steps
                day,2026-10-30,,7
                hour,2026-10-31T23:00:00-07:00,2026-11-01T00:00:00-07:00,0
                day,2026-11-01,,3200
                hour,2026-11-01T01:00:00-07:00,2026-11-01T01:00:00-08:00,700
                hour,2026-11-01T01:00:00-08:00,2026-11-01T02:00:00-08:00,500
                """;
        var backup = StepsCsv.decode(file);
        var sql =
                new StringBuilder(StepQueries.CREATE_DAILY_STEPS)
                        .append(';')
                        .append(StepQueries.CREATE_HOURLY_STEPS)
                        .append(';')
                        .append(StepQueries.INDEX_HOURS)
                        .append(';');
        var restore = new StringBuilder("BEGIN;");
        for (var day : backup.dailySteps()) {
            restore.append(
                    "INSERT OR REPLACE INTO daily_steps VALUES (%d,%d,'BACKUP');"
                            .formatted(day.day(), day.steps()));
        }
        for (var hour : backup.hours()) restore.append(insert(hour, "BACKUP"));
        restore.append("COMMIT;");
        sql.append(restore).append(restore);
        var days =
                StepQueries.RESOLVED_DAYS_IN_ORDER
                        .replace(":firstDay", "1")
                        .replace(":lastDay", "30000");
        var hours =
                StepQueries.RESOLVED_HOURS.replace(":firstDay", "1").replace(":lastDay", "30000");

        // When
        var resolved = execute(sql + days + ";" + hours + ";");
        var restoredDays =
                resolved.subList(0, 2).stream()
                        .map(row -> {
                            var fields = row.split("\\|");
                            return new DailySteps(
                                    Long.parseLong(fields[0]),
                                    Long.parseLong(fields[1]),
                                    fields[2].equals("1"));
                        })
                        .toList();
        var restoredHours =
                resolved.subList(2, resolved.size()).stream()
                        .map(row -> {
                            var fields = row.split("\\|");
                            return new HourlySteps(
                                    endpoint(fields, 0, 4),
                                    endpoint(fields, 2, 5),
                                    Long.parseLong(fields[6]),
                                    fields[7].equals("1"));
                        })
                        .toList();
        var repeated = backup.hours().get(1);
        var zero = new HourlySteps(repeated.start(), repeated.end(), 0, false);
        var refreshed = execute(sql + insert(zero, "HEALTH_CONNECT") + hours);

        // Then
        assertEquals(backup.dailySteps(), restoredDays);
        assertEquals(backup.hours(), restoredHours);
        assertEquals(
                file, StepsCsv.encode(new StepsRepository.History(restoredDays, restoredHours)));
        assertEquals(3, refreshed.size());
        assertEquals(resolved.get(2), refreshed.get(0));
        assertEquals(resolved.get(3).replace("|700|1", "|0|0"), refreshed.get(1));
        assertEquals(resolved.get(4), refreshed.get(2));
    }

    @Test
    public void
            givenShiftedRefreshMidnight_whenReplacingWithEmptyWindow_thenRetiresOnlyOverlappingLiveBuckets()
                    throws Exception {
        // Given
        var dhaka = java.time.OffsetDateTime.parse("2026-11-11T00:00+06:00");
        var kolkata = java.time.OffsetDateTime.parse("2026-11-11T00:00+05:30");
        var before = new HourlySteps(dhaka.minusHours(1), dhaka, 20, false);
        var across = new HourlySteps(dhaka, dhaka.plusHours(1), 30, false);
        var after =
                new HourlySteps(kolkata.plusDays(30), kolkata.plusDays(30).plusHours(1), 40, false);
        String seed =
                StepQueries.CREATE_HOURLY_STEPS
                        + ";"
                        + insert(before, "HEALTH_CONNECT")
                        + insert(across, "HEALTH_CONNECT")
                        + insert(across, "BACKUP")
                        + insert(after, "HEALTH_CONNECT");
        String delete =
                "DELETE FROM hourly_steps WHERE "
                        + StepQueries.LIVE_HOURS_IN_WINDOW
                                .replaceFirst("\\?", Long.toString(kolkata.toEpochSecond()))
                                .replace("?", Long.toString(kolkata.plusDays(30).toEpochSecond()))
                        + ";";

        // When
        var rows = execute(seed + delete + "SELECT steps,source FROM hourly_steps ORDER BY steps");

        var replacement = new HourlySteps(kolkata, kolkata.plusHours(1), 0, false);
        var resolved =
                execute(
                        seed
                                + delete
                                + insert(replacement, "HEALTH_CONNECT")
                                + StepQueries.RESOLVED_HOURS
                                        .replace(":firstDay", "1")
                                        .replace(":lastDay", "30000"));

        // Then
        assertEquals(3, resolved.size());
        assertEquals(List.of("20|HEALTH_CONNECT", "30|BACKUP", "40|HEALTH_CONNECT"), rows);
    }

    @Test
    public void
            givenConflictingBackups_whenRestoringInFileOrder_thenKeepsFirstGridAndLastExactDuplicate()
                    throws Exception {
        // Given
        var file =
                """
                hour,2026-11-02T00:30Z,2026-11-02T01:30Z,100
                hour,2026-11-01T23:45Z,2026-11-02T00:45Z,200
                hour,2026-11-02T01:30Z,2026-11-02T02:30Z,0
                hour,2026-11-01T23:30-01:00,2026-11-02T00:30-01:00,500
                """;
        var restore = new StringBuilder();
        for (var hour : StepsCsv.decode(file).hours()) {
            restore.append(
                            StepQueries.IMPORT_HOUR
                                    .replace("?1", Long.toString(hour.day()))
                                    .replace("?2", Long.toString(hour.start().toEpochSecond()))
                                    .replace("?3", "0")
                                    .replace("?4", Long.toString(hour.end().toEpochSecond()))
                                    .replace("?5", "0")
                                    .replace(
                                            "?6",
                                            Integer.toString(
                                                    hour.start().getOffset().getTotalSeconds()))
                                    .replace(
                                            "?7",
                                            Integer.toString(
                                                    hour.end().getOffset().getTotalSeconds()))
                                    .replace("?8", Long.toString(hour.steps()))
                                    .replace("?9", "'BACKUP'"))
                    .append(";SELECT changes();");
        }

        // When
        var rows =
                execute(
                        StepQueries.CREATE_HOURLY_STEPS
                                + ";"
                                + restore
                                + restore
                                + "SELECT steps,start_offset FROM hourly_steps ORDER BY start_sec;");

        // Then
        assertEquals(List.of("1", "0", "1", "1", "0", "1", "500|-3600", "0|0"), rows);
    }

    private static java.time.OffsetDateTime endpoint(String[] fields, int instant, int offset) {
        return java.time.Instant.ofEpochSecond(
                        Long.parseLong(fields[instant]), Long.parseLong(fields[instant + 1]))
                .atOffset(java.time.ZoneOffset.ofTotalSeconds(Integer.parseInt(fields[offset])));
    }

    private static String insert(HourlySteps hour, String source) {
        return "INSERT OR REPLACE INTO hourly_steps VALUES (%d,%d,%d,%d,%d,%d,%d,%d,'%s');"
                .formatted(
                        hour.day(),
                        hour.start().toEpochSecond(),
                        hour.start().getNano(),
                        hour.end().toEpochSecond(),
                        hour.end().getNano(),
                        hour.start().getOffset().getTotalSeconds(),
                        hour.end().getOffset().getTotalSeconds(),
                        hour.steps(),
                        source);
    }

    private static List<String> read(List<Entry> entries, String query, long first, long last)
            throws IOException, InterruptedException {
        var sql = new StringBuilder(StepQueries.CREATE_DAILY_STEPS).append(";\n");
        for (Entry entry : entries) {
            sql.append("INSERT INTO daily_steps VALUES (")
                    .append(entry.day())
                    .append(", ")
                    .append(entry.steps())
                    .append(", '")
                    .append(entry.source())
                    .append("');\n");
        }
        sql.append(
                        query.replace(":firstDay", Long.toString(first))
                                .replace(":lastDay", Long.toString(last)))
                .append(";\n");
        return execute(sql.toString());
    }

    private static List<String> execute(String sql) throws IOException, InterruptedException {
        Process process;
        try {
            process =
                    new ProcessBuilder(
                                    "sqlite3",
                                    "-batch",
                                    "-bail",
                                    "-list",
                                    "-nullvalue",
                                    "NULL",
                                    ":memory:")
                            .redirectErrorStream(true)
                            .start();
        } catch (IOException error) {
            throw new AssertionError(
                    "Install the sqlite3 CLI and add it to PATH to run SQL regression tests.",
                    error);
        }
        try (var input = process.getOutputStream()) {
            input.write(sql.toString().getBytes(StandardCharsets.UTF_8));
        }
        String output;
        try (var result = process.getInputStream()) {
            output = new String(result.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertEquals(output, 0, process.waitFor());
        return output.lines().toList();
    }

    private record Entry(long day, long steps, String source) {}
}
