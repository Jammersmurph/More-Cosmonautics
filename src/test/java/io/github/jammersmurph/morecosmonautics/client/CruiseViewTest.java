package io.github.jammersmurph.morecosmonautics.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CruiseViewTest {
    public record Velocity(double getNormSq) {}

    @Test
    void stationaryOrInvalidMotionHasNoArrowHeading() {
        assertFalse(CruiseView.hasHeading(null));
        assertFalse(CruiseView.hasHeading(new Velocity(0)));
        assertFalse(CruiseView.hasHeading(new Velocity(Double.NaN)));
        assertFalse(CruiseView.hasHeading(new Velocity(Double.POSITIVE_INFINITY)));
        assertTrue(CruiseView.hasHeading(new Velocity(25)));
    }
}
