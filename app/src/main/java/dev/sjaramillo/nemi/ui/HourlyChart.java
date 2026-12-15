package dev.sjaramillo.nemi.ui;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.sjaramillo.nemi.ui.AppComponents.*;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import dev.sjaramillo.nemi.R;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

final class HourlyChart {
    private HourlyChart() {}

    static ChartPager.Page create(
            Context context, LocalDate date, DayDetail detail, Palette colors, Locale locale) {
        var content = column(context);
        var numbers = NumberFormat.getIntegerInstance(locale);
        String missing = context.getString(R.string.missing_hour_value);
        var progress = new ChartBars();
        View graph = null;
        if (!detail.hours().isEmpty()) {
            graph = table(context, detail, colors, locale, numbers, missing, progress);
            item(content, graph);
        }
        var total = detail.hourlyTotal();
        String value = total == null ? missing : numbers.format(total);
        var totalRow = row(context);
        totalRow.setMinimumHeight(dp(context, 40));
        totalRow.setScreenReaderFocusable(true);
        totalRow.setContentDescription(
                context.getString(
                        R.string.hourly_total_spoken,
                        total == null
                                ? context.getString(R.string.hourly_total_unavailable)
                                : value));
        var caption =
                label(
                        context,
                        context.getString(R.string.hourly_total),
                        colors.text(),
                        14,
                        700,
                        false);
        var count = label(context, value, colors.text(), 14, 700, false);
        caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        count.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        weighted(totalRow, caption);
        totalRow.addView(count);
        item(content, divider(context, colors), 8, dp(context, 1));
        item(content, totalRow, 2);
        item(content, divider(context, colors), 2, dp(context, 1));
        item(
                content,
                label(
                        context,
                        context.getString(R.string.no_hourly_detail),
                        colors.secondary(),
                        12),
                12);
        item(
                content,
                label(
                        context,
                        context.getString(R.string.hourly_total_note),
                        colors.secondary(),
                        12),
                4);
        return new ChartPager.Page(date, content, graph, progress);
    }

    static ChartPager.Page preview(Context context, LocalDate date, Palette colors, Locale locale) {
        var progress = new ChartBars();
        var graph =
                table(
                        context,
                        new DayDetail(List.of()),
                        colors,
                        locale,
                        NumberFormat.getIntegerInstance(locale),
                        context.getString(R.string.missing_hour_value),
                        progress);
        return new ChartPager.Page(date, graph, null, progress);
    }

    private static View table(
            Context context,
            DayDetail detail,
            Palette colors,
            Locale locale,
            NumberFormat numbers,
            String missing,
            ChartBars progress) {
        var content = column(context);
        var clock = DateTimeFormatter.ofPattern("HH:mm", locale);
        long maximum = 0;
        int[] counts = new int[24];
        for (var hour : detail.hours()) {
            maximum = Math.max(maximum, hour.steps());
            counts[hour.start().getHour()]++;
        }

        var body = column(context);
        int timeWidth = 0;
        var unit =
                label(
                        context,
                        context.getString(R.string.hourly_steps_column),
                        colors.secondary(),
                        13,
                        600,
                        false);
        int countWidth = textWidth(unit);
        for (var entry : detail.rows()) {
            var interval = entry.interval();
            var time =
                    interval == null
                            ? LocalTime.of(entry.hour(), 0)
                            : interval.start().toLocalTime();
            String caption = clock.format(time);
            if (interval != null && counts[entry.hour()] > 1)
                caption += " " + interval.start().getOffset();
            var line = row(context);
            var tick = label(context, caption, colors.secondary(), 14);
            line.addView(tick);
            timeWidth = Math.max(timeWidth, textWidth(tick));
            Long steps = interval == null ? null : interval.steps();
            var bar = new Bar(context, colors, steps, maximum, progress);
            line.addView(bar, new LinearLayout.LayoutParams(0, dp(context, 22), 1));
            String value = steps == null ? missing : numbers.format(steps);
            var count =
                    label(context, value, steps == null ? colors.secondary() : colors.text(), 14);
            count.setGravity(Gravity.END);
            line.addView(count);
            countWidth = Math.max(countWidth, textWidth(count));
            line.setMinimumHeight(dp(context, 32));
            line.setScreenReaderFocusable(true);
            if (interval == null) {
                var spokenClock =
                        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale);
                line.setContentDescription(
                        context.getString(R.string.hour_missing, spokenClock.format(time)));
            } else {
                boolean offsets =
                        counts[entry.hour()] > 1
                                || !interval.start().getOffset().equals(interval.end().getOffset());
                boolean crossesDate =
                        !interval.start().toLocalDate().equals(interval.end().toLocalDate());
                line.setContentDescription(
                        context.getString(
                                R.string.hour_interval,
                                spokenTime(interval.start(), locale, false, offsets),
                                spokenTime(interval.end(), locale, crossesDate, offsets),
                                value));
            }
            for (int i = 0; i < line.getChildCount(); i++) {
                line.getChildAt(i)
                        .setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            item(body, line);
        }
        for (int i = 0; i < body.getChildCount(); i++) {
            var line = (LinearLayout) body.getChildAt(i);
            line.getChildAt(0).getLayoutParams().width = timeWidth + dp(context, 10);
            line.getChildAt(2).getLayoutParams().width = countWidth + dp(context, 8);
        }
        var axis = row(context);
        axis.addView(
                label(
                        context,
                        context.getString(R.string.hour_of_day),
                        colors.secondary(),
                        13,
                        600,
                        false),
                new LinearLayout.LayoutParams(timeWidth + dp(context, 10), WRAP_CONTENT));
        var scale = row(context);
        weighted(scale, label(context, "0", colors.secondary(), 11));
        if (maximum > 0)
            scale.addView(label(context, numbers.format(maximum), colors.secondary(), 11));
        weighted(axis, scale);
        unit.setGravity(Gravity.END);
        axis.addView(
                unit, new LinearLayout.LayoutParams(countWidth + dp(context, 8), WRAP_CONTENT));
        item(content, axis);
        item(content, divider(context, colors), 4, dp(context, 1));
        item(content, body, 6);
        return content;
    }

    static String spokenTime(
            OffsetDateTime endpoint, Locale locale, boolean includeDate, boolean includeOffset) {
        var format =
                new DateTimeFormatterBuilder()
                        .appendLocalized(
                                includeDate ? FormatStyle.MEDIUM : null, FormatStyle.SHORT);
        if (includeOffset) format.appendLiteral(' ').appendLocalizedOffset(TextStyle.FULL);
        return format.toFormatter(locale).format(endpoint);
    }

    private static int textWidth(TextView view) {
        return (int) Math.ceil(view.getPaint().measureText(view.getText().toString()));
    }

    private static final class Bar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Palette colors;
        private final Long steps;
        private final long maximum;
        private final ChartBars progress;

        Bar(Context context, Palette colors, Long steps, long maximum, ChartBars progress) {
            super(context);
            this.colors = colors;
            this.steps = steps;
            this.maximum = maximum;
            this.progress = progress;
            progress.add(this);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float middle = getHeight() / 2f;
            float radius = dp(getContext(), 4);
            paint.setColor(colors.divider());
            for (int i = 0; i <= 4; i++) {
                float x = (getWidth() - 1) * i / 4f;
                canvas.drawLine(x, 0, x, getHeight(), paint);
            }
            if (steps == null || steps == 0 || progress.fraction() == 0) return;
            paint.setColor(colors.bar());
            float width =
                    (float) (getWidth() * (steps.doubleValue() / maximum)) * progress.fraction();
            canvas.drawRoundRect(
                    0, middle - radius, Math.max(1, width), middle + radius, radius, radius, paint);
        }
    }
}
