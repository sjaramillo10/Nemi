package dev.sjaramillo.nemi.ui;

/** Echoes Android's predictive Back motion for a screen layered over Home in one activity. */
final class ScreenTransition {
    // Use the stronger system Back-to-Home shrink so Home is distinct around the preview.
    private static final float MIN_PANEL_SCALE = 0.8f;
    private static final float PREVIEW_OFFSET = 0.035f;
    private static final float COMMIT_OFFSET = 0.085f;

    enum Phase {
        HOME,
        OPENING,
        OPEN,
        SWIPING,
        CANCELLING,
        CLOSING
    }

    // Offset is measured in signed screen widths, and preview controls the depth of both surfaces.
    record Frame(float offset, float preview, float opacity) {
        static final Frame REST = new Frame(0f, 0f, 1f);

        float panelScale() {
            return 1f - (1f - MIN_PANEL_SCALE) * preview;
        }

        Frame toward(Frame target, float progress) {
            return new Frame(
                    offset + (target.offset - offset) * progress,
                    preview + (target.preview - preview) * progress,
                    opacity + (target.opacity - opacity) * progress);
        }

        float distanceTo(Frame target) {
            return Math.max(
                    Math.abs(offset - target.offset),
                    Math.max(
                            Math.abs(preview - target.preview),
                            Math.abs(opacity - target.opacity)));
        }
    }

    private Phase phase;
    private Frame frame = Frame.REST;
    private Frame swipeStart;
    private int swipeDirection;
    private boolean gestureCommit;

    ScreenTransition(boolean screenOpen) {
        phase = screenOpen ? Phase.OPEN : Phase.HOME;
    }

    Phase phase() {
        return phase;
    }

    boolean coversHome() {
        return phase != Phase.HOME;
    }

    boolean saveOpenScreen() {
        // A committed Back should restore Home even if recreation interrupts the fade.
        return coversHome() && phase != Phase.CLOSING;
    }

    boolean canRebuild() {
        return phase == Phase.HOME || phase == Phase.OPEN;
    }

    boolean blocksScreenTouch() {
        return phase == Phase.SWIPING || phase == Phase.CANCELLING || phase == Phase.CLOSING;
    }

    boolean open(int direction) {
        if (coversHome()) {
            return false;
        }
        phase = Phase.OPENING;
        frame = new Frame(direction, 0f, 1f);
        return true;
    }

    boolean startBack(int direction) {
        if (!coversHome() || phase == Phase.CLOSING || phase == Phase.SWIPING) {
            return false;
        }
        phase = Phase.SWIPING;
        // A swipe can catch the screen mid-entry or while a cancelled swipe is settling.
        swipeStart = frame;
        swipeDirection = direction;
        return true;
    }

    void progressBack(float progress) {
        if (phase == Phase.SWIPING) {
            frame = swipeStart.toward(new Frame(swipeDirection * PREVIEW_OFFSET, 1f, 1f), progress);
        }
    }

    boolean cancelBack() {
        if (phase != Phase.SWIPING) {
            return false;
        }
        phase = Phase.CANCELLING;
        return true;
    }

    boolean close(int direction) {
        if (!coversHome() || phase == Phase.CLOSING) {
            return false;
        }
        gestureCommit = phase == Phase.SWIPING;
        if (!gestureCommit) {
            swipeDirection = direction;
        }
        phase = Phase.CLOSING;
        return true;
    }

    Frame destination() {
        if (phase != Phase.CLOSING) {
            return Frame.REST;
        }
        return gestureCommit
                ? new Frame(swipeDirection * COMMIT_OFFSET, 1f, 0f)
                : new Frame(swipeDirection, 0f, 1f);
    }

    Frame frame() {
        return frame;
    }

    void moveTo(Frame value) {
        frame = value;
    }

    void finish() {
        frame = Frame.REST;
        phase = saveOpenScreen() ? Phase.OPEN : Phase.HOME;
    }
}
