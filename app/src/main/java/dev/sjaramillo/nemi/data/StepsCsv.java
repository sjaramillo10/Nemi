package dev.sjaramillo.nemi.data;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

public final class StepsCsv {
    private static final String HEADER = "period,start,end,steps";

    private StepsCsv() {}

    public record Import(List<DailySteps> dailySteps, int ignoredRows, int hourlyRows) {}

    public static String fileName(LocalDate date) {
        return "Nemi_" + date + ".csv";
    }

    public static String encode(List<DailySteps> entries) {
        var csv = new StringBuilder(HEADER).append('\n');
        entries.stream()
                .filter(entry -> DailySteps.isSupportedDay(entry.day()))
                .sorted(Comparator.comparingLong(DailySteps::day))
                .forEach(entry -> csv.append("day,").append(LocalDate.ofEpochDay(entry.day())).append(",,")
                        .append(Math.max(entry.steps(), 0)).append('\n'));
        return csv.toString();
    }

    public static Import decode(String csv) {
        var entries = new TreeMap<Long, DailySteps>();
        int ignored = 0;
        int hourly = 0;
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
                        hourly++;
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
        return new Import(List.copyOf(entries.values()), ignored, hourly);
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
