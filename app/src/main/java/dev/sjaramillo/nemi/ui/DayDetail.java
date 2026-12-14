package dev.sjaramillo.nemi.ui;

import dev.sjaramillo.nemi.data.HourlySteps;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

record DayDetail(List<HourlySteps> hours) {
    BigInteger hourlyTotal() {
        if (hours.isEmpty()) {
            return null;
        }
        var sum = BigInteger.ZERO;
        for (var hour : hours) {
            sum = sum.add(BigInteger.valueOf(hour.steps()));
        }
        return sum;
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
