package dev.sjaramillo.nemi.ui;

import static dev.sjaramillo.nemi.ui.AppComponents.*;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import dev.sjaramillo.nemi.R;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.Objects;

final class DailyStepsScreen {
    private final Context context;
    private final Palette colors;
    private final Locale locale;
    private final TextView date;
    private final Button next;
    private final LinearLayout details;
    final ScreenLayout layout;
    private DayDetailUiState previous;

    DailyStepsScreen(Context context, Palette colors, Runnable onBack, Runnable onInfo,
            Runnable onPrevious, Runnable onNext) {
        this.context = context;
        this.colors = colors;
        locale = context.getResources().getConfiguration().getLocales().get(0);
        layout = new ScreenLayout(context, colors, R.string.daily_steps, R.drawable.ic_back,
                R.string.back, true, onBack);
        layout.addEndAction(R.drawable.ic_info, R.string.about_step_totals, onInfo);

        var card = column(context);
        card.setBackground(rounded(context, colors.surface(), 20));
        pad(card, 16);
        var navigation = row(context);
        navigation.addView(dateNavigation(context, R.string.previous_day, false, colors, onPrevious));
        date = label(context, "", colors.text(), 17, 600, true);
        date.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        weighted(navigation, date);
        next = dateNavigation(context, R.string.next_day, true, colors, onNext);
        navigation.addView(next);
        item(card, navigation);

        details = column(context);
        item(card, details, 12);
        item(layout.content, card);
    }

    void bind(DayDetailUiState state) {
        boolean dayChanged = previous == null || !previous.date().equals(state.date());
        if (dayChanged) {
            date.setText(dateLabel(state.date(), locale));
            layout.scroll.scrollTo(0, 0);
        }
        next.setEnabled(state.canGoNext());
        if (dayChanged || !Objects.equals(previous.detail(), state.detail())) {
            renderDetails(state.detail());
        }
        previous = state;
    }

    private void renderDetails(DayDetail detail) {
        details.removeAllViews();
        if (detail == null) {
            var loading = label(context, context.getString(R.string.loading_daily_steps), colors.secondary());
            loading.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            item(details, loading);
            return;
        }
        item(details, HourlyChart.create(context, detail, colors, locale));
    }

    static String dateLabel(LocalDate day, Locale locale) {
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale).format(day);
    }
}
