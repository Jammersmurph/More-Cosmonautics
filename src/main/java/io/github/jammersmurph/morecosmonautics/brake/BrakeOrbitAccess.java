package io.github.jammersmurph.morecosmonautics.brake;

import dev.devce.rocketnautics.shaded.orekit.orbits.KeplerianOrbit;

public interface BrakeOrbitAccess {
    KeplerianOrbit morecosmonautics$brakeOrbit();
    void morecosmonautics$brakeOrbit(KeplerianOrbit orbit);
}
