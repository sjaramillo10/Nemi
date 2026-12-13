package dev.sjaramillo.nemi.ui;

import static dev.sjaramillo.nemi.ui.AppComponents.dp;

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
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import java.util.Random;

/** A decorative burst that stays inside the Today card. */
final class GoalConfetti extends Drawable {
    private static final int PARTICLE_COUNT = 20;
    private static final int DURATION_MS = 650;

    private final ViewGroup card;
    private final ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Particle[] particles = new Particle[PARTICLE_COUNT];
    private final Rect ring = new Rect();
    private final float fall;
    private float fraction;
    private int alpha = 255;

    GoalConfetti(ViewGroup card, View ringView, Palette colors) {
        this.card = card;
        ringView.getDrawingRect(ring);
        card.offsetDescendantRectToMyCoords(ringView, ring);
        setBounds(0, 0, card.getWidth(), card.getHeight());
        var context = card.getContext();
        fall = dp(context, 36);
        var random = new Random(0);
        int[] palette = {colors.accent(), colors.bar(), 0xFFD99A39, 0xFFE17E79};
        for (int index = 0; index < particles.length; index++) {
            double angle = 2 * Math.PI * (index + random.nextFloat() * 0.7f) / particles.length;
            particles[index] = new Particle((float) Math.cos(angle), (float) Math.sin(angle),
                    dp(context, 18 + random.nextInt(27)), dp(context, 2 + random.nextInt(2)),
                    120 + random.nextInt(200), palette[index % palette.length]);
        }
        animator.setDuration(DURATION_MS);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(frame -> {
            fraction = (float) frame.getAnimatedValue();
            invalidateSelf();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                card.getOverlay().remove(GoalConfetti.this);
            }
        });
    }

    void start() {
        card.getOverlay().add(this);
        animator.start();
    }

    void stop() {
        animator.cancel();
    }

    @Override public void draw(Canvas canvas) {
        float remaining = 1f - fraction;
        float expansion = 1f - remaining * remaining;
        float drop = fall * fraction * fraction;
        float radius = ring.width() * 0.41f;
        int opacity = Math.round(alpha * Math.min(1, remaining * 2.5f));
        int checkpoint = canvas.save();
        canvas.clipRect(getBounds());
        for (int index = 0; index < particles.length; index++) {
            Particle particle = particles[index];
            float distance = radius + particle.travel() * expansion;
            float x = ring.exactCenterX() + particle.xDirection() * distance;
            float y = ring.exactCenterY() + particle.yDirection() * distance + drop;
            float size = particle.size();
            paint.setColor(particle.color());
            paint.setAlpha(opacity);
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

    private record Particle(float xDirection, float yDirection, float travel, float size,
            int spin, int color) {}
}
