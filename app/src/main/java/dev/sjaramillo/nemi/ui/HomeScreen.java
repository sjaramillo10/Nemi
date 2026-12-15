package dev.sjaramillo.nemi.ui;

import static dev.sjaramillo.nemi.ui.AppComponents.*;

import android.content.Context;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup.MarginLayoutParams;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import dev.sjaramillo.nemi.R;
import java.util.Objects;
import java.util.function.Consumer;

final class HomeScreen {
    private final Context context;
    private final Palette colors;
    private final Runnable onPreviousWeek;
    private final Runnable onNextWeek;
    private final Consumer<java.time.LocalDate> onDay;
    private final ScreenLayout screen;
    private final LinearLayout today;
    private final LinearLayout week;
    private final LinearLayout stats;
    private final LinearLayout healthStatus;
    private final Button healthAction;
    private final Rect ringBounds = new Rect();
    private final Rect viewport = new Rect();
    private StepCharts.GoalRing ring;
    private GoalConfetti confetti;
    private HomeUiState previous;

    HomeScreen(
            Context context,
            Palette colors,
            Consumer<Boolean> onOpenSettings,
            Runnable onPreviousWeek,
            Runnable onNextWeek,
            Consumer<java.time.LocalDate> onDay) {
        this.onDay = onDay;
        this.context = context;
        this.colors = colors;
        this.onPreviousWeek = onPreviousWeek;
        this.onNextWeek = onNextWeek;
        screen =
                new ScreenLayout(
                        context,
                        colors,
                        R.string.app_name,
                        R.drawable.ic_settings,
                        R.string.settings_title,
                        false,
                        () -> onOpenSettings.accept(false));
        today = column(context);
        week = column(context);
        stats = column(context);
        var healthMessage =
                label(
                        context,
                        context.getString(R.string.check_health_connect_status),
                        colors.secondary(),
                        14);
        healthMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        healthAction =
                action(
                        context,
                        context.getString(R.string.view_health_connect_status),
                        colors,
                        () -> onOpenSettings.accept(true));
        pad(healthAction, 0, 4);
        healthStatus = card(context, R.string.health_connect, colors);
        item(healthStatus, healthMessage);
        item(healthStatus, healthAction, 8);
        item(screen.content, healthStatus);
        item(screen.content, today, 16);
        item(screen.content, week, 16);
        item(screen.content, stats, 16);
    }

    View root() {
        return screen.root;
    }

    ScrollView scroll() {
        return screen.scroll;
    }

    void restoreScroll(int position) {
        screen.restoreScroll(position);
    }

    void restoreFocus(boolean fromHealthConnect) {
        if (!screen.root.isInTouchMode()) {
            var bounds = new Rect();
            if (fromHealthConnect
                    && healthAction.isShown()
                    && healthAction.getGlobalVisibleRect(bounds)
                    && bounds.top >= screen.scroll.getPaddingTop()
                    && healthAction.requestFocus()) {
                return;
            }
            screen.action.requestFocus();
        }
    }

    boolean isRingVisible() {
        if (ring == null
                || !ring.getGlobalVisibleRect(ringBounds)
                || !screen.scroll.getGlobalVisibleRect(viewport)) {
            return false;
        }
        viewport.top += screen.scroll.getPaddingTop();
        viewport.bottom -= screen.scroll.getPaddingBottom();
        return ringBounds.intersect(viewport) && ringBounds.height() * 2 >= ring.getHeight();
    }

    void showProgress(float progress) {
        ring.showProgress(progress);
    }

    void celebrateGoal() {
        stopCelebration();
        var bounds = new Rect();
        ring.getDrawingRect(bounds);
        screen.root.offsetDescendantRectToMyCoords(ring, bounds);
        confetti =
                new GoalConfetti(
                        screen.root,
                        bounds.exactCenterX(),
                        bounds.exactCenterY(),
                        today.getWidth(),
                        today.getHeight(),
                        colors);
        confetti.start();
    }

    void stopCelebration() {
        if (confetti != null) {
            confetti.stop();
            confetti = null;
        }
    }

    void bind(HomeUiState state, float progress) {
        HomeUiState old = previous;
        if (state.equals(old)) {
            showProgress(progress);
            return;
        }
        previous = state;
        if (old == null
                || !Objects.equals(state.today(), old.today())
                || state.goal() != old.goal()
                || !Objects.equals(state.todayEmptyMessage(), old.todayEmptyMessage())) {
            today.removeAllViews();
            var chart = StepCharts.todayChart(context, state, colors, progress);
            ring = chart.ring();
            item(today, chart.card());
        }
        showProgress(progress);
        boolean showHealthStatus = state.showHealthConnectStatus();
        int margin = showHealthStatus ? dp(context, 16) : 0;
        var layout = (MarginLayoutParams) today.getLayoutParams();
        if (layout.topMargin != margin) {
            layout.topMargin = margin;
            today.setLayoutParams(layout);
        }
        healthStatus.setVisibility(showHealthStatus ? View.VISIBLE : View.GONE);
        if (old == null
                || !state.week().equals(old.week())
                || state.goal() != old.goal()
                || !state.date().equals(old.date())) {
            week.removeAllViews();
            item(
                    week,
                    StepCharts.weekChart(
                            context, state, colors, onPreviousWeek, onNextWeek, onDay));
        }
        if (old == null
                || !Objects.equals(state.bestDay(), old.bestDay())
                || !Objects.equals(state.lifetimeSteps(), old.lifetimeSteps())) {
            stats.removeAllViews();
            item(
                    stats,
                    StatsSummary.create(context, state.bestDay(), state.lifetimeSteps(), colors));
        }
    }
}
