package dev.sjaramillo.nemi.ui;

import static dev.sjaramillo.nemi.ui.AppComponents.*;

import android.content.Context;
import android.view.View;
import android.widget.Button;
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
    private final ChartPager details;
    private final ScrollRestoration scrollRestoration;
    final ScreenLayout layout;
    private DayDetailUiState previous;

    DailyStepsScreen(
            Context context,
            Palette colors,
            LocalDate restoredDay,
            int restoredScroll,
            Runnable onBack,
            Runnable onInfo,
            Runnable onPrevious,
            Runnable onNext) {
        this.context = context;
        this.colors = colors;
        scrollRestoration = new ScrollRestoration(restoredDay, restoredScroll);
        locale = context.getResources().getConfiguration().getLocales().get(0);
        layout =
                new ScreenLayout(
                        context,
                        colors,
                        R.string.daily_steps,
                        R.drawable.ic_back,
                        R.string.back,
                        true,
                        onBack);
        layout.addEndAction(R.drawable.ic_info, R.string.about_step_totals, onInfo);

        var card = column(context);
        card.setBackground(rounded(context, colors.surface(), 20));
        pad(card, 16);
        details =
                new ChartPager(
                        card,
                        direction ->
                                HourlyChart.preview(
                                        context,
                                        previous.date().plusDays(direction),
                                        colors,
                                        locale),
                        onPrevious,
                        onNext);
        var navigation = row(context);
        navigation.addView(
                dateNavigation(
                        context, R.string.previous_day, false, colors, () -> details.navigate(-1)));
        date = label(context, "", colors.text(), 17, 600, true);
        date.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        weighted(navigation, date);
        next = dateNavigation(context, R.string.next_day, true, colors, () -> details.navigate(1));
        navigation.addView(next);
        item(card, navigation);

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
        boolean restoreAfterLayout = scrollRestoration.onBind(state);
        if (dayChanged || !Objects.equals(previous.detail(), state.detail())) {
            renderDetails(state, restoreAfterLayout);
        }
        previous = state;
    }

    int scrollPositionToSave(LocalDate selectedDay) {
        return previous.date().equals(selectedDay)
                ? scrollRestoration.positionToSave(layout.scroll.getScrollY())
                : 0;
    }

    private void renderDetails(DayDetailUiState state, boolean restoreAfterLayout) {
        if (state.detail() == null) {
            if (details.isWaitingFor(state.date())) return;
            var loading =
                    label(
                            context,
                            context.getString(R.string.loading_daily_steps),
                            colors.secondary());
            loading.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            details.setPage(
                    new ChartPager.Page(state.date(), loading, null, new ChartBars()),
                    state.canGoNext());
            return;
        }
        var page = HourlyChart.create(context, state.date(), state.detail(), colors, locale);
        if (restoreAfterLayout) {
            page.view()
                    .addOnLayoutChangeListener(
                            new View.OnLayoutChangeListener() {
                                @Override
                                public void onLayoutChange(
                                        View view,
                                        int left,
                                        int top,
                                        int right,
                                        int bottom,
                                        int oldLeft,
                                        int oldTop,
                                        int oldRight,
                                        int oldBottom) {
                                    view.removeOnLayoutChangeListener(this);
                                    // Wait for the enclosing ScrollView to finish laying out the
                                    // loaded
                                    // chart.
                                    layout.scroll.post(() -> {
                                        if (view.getParent() == details
                                                && view.isAttachedToWindow()) {
                                            layout.scroll.scrollTo(0, scrollRestoration.take());
                                        }
                                    });
                                }
                            });
        }
        details.setPage(page, state.canGoNext());
    }

    static String dateLabel(LocalDate day, Locale locale) {
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale).format(day);
    }

    static final class ScrollRestoration {
        private final LocalDate restoredDay;
        private int pendingOffset;

        ScrollRestoration(LocalDate restoredDay, int pendingOffset) {
            this.restoredDay = restoredDay;
            this.pendingOffset = pendingOffset;
        }

        boolean onBind(DayDetailUiState state) {
            if (!restoredDay.equals(state.date())) {
                pendingOffset = 0;
            }
            return pendingOffset > 0 && state.detail() != null;
        }

        int positionToSave(int currentOffset) {
            return pendingOffset > 0 ? pendingOffset : currentOffset;
        }

        int take() {
            int offset = pendingOffset;
            pendingOffset = 0;
            return offset;
        }
    }
}
