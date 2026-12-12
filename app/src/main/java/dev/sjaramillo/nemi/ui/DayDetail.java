package dev.sjaramillo.nemi.ui;

import dev.sjaramillo.nemi.data.HourlySteps;
import java.math.BigInteger;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;

record DayDetail(WeekDay day, List<HourlySteps> hours) {
    String message(Locale locale) {
        var text = new StringBuilder(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
                .withLocale(locale).format(day.date())).append("\n\n");
        var numbers = NumberFormat.getIntegerInstance(locale);
        if (day.total() == null && hours.isEmpty()) {
            return text.append("No step data is available for this day.").toString();
        }
        if (day.total() == null) {
            text.append("The daily total is unavailable.");
        } else {
            text.append(numbers.format(day.steps())).append(" steps");
        }
        if (hours.isEmpty()) {
            return text.append("\n\nNo hourly breakdown is available for this day.").toString();
        }
        var sum = hours.stream().map(hour -> BigInteger.valueOf(hour.steps()))
                .reduce(BigInteger.ZERO, BigInteger::add);
        if (day.total() != null && !sum.equals(BigInteger.valueOf(day.steps()))) {
            text.append("\n\n").append(numbers.format(sum)).append(" steps have hourly detail. ")
                    .append("The daily total is saved separately, and some hourly detail may be missing.");
        }
        var clock = DateTimeFormatter.ofPattern("HH:mm XXX", locale);
        for (var hour : hours) {
            text.append("\n\n").append(clock.format(hour.start())).append(" – ")
                    .append(clock.format(hour.end())).append("   ").append(numbers.format(hour.steps())).append(" steps");
        }
        return text.toString();
    }
}
