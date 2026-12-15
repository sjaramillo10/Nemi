package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ChartPagerTest {
    @Test
    public void givenSlowDragPastThreshold_whenReleased_thenPagesInBothDirections() {
        // Given
        float distance = 0.4f;
        float minimumVelocity = 200;

        // When
        boolean next = ChartPager.shouldAdvance(-distance, 0, 1, minimumVelocity);
        boolean previous = ChartPager.shouldAdvance(distance, 0, -1, minimumVelocity);

        // Then
        assertTrue(next);
        assertTrue(previous);
    }

    @Test
    public void givenShortDrag_whenReleased_thenOnlyAlignedFlickPages() {
        // Given
        float offset = -0.15f;
        float minimumVelocity = 200;

        // When
        boolean flick = ChartPager.shouldAdvance(offset, -250, 1, minimumVelocity);
        boolean reversed = ChartPager.shouldAdvance(offset, 250, 1, minimumVelocity);
        boolean slowDrag = ChartPager.shouldAdvance(offset, -100, 1, minimumVelocity);

        // Then
        assertTrue(flick);
        assertFalse(reversed);
        assertFalse(slowDrag);
    }

    @Test
    public void givenTinyMovement_whenReleasedAtHighVelocity_thenReturnsToCurrentChart() {
        // Given
        float offset = 0.04f;

        // When
        boolean advance = ChartPager.shouldAdvance(offset, 800, -1, 200);

        // Then
        assertFalse(advance);
    }
}
