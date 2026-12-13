package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.*;

import org.junit.Test;

public final class SettingsTransitionTest {
    @Test
    public void givenLeftEdgeSwipe_whenCommitted_thenClosesFromCurrentOffset() {
        // Given
        var transition = new SettingsTransition(true);
        transition.startBack(1);
        transition.progressBack(0.4f);

        // When
        transition.close(1);

        // Then
        assertEquals(0.4f, transition.offset(), 0f);
        assertEquals(1f, transition.destination(), 0f);
        assertFalse(transition.saveSettings());
        assertTrue(transition.coversHome());
        transition.finish();
        assertFalse(transition.coversHome());
    }

    @Test
    public void givenRightEdgeSwipe_whenCancelled_thenSettlesWithSettingsStillOpen() {
        // Given
        var transition = new SettingsTransition(true);
        transition.startBack(-1);
        transition.progressBack(0.65f);

        // When
        transition.cancelBack();

        // Then
        assertEquals(-0.65f, transition.offset(), 0f);
        assertEquals(0f, transition.destination(), 0f);
        assertTrue(transition.saveSettings());
        transition.finish();
        assertEquals(SettingsTransition.Phase.SETTINGS, transition.phase());
        assertEquals(0f, transition.offset(), 0f);
    }

    @Test
    public void givenRightEdgeSwipe_whenCommitted_thenUsesRightEdgeDirection() {
        // Given
        var transition = new SettingsTransition(true);
        transition.startBack(-1);
        transition.progressBack(0.4f);

        // When
        transition.close(1);

        // Then
        assertEquals(-0.4f, transition.offset(), 0f);
        assertEquals(-1f, transition.destination(), 0f);
    }

    @Test
    public void givenCommittedExit_whenBackRepeats_thenContinuesTheFirstExit() {
        // Given
        var transition = new SettingsTransition(true);
        transition.close(1);
        transition.moveTo(0.25f);

        // When
        boolean started = transition.startBack(-1);
        boolean closed = transition.close(-1);
        transition.progressBack(0.6f);
        boolean cancelled = transition.cancelBack();

        // Then
        assertFalse(started);
        assertFalse(closed);
        assertFalse(cancelled);
        assertEquals(0.25f, transition.offset(), 0f);
        assertEquals(1f, transition.destination(), 0f);
    }

    @Test
    public void givenUnfinishedEntry_whenBackStarts_thenContinuesFromTheEntryPosition() {
        // Given
        var transition = new SettingsTransition(false);
        transition.open(1);
        transition.moveTo(0.25f);

        // When
        transition.startBack(-1);
        transition.progressBack(0f);

        // Then
        assertEquals(0.25f, transition.offset(), 0f);
        transition.progressBack(0.5f);
        assertEquals(-0.375f, transition.offset(), 0f);
    }

    @Test
    public void givenMotionSkipped_whenTransitionsFinishImmediately_thenDestinationsAreStable() {
        // Given
        var transition = new SettingsTransition(false);

        // When
        transition.open(1);
        transition.finish();
        var opened = transition.phase();
        transition.close(1);
        transition.finish();

        // Then
        assertEquals(SettingsTransition.Phase.SETTINGS, opened);
        assertEquals(SettingsTransition.Phase.HOME, transition.phase());
        assertEquals(0f, transition.offset(), 0f);
    }
}
