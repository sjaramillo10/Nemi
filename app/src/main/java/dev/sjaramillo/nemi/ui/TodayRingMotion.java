package dev.sjaramillo.nemi.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.PathInterpolator;

final class TodayRingMotion {
    private static final int DURATION_MS = 300;

    private final View host;
    private final TodayProgress progress;
    private final Runnable wake;
    private ValueAnimator animator;
    private float nextFrame;

    TodayRingMotion(View host, TodayProgress progress) {
        this.host = host;
        this.progress = progress;
        nextFrame = progress.displayed();
        wake = host::invalidate;
    }

    void update(HomeUiState state) {
        float target = state.progress();
        if (!state.todayLoaded() && state.date().equals(progress.date())) {
            target = progress.displayed();
        }
        if (progress.update(state.date(), target)) {
            cancelAnimation();
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            showTarget();
        }
    }

    void pause(boolean leadInOnReturn) {
        cancelAnimation();
        progress.pause(leadInOnReturn);
    }

    void onFrame(HomeScreen screen, boolean visible) {
        if (!visible) {
            pause(false);
            return;
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            showTarget();
        } else {
            progress.present(nextFrame);
        }
        screen.showProgress(progress.displayed());
        if (animator != null || progress.displayed() == progress.target()) {
            return;
        }
        long delay = progress.delay(SystemClock.uptimeMillis());
        host.removeCallbacks(wake);
        if (delay > 0) {
            host.postDelayed(wake, delay);
        } else {
            animate();
        }
    }

    private void showTarget() {
        cancelAnimation();
        nextFrame = progress.target();
        progress.present(nextFrame);
    }

    private void animate() {
        var fill = ValueAnimator.ofFloat(progress.displayed(), progress.target());
        animator = fill;
        fill.setDuration(DURATION_MS);
        fill.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
        fill.addUpdateListener(frame -> {
            nextFrame = (float) frame.getAnimatedValue();
            host.invalidate();
        });
        fill.addListener(
                new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (animator == animation) {
                            animator = null;
                        }
                    }
                });
        fill.start();
    }

    private void cancelAnimation() {
        host.removeCallbacks(wake);
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        nextFrame = progress.displayed();
    }
}
