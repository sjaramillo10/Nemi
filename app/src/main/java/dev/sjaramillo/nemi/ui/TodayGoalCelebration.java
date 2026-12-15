package dev.sjaramillo.nemi.ui;

import java.time.LocalDate;
import java.util.function.Supplier;

final class TodayGoalCelebration {
    private final NemiPreferences preferences;
    private final Supplier<LocalDate> clock;

    TodayGoalCelebration(NemiPreferences preferences, Supplier<LocalDate> clock) {
        this.preferences = preferences;
        this.clock = clock;
    }

    boolean atGoal(HomeUiState state, float displayed) {
        // A rollover keeps yesterday's rendered state until the asynchronous read completes.
        return displayed == 1f
                && state.todayLoaded()
                && state.today() != null
                && state.reachedGoal(state.today().steps())
                && state.date().equals(clock.get());
    }

    boolean shouldPlay(
            HomeUiState state, float displayed, boolean visible, boolean animationsEnabled) {
        return visible
                && atGoal(state, displayed)
                && preferences.presentGoalOnce(state.date())
                && animationsEnabled;
    }
}
