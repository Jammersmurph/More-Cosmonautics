package io.github.jammersmurph.morecosmonautics.movement;

/** Per-position ownership of automatic time compression, independent of game APIs. */
public final class TravelTimeControl {
    private boolean initialized;
    private boolean overridden;
    private boolean internalChange;
    private int lastApplied = 1;

    public boolean isOverridden() {
        return overridden;
    }

    public int effective(int current, int configured, boolean interplanetary) {
        if ((!initialized && current != 1) || (initialized && current != lastApplied)) {
            overridden = true;
        }
        initialized = true;
        if (overridden) {
            return current;
        }
        lastApplied = interplanetary ? TravelTimeScale.clamp(configured) : 1;
        return lastApplied;
    }

    /** Native commands, including /rn reset or /rn timescale 1, relinquish ownership. */
    public void externalChange() {
        if (!internalChange) {
            overridden = true;
        }
    }

    public void beginInternalChange() {
        internalChange = true;
    }

    public void endInternalChange() {
        internalChange = false;
    }
}
