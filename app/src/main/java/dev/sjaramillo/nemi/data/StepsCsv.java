package dev.sjaramillo.nemi.data;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.TreeMap;

public final class StepsCsv {
    private static final String HEADER = "period,start,end,steps";

    private StepsCsv() {}

    public record Import(List<DailySteps> dailySteps, List<HourlySteps> hours, int ignoredRows) {}

    public static String fileName(LocalDate date) {
        return "Nemi_" + date + ".csv";
    }

    public static String encode(List<DailySteps> entries) {
        return encode(new StepsRepository.History(entries, List.of()));
    }

    public static String encode(StepsRepository.History history) {
        var csv = new StringBuilder(HEADER).append('\n');
        var dates = new TreeMap<Long, List<String>>();
        for (var entry : history.days()) {
            if (DailySteps.isSupportedDay(entry.day())) {
                rowsFor(dates, entry.day())
                        .add(
                                "day,"
                                        + LocalDate.ofEpochDay(entry.day())
                                        + ",,"
                                        + Math.max(entry.steps(), 0));
            }
        }
        var format = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
        var hours = new ArrayList<>(history.hours());
        hours.sort(Comparator.comparing(hour -> hour.start().toInstant()));
        for (var hour : hours) {
            rowsFor(dates, hour.day())
                    .add(
                            "hour,"
                                    + format.format(hour.start())
                                    + ","
                                    + format.format(hour.end())
                                    + ","
                                    + hour.steps());
        }
        for (var rows : dates.values()) {
            for (String row : rows) {
                csv.append(row).append('\n');
            }
        }
        return csv.toString();
    }

    private static List<String> rowsFor(TreeMap<Long, List<String>> dates, long day) {
        return dates.computeIfAbsent(day, ignored -> new ArrayList<>());
    }

    public static Import decode(String csv) {
        var entries = new TreeMap<Long, DailySteps>();
        int ignored = 0;
        record Interval(Instant start, Instant end) {}
        var hours = new LinkedHashMap<Interval, HourlySteps>();
        boolean firstRow = true;
        for (String line : csv.split("\\r\\n|\\r|\\n", -1)) {
            if (trim(line).isEmpty()) {
                continue;
            }
            boolean header = firstRow && trim(line).equals(HEADER);
            firstRow = false;
            if (header) {
                continue;
            }
            String[] cells = line.split(",", -1);
            String period = trim(cells[0]);
            try {
                long day;
                if (cells.length == 2) {
                    day = Long.parseLong(period);
                } else if (cells.length == 4 && period.equals("day") && trim(cells[2]).isEmpty()) {
                    day = LocalDate.parse(trim(cells[1])).toEpochDay();
                } else {
                    if (cells.length == 4 && period.equals("hour")) {
                        var start = OffsetDateTime.parse(trim(cells[1]));
                        var end = OffsetDateTime.parse(trim(cells[2]));
                        long count = Long.parseLong(trim(cells[3]));
                        if (start.isBefore(end)
                                && DailySteps.isSupportedDay(start.toLocalDate().toEpochDay())
                                && count >= 0) {
                            hours.put(
                                    new Interval(start.toInstant(), end.toInstant()),
                                    new HourlySteps(start, end, count, true));
                            continue;
                        }
                    }
                    ignored++;
                    continue;
                }
                long steps = Long.parseLong(trim(cells[cells.length - 1]));
                if (DailySteps.isSupportedDay(day) && steps >= 0) {
                    entries.put(day, new DailySteps(day, steps, true));
                    continue;
                }
            } catch (NumberFormatException | DateTimeParseException invalidValue) {
                // Count malformed dates and numbers alongside other invalid rows.
            }
            ignored++;
        }
        return new Import(List.copyOf(entries.values()), List.copyOf(hours.values()), ignored);
    }

    private static String trim(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && isWhitespace(value.charAt(start))) {
            start++;
        }
        while (end > start && isWhitespace(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(start, end);
    }

    private static boolean isWhitespace(char character) {
        return Character.isWhitespace(character) || Character.isSpaceChar(character);
    }
}
