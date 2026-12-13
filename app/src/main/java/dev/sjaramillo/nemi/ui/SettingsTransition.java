package dev.sjaramillo.nemi.ui;

/** Settings position in signed screen widths, with zero meaning fully open. */
final class SettingsTransition {
    enum Phase { HOME, OPENING, SETTINGS, SWIPING, CANCELLING, CLOSING }

    private Phase phase;
    private float offset;
    private float swipeStart;
    private int swipeDirection;

    SettingsTransition(boolean settingsOpen) {
        phase = settingsOpen ? Phase.SETTINGS : Phase.HOME;
    }

    Phase phase() {
        return phase;
    }

    boolean coversHome() {
        return phase != Phase.HOME;
    }

    boolean saveSettings() {
        return coversHome() && phase != Phase.CLOSING;
    }

    boolean canRebuild() {
        return phase == Phase.HOME || phase == Phase.SETTINGS;
    }

    boolean blocksSettingsTouch() {
        return phase == Phase.SWIPING || phase == Phase.CANCELLING || phase == Phase.CLOSING;
    }

    boolean open(int direction) {
        if (coversHome()) {
            return false;
        }
        phase = Phase.OPENING;
        offset = direction;
        return true;
    }

    boolean startBack(int direction) {
        if (!coversHome() || phase == Phase.CLOSING || phase == Phase.SWIPING) {
            return false;
        }
        phase = Phase.SWIPING;
        swipeStart = offset;
        swipeDirection = direction;
        return true;
    }

    void progressBack(float progress) {
        if (phase == Phase.SWIPING) {
            offset = swipeStart + (swipeDirection - swipeStart) * progress;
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
        if (phase != Phase.SWIPING) {
            swipeDirection = direction;
        }
        phase = Phase.CLOSING;
        return true;
    }

    float destination() {
        return phase == Phase.CLOSING ? swipeDirection : 0;
    }

    float offset() {
        return offset;
    }

    void moveTo(float value) {
        offset = value;
    }

    void finish() {
        offset = 0;
        phase = saveSettings() ? Phase.SETTINGS : Phase.HOME;
    }
}
