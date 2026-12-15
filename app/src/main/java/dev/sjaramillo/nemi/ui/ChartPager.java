package dev.sjaramillo.nemi.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.EdgeEffect;
import android.widget.FrameLayout;
import java.time.LocalDate;
import java.util.function.IntFunction;

final class ChartPager extends FrameLayout {
    record Page(LocalDate date, View view, View touchTarget, ChartBars bars) {}

    private final IntFunction<Page> preview;
    private final Runnable previous;
    private final Runnable next;
    private final ViewConfiguration configuration;
    private final EdgeEffect endEdge;
    private final Rect hit = new Rect();
    private Page current;
    private Page incoming;
    private Page deferred;
    private LocalDate outgoingDate;
    private ValueAnimator settle;
    private VelocityTracker velocity;
    private float downX;
    private float downY;
    private float offset;
    private float edgePull;
    private int direction;
    private boolean canGoNext;
    private boolean tracking;
    private boolean dragging;

    ChartPager(View owner, IntFunction<Page> preview, Runnable previous, Runnable next) {
        super(owner.getContext());
        this.preview = preview;
        this.previous = previous;
        this.next = next;
        configuration = ViewConfiguration.get(getContext());
        endEdge = new EdgeEffect(getContext());
        setWillNotDraw(false);
    }

    void setCanGoNext(boolean canGoNext) {
        this.canGoNext = canGoNext;
    }

    void setPage(Page page) {
        if (dragging || settle != null) {
            deferred = page;
            return;
        }
        // An unrelated state update can still carry the old date while SQLite loads the new page.
        if (page.date().equals(outgoingDate)) return;
        if (current != null && !page.date().equals(current.date())) endEdge.finish();
        boolean fill = outgoingDate != null && page.date().equals(current.date());
        outgoingDate = null;
        removeAllViews();
        current = page;
        addView(
                page.view(),
                new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        if (fill) page.bars().fill();
    }

    boolean isWaitingFor(LocalDate date) {
        return outgoingDate != null && current.date().equals(date);
    }

    void navigate(int step) {
        if (!canNavigate(step) || dragging || settle != null || outgoingDate != null) return;
        endEdge.finish();
        if (current == null || getWidth() == 0 || !ValueAnimator.areAnimatorsEnabled()) {
            action(step).run();
            return;
        }
        prepare(step);
        settle(step);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (velocity != null) velocity.addMovement(event);
        boolean handled = super.dispatchTouchEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_UP
                || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            stopTracking();
        }
        return handled;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (settle != null || outgoingDate != null) return true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> startTracking(event);
            case MotionEvent.ACTION_MOVE -> {
                if (startDrag(event)) return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN -> stopTracking();
            default -> {}
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                return tracking || settle != null || outgoingDate != null;
            }
            case MotionEvent.ACTION_MOVE -> {
                if (dragging) dragTo(event);
                else startDrag(event);
            }
            case MotionEvent.ACTION_UP -> {
                if (dragging) {
                    if (incoming == null) releaseEdge();
                    else {
                        velocity.computeCurrentVelocity(1000);
                        int step =
                                shouldAdvance(
                                                offset,
                                                velocity.getXVelocity(),
                                                direction,
                                                configuration.getScaledMinimumFlingVelocity() * 4f)
                                        ? direction
                                        : 0;
                        settle(step);
                    }
                }
            }
            case MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                if (dragging) {
                    if (incoming == null) releaseEdge();
                    else settle(0);
                }
                stopTracking();
            }
            default -> {}
        }
        return true;
    }

    static boolean shouldAdvance(float offset, float velocity, int direction, float minVelocity) {
        float distance = -direction * offset;
        return distance >= 0.30f || (distance >= 0.08f && -direction * velocity >= minVelocity);
    }

    private void startTracking(MotionEvent event) {
        stopTracking();
        if (current == null || settle != null || outgoingDate != null) return;
        View target = current.touchTarget();
        if (target == null || target.canScrollHorizontally(-1) || target.canScrollHorizontally(1)) {
            return;
        }
        hit.set(0, 0, target.getWidth(), target.getHeight());
        offsetDescendantRectToMyCoords(target, hit);
        if (!hit.contains((int) event.getX(), (int) event.getY())) return;
        downX = event.getX();
        downY = event.getY();
        tracking = true;
        velocity = VelocityTracker.obtain();
        velocity.addMovement(event);
    }

    private boolean startDrag(MotionEvent event) {
        if (!tracking) return false;
        float x = event.getX() - downX;
        float y = event.getY() - downY;
        int slop = configuration.getScaledTouchSlop();
        if (Math.abs(y) > slop && Math.abs(y) >= Math.abs(x)) {
            stopTracking();
            return false;
        }
        if (Math.abs(x) <= slop || Math.abs(x) <= Math.abs(y)) return false;
        int step = x < 0 ? 1 : -1;
        dragging = true;
        getParent().requestDisallowInterceptTouchEvent(true);
        endEdge.finish();
        edgePull = 0;
        if (canNavigate(step)) prepare(step);
        dragTo(event);
        return true;
    }

    private void dragTo(MotionEvent event) {
        float distance = event.getX() - downX;
        if (incoming == null) {
            if (distance > configuration.getScaledTouchSlop()) {
                endEdge.finish();
                prepare(-1);
            } else {
                float pull = endPull(distance, getWidth());
                float displacement = Math.max(0, Math.min(1, event.getY() / getHeight()));
                endEdge.onPullDistance(pull - edgePull, displacement);
                edgePull = pull;
                invalidate();
                return;
            }
        }
        float progress = Math.max(0, Math.min(1, -direction * distance / getWidth()));
        position(-direction * progress);
    }

    static float endPull(float distance, int width) {
        return Math.max(0, Math.min(1, -distance / width));
    }

    private void releaseEdge() {
        dragging = false;
        endEdge.onRelease();
        if (deferred != null) setPage(deferred);
        deferred = null;
        invalidate();
    }

    @Override
    public void draw(Canvas canvas) {
        super.draw(canvas);
        if (endEdge.isFinished()) return;
        // EdgeEffect draws a top edge. Rotate it onto the right edge of the chart.
        int saved = canvas.save();
        canvas.translate(getWidth(), 0);
        canvas.rotate(90);
        endEdge.setSize(getHeight(), getWidth());
        boolean animating = endEdge.draw(canvas);
        canvas.restoreToCount(saved);
        if (animating) postInvalidateOnAnimation();
    }

    private void stopTracking() {
        tracking = false;
        if (velocity != null) {
            velocity.recycle();
            velocity = null;
        }
    }

    private boolean canNavigate(int step) {
        return step < 0 || canGoNext;
    }

    private Runnable action(int step) {
        return step < 0 ? previous : next;
    }

    private void prepare(int step) {
        direction = step;
        incoming = preview.apply(step);
        incoming.view()
                .setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addView(
                incoming.view(),
                new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        position(0);
    }

    private void position(float fraction) {
        offset = fraction;
        current.view().setTranslationX(fraction * getWidth());
        incoming.view().setTranslationX((fraction + direction) * getWidth());
    }

    private void settle(int step) {
        dragging = false;
        if (!ValueAnimator.areAnimatorsEnabled()) {
            finish(step);
            return;
        }
        settle = ValueAnimator.ofFloat(offset, -step);
        settle.setDuration(220);
        settle.setInterpolator(new DecelerateInterpolator(1.7f));
        settle.addUpdateListener(animation -> position((float) animation.getAnimatedValue()));
        settle.addListener(
                new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        finish(step);
                    }
                });
        settle.start();
    }

    private void finish(int step) {
        settle = null;
        if (step == 0) {
            position(0);
            removeView(incoming.view());
            incoming = null;
            if (deferred != null) setPage(deferred);
            deferred = null;
            return;
        }
        outgoingDate = current.date();
        removeView(current.view());
        current = incoming;
        incoming = null;
        deferred = null;
        current.view().setTranslationX(0);
        current.view().getLayoutParams().height = LayoutParams.WRAP_CONTENT;
        requestLayout();
        action(step).run();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (settle != null) {
            settle.removeAllListeners();
            settle.cancel();
            settle = null;
        }
        dragging = false;
        if (incoming != null) finish(0);
        endEdge.finish();
        stopTracking();
        super.onDetachedFromWindow();
    }
}
