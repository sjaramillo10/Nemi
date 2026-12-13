package dev.sjaramillo.nemi.ui;

final class TodayGoalCelebration {
    private final NemiPreferences preferences;

    TodayGoalCelebration(NemiPreferences preferences) {
        this.preferences = preferences;
    }

    boolean atGoal(HomeUiState state, float displayed) {
        return displayed == 1f && state.today() != null && state.reachedGoal(state.today().steps());
    }

    boolean shouldPlay(HomeUiState state, float displayed, boolean visible, boolean animationsEnabled) {
        return visible && atGoal(state, displayed)
                && preferences.presentGoalOnce(state.date()) && animationsEnabled;
    }
}
