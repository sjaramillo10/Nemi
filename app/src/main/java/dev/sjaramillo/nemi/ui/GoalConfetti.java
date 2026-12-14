package dev.sjaramillo.nemi.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.Random;

/** A burst from the Today ring that falls through the Home screen. */
final class GoalConfetti extends Drawable {
    private static final int PARTICLE_COUNT = 70;
    private static final int DURATION_MS = 1550;

    private final View screen;
    private final ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Burst burst;
    private float fraction;
    private int alpha = 255;

    GoalConfetti(
            View screen,
            float centerX,
            float centerY,
            int cardWidth,
            int cardHeight,
            Palette colors) {
        this.screen = screen;
        setBounds(0, 0, screen.getWidth(), screen.getHeight());
        float density = screen.getResources().getDisplayMetrics().density;
        burst =
                launch(
                        centerX,
                        centerY,
                        cardWidth,
                        cardHeight,
                        screen.getHeight(),
                        density,
                        new int[] {colors.accent(), colors.bar(), 0xFFD99A39, 0xFFE17E79});
        animator.setDuration(DURATION_MS);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(frame -> {
            fraction = (float) frame.getAnimatedValue();
            invalidateSelf();
        });
        animator.addListener(
                new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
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

    @Override
    public void draw(Canvas canvas) {
        int checkpoint = canvas.save();
        var bounds = getBounds();
        canvas.clipRect(bounds);
        for (int index = 0; index < burst.particles().length; index++) {
            Particle particle = burst.particles()[index];
            float y = burst.yAt(particle, fraction);
            if (y - particle.size() * 1.5f >= bounds.bottom) {
                continue;
            }
            float size = particle.size();
            float x =
                    Math.max(size, Math.min(burst.xAt(particle, fraction), bounds.width() - size));
            paint.setColor(particle.color());
            paint.setAlpha(Math.round(alpha * Math.min(1f, fraction * 28f)));
            if (index % 3 == 0) {
                canvas.drawCircle(x, y, size * 0.75f, paint);
            } else {
                int rotation = canvas.save();
                canvas.rotate(index * 31 + particle.spin() * fraction, x, y);
                canvas.drawRect(x - size * 0.55f, y - size, x + size * 0.55f, y + size, paint);
                canvas.restoreToCount(rotation);
            }
        }
        canvas.restoreToCount(checkpoint);
    }

    @Override
    public void setAlpha(int value) {
        alpha = value;
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    static Burst launch(
            float centerX,
            float centerY,
            float cardWidth,
            float cardHeight,
            float screenBottom,
            float density,
            int[] colors) {
        var random = new Random(0);
        var particles = new Particle[PARTICLE_COUNT];
        float strongestUpwardVelocity = 0f;
        for (int index = 0; index < particles.length; index++) {
            double angle = 2 * Math.PI * (index + random.nextFloat() * 0.75f) / particles.length;
            float speed = 0.55f + random.nextFloat() * 0.45f;
            float travelX = (float) Math.cos(angle) * cardWidth * 0.46f * speed;
            float velocityY = (float) Math.sin(angle) * cardHeight * 3f * speed;
            strongestUpwardVelocity = Math.max(strongestUpwardVelocity, -velocityY);
            particles[index] =
                    new Particle(
                            travelX,
                            velocityY,
                            density * (3f + random.nextFloat() * 2f),
                            120 + random.nextInt(240),
                            colors[index % colors.length]);
        }
        // With time normalized to one, this drop carries even the highest piece past the bottom.
        float gravity = screenBottom - centerY + strongestUpwardVelocity + density * 8f;
        return new Burst(centerX, centerY, gravity, particles);
    }

    record Burst(float centerX, float centerY, float gravity, Particle[] particles) {
        float xAt(Particle particle, float time) {
            // Accelerate the initial spread without sending pieces past the sides of the card.
            float expansion = 1f - (float) Math.pow(1f - time, 6.5);
            return centerX + particle.travelX() * expansion;
        }

        float yAt(Particle particle, float time) {
            return centerY + particle.velocityY() * time + gravity * time * time;
        }
    }

    record Particle(float travelX, float velocityY, float size, int spin, int color) {}
}
