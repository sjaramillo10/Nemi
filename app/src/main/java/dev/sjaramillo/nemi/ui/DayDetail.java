package dev.sjaramillo.nemi.ui;

import dev.sjaramillo.nemi.data.HourlySteps;
import java.math.BigInteger;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

record DayDetail(WeekDay day, List<HourlySteps> hours) {
    String total(Locale locale) {
        if (day.total() == null) {
            return hours.isEmpty() ? "No step data is available for this day." : "The daily total is unavailable.";
        }
        return NumberFormat.getIntegerInstance(locale).format(day.steps()) + " steps";
    }

    String coverage(Locale locale) {
        if (hours.isEmpty()) {
            return day.total() == null ? "" : "No hourly breakdown is available for this day.";
        }
        var sum = BigInteger.ZERO;
        for (var hour : hours) {
            sum = sum.add(BigInteger.valueOf(hour.steps()));
        }
        if (day.total() == null || sum.equals(BigInteger.valueOf(day.steps()))) return "";
        return NumberFormat.getIntegerInstance(locale).format(sum) + " steps have hourly detail. "
                + "The daily total is saved separately, and some hourly detail may be missing.";
    }

    record Row(int hour, HourlySteps interval) {}

    List<Row> rows() {
        // Preserve instant order, including repeated hours on an offset change.
        var rows = new ArrayList<Row>();
        boolean[] recorded = new boolean[24];
        for (var interval : hours) recorded[interval.start().getHour()] = true;
        int next = 0;
        for (var interval : hours) {
            int hour = interval.start().getHour();
            while (next < hour) {
                if (!recorded[next]) rows.add(new Row(next, null));
                next++;
            }
            rows.add(new Row(hour, interval));
            next = Math.max(next, hour + 1);
        }
        while (next < 24) rows.add(new Row(next++, null));
        return rows;
    }
}

record DayDetailUiState(LocalDate date, DayDetail detail, boolean canGoNext) {}
