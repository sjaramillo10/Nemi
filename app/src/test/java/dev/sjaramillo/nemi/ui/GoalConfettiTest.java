package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.*;

import java.util.Arrays;
import org.junit.Test;

public final class GoalConfettiTest {
    @Test
    public void
            givenTodayRingCenter_whenConfettiLaunches_thenPiecesSpreadFromThatCenterInEveryDirection() {
        // Given
        int centerX = 196;
        int centerY = 380;
        var quadrants = new boolean[2][2];

        // When
        var burst = GoalConfetti.launch(centerX, centerY, 360, 340, 880, 2f, new int[] {1, 2});

        // Then
        for (var particle : burst.particles()) {
            assertTrue(particle.size() >= 6f && particle.size() <= 10f);
            assertEquals(centerX, burst.xAt(particle, 0f), 0f);
            assertEquals(centerY, burst.yAt(particle, 0f), 0f);
            int column = burst.xAt(particle, 0.1f) < centerX ? 0 : 1;
            int row = burst.yAt(particle, 0.1f) < centerY ? 0 : 1;
            quadrants[row][column] = true;
        }
        for (boolean[] row : quadrants) {
            for (boolean cell : row) {
                assertTrue(cell);
            }
        }
    }

    @Test
    public void givenTheGoalBurst_whenItStarts_thenSeventyPiecesSpreadQuicklyAcrossTheCard() {
        // Given
        int centerX = 196;
        int centerY = 380;
        var burst = GoalConfetti.launch(centerX, centerY, 360, 340, 880, 1f, new int[] {1, 2});

        // When
        float time = 0.1f;
        double horizontalSpread =
                Arrays.stream(burst.particles())
                        .mapToDouble(particle -> Math.abs(burst.xAt(particle, time) - centerX))
                        .max()
                        .orElseThrow();
        double upwardSpread =
                Arrays.stream(burst.particles())
                        .mapToDouble(particle -> centerY - burst.yAt(particle, time))
                        .max()
                        .orElseThrow();

        // Then
        assertEquals(70, burst.particles().length);
        assertTrue(horizontalSpread > 70);
        assertTrue(upwardSpread > 70);
    }

    @Test
    public void
            givenAnUpwardBurst_whenGravityPullsDown_thenEvenTheHighestPiecePassesTheScreenBottom() {
        // Given
        int centerY = 380;
        int screenBottom = 880;
        var burst = GoalConfetti.launch(196, centerY, 360, 340, screenBottom, 1f, new int[] {1, 2});
        var highest = burst.particles()[0];
        for (var particle : burst.particles()) {
            if (particle.velocityY() < highest.velocityY()) {
                highest = particle;
            }
        }

        // When
        float peak = burst.yAt(highest, 0.2f);
        float falling = burst.yAt(highest, 0.7f);

        // Then
        assertTrue(peak < centerY);
        assertTrue(falling > centerY);
        for (var particle : burst.particles()) {
            assertTrue(burst.yAt(particle, 1f) - particle.size() * 1.5f > screenBottom);
        }
    }
}
