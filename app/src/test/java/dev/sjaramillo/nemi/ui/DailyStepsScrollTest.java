package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.util.List;
import org.junit.Test;

public final class DailyStepsScrollTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 13);
    private static final DayDetail LOADED = new DayDetail(List.of());

    @Test
    public void givenSavedScroll_whenHoursLoad_thenRestoresOnceAndKeepsOffsetThroughAnotherSave() {
        // Given
        var scroll = new DailyStepsScreen.ScrollRestoration(DAY, 800);

        // When
        boolean whileLoading = scroll.onBind(new DayDetailUiState(DAY, null, false));
        int savedWhileLoading = scroll.positionToSave(0);
        boolean afterLoading = scroll.onBind(new DayDetailUiState(DAY, LOADED, false));
        int savedBeforeLayout = scroll.positionToSave(0);
        int restored = scroll.take();
        boolean onAnotherBind = scroll.onBind(new DayDetailUiState(DAY, LOADED, false));

        // Then
        assertFalse(whileLoading);
        assertEquals(800, savedWhileLoading);
        assertTrue(afterLoading);
        assertEquals(800, savedBeforeLayout);
        assertEquals(800, restored);
        assertFalse(onAnotherBind);
        assertEquals(450, scroll.positionToSave(450));
    }

    @Test
    public void givenPendingScroll_whenSwitchingDates_thenDiscardsTheOriginalOffset() {
        // Given
        var scroll = new DailyStepsScreen.ScrollRestoration(DAY, 800);
        assertTrue(scroll.onBind(new DayDetailUiState(DAY, LOADED, false)));

        // When
        boolean onPreviousDay = scroll.onBind(new DayDetailUiState(DAY.minusDays(1), null, true));
        boolean onOriginalDay = scroll.onBind(new DayDetailUiState(DAY, LOADED, false));

        // Then
        assertFalse(onPreviousDay);
        assertFalse(onOriginalDay);
        assertEquals(0, scroll.take());
    }
}
