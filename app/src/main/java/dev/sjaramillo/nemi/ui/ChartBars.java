package dev.sjaramillo.nemi.ui;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import java.util.ArrayList;
import java.util.List;

final class ChartBars {
    private final List<View> plots = new ArrayList<>();
    private float fraction = 1;

    void add(View plot) {
        plots.add(plot);
    }

    float fraction() {
        return fraction;
    }

    void fill() {
        if (plots.isEmpty() || !ValueAnimator.areAnimatorsEnabled()) return;
        fraction = 0;
        var animation = ValueAnimator.ofFloat(0, 1);
        animation.setDuration(300);
        animation.setInterpolator(new DecelerateInterpolator());
        animation.addUpdateListener(frame -> {
            fraction = (float) frame.getAnimatedValue();
            plots.forEach(View::invalidate);
        });
        animation.start();
    }
}
