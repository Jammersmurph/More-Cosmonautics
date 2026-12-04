package io.github.jammersmurph.morecosmonautics.navigation;

/** A gesture belongs either to the map or to inventory handling, never both. */
public final class MapPointerCapture {
    private int button = -1;

    public boolean begin(boolean insideMap, boolean carryingItem, int pressedButton) {
        clear();
        if (!insideMap || carryingItem || (pressedButton != 0 && pressedButton != 1)) return false;
        button = pressedButton;
        return true;
    }

    public boolean owns(int eventButton) { return button >= 0 && button == eventButton; }
    public boolean pans(int eventButton) { return button == 0 && eventButton == 0; }

    public boolean release(int releasedButton) {
        if (!owns(releasedButton)) return false;
        clear();
        return true;
    }

    public void clear() { button = -1; }
}
