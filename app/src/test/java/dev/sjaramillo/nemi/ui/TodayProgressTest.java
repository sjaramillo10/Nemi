package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.*;

import java.time.LocalDate;
import org.junit.Test;

public final class TodayProgressTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

    @Test
    public void givenFreshLaunch_whenFirstValueIsReadyAndVisible_thenWaitsBeforeFillingFromZero() {
        // Given
        var progress = new TodayProgress(null, 0);
        progress.update(TODAY, 0.4f);

        // When
        long firstFrameDelay = progress.delay(3_000);
        progress.update(TODAY, 0.46f);
        long updatedFrameDelay = progress.delay(3_100);

        // Then
        assertEquals(0f, progress.displayed(), 0f);
        assertEquals(0.46f, progress.target(), 0f);
        assertEquals(150, firstFrameDelay);
        assertEquals(50, updatedFrameDelay);
        assertEquals(0, progress.delay(3_150));
    }

    @Test
    public void givenSameTarget_whenStateUpdates_thenFillStaysSteady() {
        // Given
        var progress = new TodayProgress(TODAY, 0.4f);

        // When
        boolean changed = progress.update(TODAY, 0.4f);

        // Then
        assertFalse(changed);
        assertEquals(0.4f, progress.displayed(), 0f);
        assertEquals(0, progress.delay(100));
    }

    @Test
    public void
            givenAnUpdateBehindSettings_whenSwipeCancelsAndLaterCommits_thenFillStartsAtLastSeenValue() {
        // Given
        var progress = new TodayProgress(TODAY, 0.4f);
        var navigation = new ScreenTransition(true);
        progress.pause(true);
        progress.update(TODAY, 0.46f);

        // When
        navigation.startBack(1);
        navigation.progressBack(0.75f);
        float previewFill = progress.displayed();
        navigation.cancelBack();
        navigation.finish();
        float afterCancellation = progress.displayed();
        navigation.startBack(-1);
        navigation.close(1);
        navigation.finish();

        // Then
        assertEquals(0.4f, previewFill, 0f);
        assertEquals(0.4f, afterCancellation, 0f);
        assertFalse(navigation.coversHome());
        assertEquals(0.4f, progress.displayed(), 0f);
        assertEquals(0.46f, progress.target(), 0f);
        assertEquals(150, progress.delay(1_000));
    }

    @Test
    public void givenPartlyDisplayedFill_whenTargetChanges_thenContinuesFromTheDisplayedFrame() {
        // Given
        var progress = new TodayProgress(TODAY, 0.4f);
        progress.update(TODAY, 0.6f);
        progress.present(0.52f);

        // When
        boolean changed = progress.update(TODAY, 0.58f);

        // Then
        assertTrue(changed);
        assertEquals(0.52f, progress.displayed(), 0f);
        assertEquals(0.58f, progress.target(), 0f);
        assertEquals(0, progress.delay(300));
    }

    @Test
    public void givenRingHiddenDuringLeadIn_whenItReappears_thenStartsLeadInOnNewVisibleFrame() {
        // Given
        var progress = new TodayProgress(null, 0);
        progress.update(TODAY, 0.4f);
        progress.delay(1_000);

        // When
        progress.pause(false);
        long delay = progress.delay(7_000);

        // Then
        assertEquals(0f, progress.displayed(), 0f);
        assertEquals(150, delay);
    }

    @Test
    public void givenYesterdayWasAtGoal_whenDateChanges_thenNewDayStartsAtZero() {
        // Given
        var progress = new TodayProgress(TODAY.minusDays(1), 1f);

        // When
        progress.update(TODAY, 0.3f);

        // Then
        assertEquals(TODAY, progress.date());
        assertEquals(0f, progress.displayed(), 0f);
        assertEquals(0.3f, progress.target(), 0f);
        assertEquals(150, progress.delay(0));
    }

    @Test
    public void givenSavedSameDayFill_whenActivityRebuilds_thenKeepsTheVisibleBaseline() {
        // Given
        var progress = new TodayProgress(TODAY, 0.4f);

        // When
        progress.update(TODAY, 0.46f);

        // Then
        assertEquals(0.4f, progress.displayed(), 0f);
        assertEquals(0.46f, progress.target(), 0f);
        assertEquals(0, progress.delay(0));
    }
}
