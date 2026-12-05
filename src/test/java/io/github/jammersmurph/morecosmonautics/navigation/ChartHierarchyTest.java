package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChartHierarchyTest {
    private static StarMapBody body(String name, String parent) {
        return new StarMapBody(name, parent, null, false, new StarMapBody.Point(0, 0, 0), List.of());
    }

    @Test
    void overviewIncludesPlanetsMoonsAndNestedMoons() {
        var bodies = List.of(body("sun", ""), body("earth", "sun"), body("moon", "earth"),
                body("submoon", "moon"), body("mars", "sun"), body("otherStar", ""));
        assertEquals(Set.of("sun", "earth", "moon", "submoon", "mars"), ChartHierarchy.members(bodies, "sun"));
        assertEquals(Set.of("earth", "moon", "submoon"), ChartHierarchy.members(bodies, "earth"));
    }

    @Test
    void cyclicAndUnknownParentsCannotHangOrAbsorbOtherSystems() {
        var bodies = List.of(body("earth", "moon"), body("moon", "earth"), body("unrelated", "missing"));
        assertEquals(Set.of("earth", "moon"), ChartHierarchy.members(bodies, "earth"));
        assertEquals(Set.of("absent"), ChartHierarchy.members(bodies, "absent"));
    }
}
