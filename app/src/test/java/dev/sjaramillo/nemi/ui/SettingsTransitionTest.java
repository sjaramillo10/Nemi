package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.*;

import dev.sjaramillo.nemi.ui.SettingsTransition.Frame;
import org.junit.Test;

public final class SettingsTransitionTest {
    @Test
    public void givenFullyOpenSettings_whenBackProgresses_thenPanelShrinksToEightyPercent() {
        // Given
        var transition = new SettingsTransition(true);
        float openScale = transition.frame().panelScale();

        // When
        transition.startBack(1);
        transition.progressBack(0.5f);
        float halfwayScale = transition.frame().panelScale();
        transition.progressBack(1f);

        // Then
        assertEquals(1f, openScale, 0f);
        assertEquals(0.9f, halfwayScale, 0.0001f);
        assertEquals(0.8f, transition.frame().panelScale(), 0.0001f);
    }

    @Test
    public void givenLeftEdgeSwipe_whenCommitted_thenFadesFromTheCurrentPreview() {
        // Given
        var transition = new SettingsTransition(true);
        transition.startBack(1);
        transition.progressBack(0.4f);
        var preview = transition.frame();

        // When
        transition.close(1);

        // Then
        assertEquals(preview, transition.frame());
        assertEquals(0.014f, preview.offset(), 0.0001f);
        assertEquals(0.4f, preview.preview(), 0f);
        assertEquals(1f, preview.opacity(), 0f);
        assertEquals(new Frame(0.085f, 1f, 0f), transition.destination());
        var halfway = preview.toward(transition.destination(), 0.5f);
        assertEquals(0.7f, halfway.preview(), 0.0001f);
        assertEquals(0.5f, halfway.opacity(), 0f);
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
        assertEquals(-0.02275f, transition.frame().offset(), 0.0001f);
        assertEquals(0.65f, transition.frame().preview(), 0f);
        assertEquals(Frame.REST, transition.destination());
        assertTrue(transition.saveSettings());
        transition.finish();
        assertEquals(SettingsTransition.Phase.SETTINGS, transition.phase());
        assertEquals(Frame.REST, transition.frame());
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
        assertEquals(-0.014f, transition.frame().offset(), 0.0001f);
        assertEquals(new Frame(-0.085f, 1f, 0f), transition.destination());
    }

    @Test
    public void givenCommittedExit_whenBackRepeats_thenContinuesTheFirstExit() {
        // Given
        var transition = new SettingsTransition(true);
        transition.close(1);
        var exit = new Frame(0.25f, 0f, 1f);
        transition.moveTo(exit);

        // When
        boolean started = transition.startBack(-1);
        boolean closed = transition.close(-1);
        transition.progressBack(0.6f);
        boolean cancelled = transition.cancelBack();

        // Then
        assertFalse(started);
        assertFalse(closed);
        assertFalse(cancelled);
        assertEquals(exit, transition.frame());
        assertEquals(new Frame(1f, 0f, 1f), transition.destination());
    }

    @Test
    public void givenUnfinishedEntry_whenBackStarts_thenContinuesFromTheEntryPosition() {
        // Given
        var transition = new SettingsTransition(false);
        transition.open(1);
        var entry = new Frame(0.25f, 0f, 1f);
        transition.moveTo(entry);

        // When
        transition.startBack(-1);
        transition.progressBack(0f);

        // Then
        assertEquals(entry, transition.frame());
        transition.progressBack(0.5f);
        assertEquals(0.1075f, transition.frame().offset(), 0.0001f);
        assertEquals(0.5f, transition.frame().preview(), 0f);
    }

    @Test
    public void givenCancellationIsSettling_whenSwipeRestarts_thenContinuesFromTheCurrentScale() {
        // Given
        var transition = new SettingsTransition(true);
        transition.startBack(1);
        transition.progressBack(0.8f);
        transition.cancelBack();
        var settling = transition.frame().toward(transition.destination(), 0.5f);
        transition.moveTo(settling);

        // When
        transition.startBack(-1);
        transition.progressBack(0f);

        // Then
        assertEquals(settling, transition.frame());
        transition.progressBack(1f);
        assertEquals(-0.035f, transition.frame().offset(), 0.0001f);
        assertEquals(1f, transition.frame().preview(), 0f);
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
        assertEquals(Frame.REST, transition.frame());
    }
}
