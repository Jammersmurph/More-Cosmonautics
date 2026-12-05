package io.github.jammersmurph.morecosmonautics.navigation;

/** A double-click must finish two stationary clicks on the same body; dragging never plots. */
public final class ChartClickGesture {
    private String previous = "";
    private long previousTime;
    private double startX, startY;
    private boolean dragged;

    public void press(double x, double y) {
        startX = x;
        startY = y;
        dragged = false;
    }

    public void move(double x, double y) {
        if (Math.hypot(x - startX, y - startY) > 4) {
            dragged = true;
            previous = "";
        }
    }

    public boolean release(String body, double x, double y, long millis) {
        move(x, y);
        if (dragged || body == null) {
            previous = "";
            return false;
        }
        boolean doubleClick = body.equals(previous) && millis >= previousTime && millis - previousTime <= 350;
        previous = doubleClick ? "" : body;
        previousTime = millis;
        return doubleClick;
    }
}
