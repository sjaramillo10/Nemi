package dev.sjaramillo.nemi.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.Random;

/** A decorative burst over the Today card that falls through the Home screen. */
final class GoalConfetti extends Drawable {
    private static final int COLUMNS = 7;
    private static final int ROWS = 5;
    private static final int DURATION_MS = 1350;

    private final View screen;
    private final ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Particle[] particles;
    private float fraction;
    private int alpha = 255;

    GoalConfetti(View screen, Rect card, Palette colors) {
        this.screen = screen;
        setBounds(0, 0, screen.getWidth(), screen.getHeight());
        float density = screen.getResources().getDisplayMetrics().density;
        particles = sprinkle(card.left, card.top, card.right, card.bottom, density,
                new int[] {colors.accent(), colors.bar(), 0xFFD99A39, 0xFFE17E79});
        animator.setDuration(DURATION_MS);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(frame -> {
            fraction = (float) frame.getAnimatedValue();
            invalidateSelf();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                screen.getOverlay().remove(GoalConfetti.this);
            }
        });
    }

    void start() {
        screen.getOverlay().add(this);
        animator.start();
    }

    void stop() {
        animator.cancel();
    }

    @Override public void draw(Canvas canvas) {
        int checkpoint = canvas.save();
        var bounds = getBounds();
        canvas.clipRect(bounds);
        for (int index = 0; index < particles.length; index++) {
            Particle particle = particles[index];
            float progress = particle.progressAt(fraction);
            if (progress <= 0f || progress >= 1f) {
                continue;
            }
            float size = particle.size();
            float x = particle.startX() + particle.drift() * progress
                    + (float) Math.sin(progress * 2 * Math.PI) * size * 2;
            // Keep sideways drift inside the window so pieces leave through the bottom.
            x = Math.max(size, Math.min(x, bounds.width() - size));
            float y = particle.fallY(progress, bounds.bottom);
            paint.setColor(particle.color());
            paint.setAlpha(Math.round(alpha * Math.min(1f, progress * 15f)));
            if (index % 3 == 0) {
                canvas.drawCircle(x, y, size * 0.75f, paint);
            } else {
                int rotation = canvas.save();
                canvas.rotate(index * 31 + particle.spin() * progress, x, y);
                canvas.drawRect(x - size * 0.55f, y - size, x + size * 0.55f, y + size, paint);
                canvas.restoreToCount(rotation);
            }
        }
        canvas.restoreToCount(checkpoint);
    }

    @Override public void setAlpha(int value) {
        alpha = value;
        invalidateSelf();
    }

    @Override public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
        invalidateSelf();
    }

    @Override @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    static Particle[] sprinkle(float left, float top, float right, float bottom, float density,
            int[] colors) {
        var random = new Random(0);
        var particles = new Particle[ROWS * COLUMNS];
        float columnWidth = (right - left) / COLUMNS;
        float rowHeight = (bottom - top) / ROWS;
        for (int index = 0; index < particles.length; index++) {
            float column = index % COLUMNS + 0.12f + random.nextFloat() * 0.76f;
            float row = index / COLUMNS + 0.12f + random.nextFloat() * 0.76f;
            particles[index] = new Particle(left + column * columnWidth, top + row * rowHeight,
                    density * (random.nextFloat() - 0.5f) * 64,
                    density * (3f + random.nextFloat() * 2f),
                    random.nextFloat() * 0.16f, 0.84f + random.nextFloat() * 0.16f,
                    120 + random.nextInt(240), colors[index % colors.length]);
        }
        return particles;
    }

    record Particle(float startX, float startY, float drift, float size, float start, float end,
            int spin, int color) {
        float progressAt(float fraction) {
            return (fraction - start) / (end - start);
        }

        float fallY(float progress, float bottom) {
            float distance = bottom + size * 1.5f - startY;
            return startY + distance * progress * (0.35f + 0.65f * progress);
        }
    }
}
