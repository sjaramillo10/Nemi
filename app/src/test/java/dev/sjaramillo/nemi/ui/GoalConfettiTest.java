package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.*;

import org.junit.Test;

public final class GoalConfettiTest {
    @Test
    public void givenTodayCardBounds_whenConfettiIsSprinkled_thenPiecesStartAcrossTheWholeCard() {
        // Given
        int left = 16;
        int top = 210;
        int right = 376;
        int bottom = 550;
        var occupied = new boolean[3][3];

        // When
        var particles = GoalConfetti.sprinkle(left, top, right, bottom, 2f, new int[] {1, 2});

        // Then
        for (var particle : particles) {
            assertTrue(particle.size() >= 6f && particle.size() <= 10f);
            assertTrue(particle.startX() >= left && particle.startX() < right);
            assertTrue(particle.startY() >= top && particle.startY() < bottom);
            int column = (int) ((particle.startX() - left) * 3 / (right - left));
            int row = (int) ((particle.startY() - top) * 3 / (bottom - top));
            occupied[row][column] = true;
        }
        for (boolean[] row : occupied) {
            for (boolean cell : row) {
                assertTrue(cell);
            }
        }
    }

    @Test
    public void givenConfettiSprinkledInTheCard_whenPiecesFall_thenTheyPassTheScreenBottom() {
        // Given
        int cardBottom = 540;
        int screenBottom = 880;
        var particles = GoalConfetti.sprinkle(16, 220, 376, cardBottom, 1f, new int[] {1, 2});

        // When
        for (var particle : particles) {
            float launch = particle.fallY(0f, screenBottom);
            float nearEnd = particle.fallY(0.98f, screenBottom);
            float end = particle.fallY(particle.progressAt(particle.end()), screenBottom);

            // Then
            assertEquals(particle.startY(), launch, 0f);
            assertTrue(nearEnd > cardBottom);
            assertTrue(end - particle.size() > screenBottom);
            assertTrue(particle.end() <= 1f);
        }
    }
}
