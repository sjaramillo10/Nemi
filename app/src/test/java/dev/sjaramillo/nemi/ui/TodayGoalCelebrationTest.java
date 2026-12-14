package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.*;

import dev.sjaramillo.nemi.data.DailySteps;
import dev.sjaramillo.nemi.data.HealthConnectSyncState;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;

public final class TodayGoalCelebrationTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

    @Test
    public void givenFirstLaunchAlreadyAtGoal_whenVisibleFillFinishes_thenCelebrates() {
        // Given
        var celebration = new TodayGoalCelebration(preferences(), () -> TODAY);
        var state = state(TODAY, 10_000);

        // When
        boolean duringFill = celebration.shouldPlay(state, 0.75f, true, true);
        boolean atGoal = celebration.shouldPlay(state, 1f, true, true);

        // Then
        assertFalse(duringFill);
        assertTrue(atGoal);
    }

    @Test
    public void givenStepsBelowGoal_whenStepsCrossGoalAndTheRingFinishes_thenCelebratesOnce() {
        // Given
        var celebration = new TodayGoalCelebration(preferences(), () -> TODAY);

        // When
        boolean belowGoal = celebration.shouldPlay(state(TODAY, 9_600), 0.96f, true, true);
        boolean crossedGoal = celebration.shouldPlay(state(TODAY, 10_200), 1f, true, true);
        boolean aboveGoal = celebration.shouldPlay(state(TODAY, 10_700), 1f, true, true);

        // Then
        assertFalse(belowGoal);
        assertTrue(crossedGoal);
        assertFalse(aboveGoal);
    }

    @Test
    public void
            givenGoalReachedBehindSettings_whenSwipeCancels_thenCelebrationWaitsForCommittedReturn() {
        // Given
        var celebration = new TodayGoalCelebration(preferences(), () -> TODAY);
        var state = state(TODAY, 10_100);
        var navigation = new ScreenTransition(true);

        // When
        navigation.startBack(1);
        navigation.progressBack(0.8f);
        boolean duringSwipe = celebration.shouldPlay(state, 1f, !navigation.coversHome(), true);
        navigation.cancelBack();
        navigation.finish();
        boolean afterCancel = celebration.shouldPlay(state, 1f, !navigation.coversHome(), true);
        navigation.startBack(-1);
        navigation.close(1);
        navigation.finish();
        boolean afterCommit = celebration.shouldPlay(state, 1f, !navigation.coversHome(), true);

        // Then
        assertFalse(duringSwipe);
        assertFalse(afterCancel);
        assertTrue(afterCommit);
    }

    @Test
    public void givenGoalCelebratedToday_whenAppRelaunches_thenCelebratesAgainOnlyOnTheNewDay() {
        // Given
        var stored = NemiPreferencesTest.inMemoryPreferences(new HashMap<>());
        var clock = new AtomicReference<>(TODAY);
        var first = new TodayGoalCelebration(new NemiPreferences(stored), clock::get);
        assertTrue(first.shouldPlay(state(TODAY, 12_000), 1f, true, true));

        // When
        var reopened = new TodayGoalCelebration(new NemiPreferences(stored), clock::get);
        boolean sameDay = reopened.shouldPlay(state(TODAY, 12_000), 1f, true, true);
        clock.set(TODAY.plusDays(1));
        boolean newDay = reopened.shouldPlay(state(TODAY.plusDays(1), 10_000), 1f, true, true);

        // Then
        assertFalse(sameDay);
        assertTrue(newDay);
    }

    @Test
    public void givenAnimationsDisabled_whenGoalIsPresented_thenDoesNotPlayOrReplayConfetti() {
        // Given
        var celebration = new TodayGoalCelebration(preferences(), () -> TODAY);
        var state = state(TODAY, 10_400);

        // When
        boolean disabled = celebration.shouldPlay(state, 1f, true, false);
        boolean laterEnabled = celebration.shouldPlay(state, 1f, true, true);

        // Then
        assertFalse(disabled);
        assertFalse(laterEnabled);
    }

    @Test
    public void
            givenYesterdayReachedGoalBehindSettings_whenHomeReturnsDuringRollover_thenWaitsForLoadedToday() {
        // Given
        var celebration = new TodayGoalCelebration(preferences(), () -> TODAY);
        var yesterday = state(TODAY.minusDays(1), 12_000);
        var today = state(TODAY, 10_000);
        var loading =
                new HomeUiState(
                        TODAY,
                        today.week(),
                        today.today(),
                        false,
                        today.goal(),
                        HealthConnectSyncState.Syncing,
                        null,
                        null,
                        null);

        // When
        boolean stale = celebration.shouldPlay(yesterday, 1f, true, true);
        boolean pending = celebration.shouldPlay(loading, 1f, true, true);
        boolean loaded = celebration.shouldPlay(today, 1f, true, true);

        // Then
        assertFalse(stale);
        assertFalse(pending);
        assertTrue(loaded);
    }

    private static NemiPreferences preferences() {
        return new NemiPreferences(NemiPreferencesTest.inMemoryPreferences(new HashMap<>()));
    }

    private static HomeUiState state(LocalDate date, int steps) {
        var entry = new DailySteps(date.toEpochDay(), steps, true);
        var week = new WeekSelection().range(date, DayOfWeek.SUNDAY).withEntries(List.of(entry));
        return new HomeUiState(
                date, week, entry, true, 10_000, HealthConnectSyncState.Ready, null, null, null);
    }
}
