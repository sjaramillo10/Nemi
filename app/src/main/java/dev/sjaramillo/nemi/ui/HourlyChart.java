package dev.sjaramillo.nemi.ui;

import static dev.sjaramillo.nemi.ui.AppComponents.*;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.NumberFormat;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import dev.sjaramillo.nemi.R;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class HourlyChart {
    private HourlyChart() {}

    static View create(Context context, DayDetail detail, Palette colors, Locale locale) {
        var content = column(context);
        boolean hasTotal = detail.day().total() != null;
        item(content, label(context, detail.total(locale), colors.text(), hasTotal ? 30 : 16, 600, false));
        String coverage = detail.coverage(locale);
        if (!coverage.isEmpty()) item(content, label(context, coverage, colors.secondary(), 14), 4);
        if (detail.hours().isEmpty()) return content;

        var numbers = NumberFormat.getIntegerInstance(locale);
        var clock = DateTimeFormatter.ofPattern("HH:mm", locale);
        long maximum = 0;
        int[] counts = new int[24];
        for (var hour : detail.hours()) {
            maximum = Math.max(maximum, hour.steps());
            counts[hour.start().getHour()]++;
        }

        var body = column(context);
        int timeWidth = 0;
        int countWidth = textWidth(label(context, "Steps", colors.secondary(), 12, 600, false));
        for (var entry : detail.rows()) {
            var interval = entry.interval();
            var time = interval == null ? LocalTime.of(entry.hour(), 0) : interval.start().toLocalTime();
            String caption = clock.format(time);
            if (interval != null && counts[entry.hour()] > 1) caption += " " + interval.start().getOffset();
            var line = row(context);
            var tick = label(context, caption, colors.secondary(), 12);
            line.addView(tick);
            timeWidth = Math.max(timeWidth, textWidth(tick));
            Long steps = interval == null ? null : interval.steps();
            var bar = new Bar(context, colors, steps, maximum);
            line.addView(bar, new LinearLayout.LayoutParams(0, dp(context, 16), 1));
            String value = steps == null ? "—" : numbers.format(steps);
            var count = label(context, value, steps == null ? colors.secondary() : colors.text(), 12);
            count.setGravity(Gravity.END);
            line.addView(count);
            countWidth = Math.max(countWidth, textWidth(count));
            line.setMinimumHeight(dp(context, 19));
            line.setScreenReaderFocusable(true);
            if (interval == null) {
                var spokenClock = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale);
                line.setContentDescription(context.getString(R.string.hour_missing, spokenClock.format(time)));
            } else {
                boolean offsets = counts[entry.hour()] > 1 || !interval.start().getOffset().equals(interval.end().getOffset());
                boolean crossesDate = !interval.start().toLocalDate().equals(interval.end().toLocalDate());
                line.setContentDescription(context.getString(R.string.hour_interval,
                        spokenTime(interval.start(), locale, false, offsets),
                        spokenTime(interval.end(), locale, crossesDate, offsets), value));
            }
            for (int i = 0; i < line.getChildCount(); i++) {
                line.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            item(body, line);
        }
        for (int i = 0; i < body.getChildCount(); i++) {
            var line = (LinearLayout) body.getChildAt(i);
            line.getChildAt(0).getLayoutParams().width = timeWidth + dp(context, 10);
            line.getChildAt(2).getLayoutParams().width = countWidth + dp(context, 8);
        }
        var axis = row(context);
        axis.addView(label(context, "Hour", colors.secondary(), 12, 600, false),
                new LinearLayout.LayoutParams(timeWidth + dp(context, 10), WRAP_CONTENT));
        var scale = row(context);
        weighted(scale, label(context, "0", colors.secondary(), 11));
        if (maximum > 0) scale.addView(label(context, numbers.format(maximum), colors.secondary(), 11));
        weighted(axis, scale);
        var unit = label(context, "Steps", colors.secondary(), 12, 600, false);
        unit.setGravity(Gravity.END);
        axis.addView(unit, new LinearLayout.LayoutParams(countWidth + dp(context, 8), WRAP_CONTENT));
        item(content, axis, 16);
        item(content, divider(context, colors), 4, dp(context, 1));
        item(content, body, 6);
        item(content, label(context, "—  No hourly detail", colors.secondary(), 12), 6);
        return content;
    }

    static String spokenTime(OffsetDateTime endpoint, Locale locale, boolean includeDate, boolean includeOffset) {
        var format = new DateTimeFormatterBuilder()
                .appendLocalized(includeDate ? FormatStyle.MEDIUM : null, FormatStyle.SHORT);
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

        Bar(Context context, Palette colors, Long steps, long maximum) {
            super(context);
            this.colors = colors;
            this.steps = steps;
            this.maximum = maximum;
        }

        @Override protected void onDraw(Canvas canvas) {
            float middle = getHeight() / 2f;
            float radius = dp(getContext(), 4);
            paint.setColor(colors.divider());
            for (int i = 0; i <= 4; i++) {
                float x = (getWidth() - 1) * i / 4f;
                canvas.drawLine(x, 0, x, getHeight(), paint);
            }
            if (steps == null || steps == 0) return;
            paint.setColor(colors.bar());
            float width = (float) (getWidth() * (steps.doubleValue() / maximum));
            canvas.drawRoundRect(0, middle - radius, Math.max(1, width), middle + radius, radius, radius, paint);
        }
    }
}
