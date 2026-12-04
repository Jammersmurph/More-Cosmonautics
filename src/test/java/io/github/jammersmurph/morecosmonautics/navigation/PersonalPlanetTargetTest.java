package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PersonalPlanetTargetTest {
    @Test
    void targetsArePrivatePerPlayerAndNeverWriteShipCoursesOrWarpCoordinates() {
        var first = new CompoundTag();
        var second = new CompoundTag();
        first.putString("another_mod", "preserved");
        first.putString(CruiseCourse.KEY, "test:ship");
        var a = ResourceLocation.parse("test:a");
        var b = ResourceLocation.parse("test:b");
        PersonalPlanetTarget.write(first, Optional.of(a));
        PersonalPlanetTarget.write(second, Optional.of(b));
        assertEquals(Optional.of(a), PersonalPlanetTarget.read(first));
        assertEquals(Optional.of(b), PersonalPlanetTarget.read(second));
        assertEquals("test:ship", first.getString(CruiseCourse.KEY));
        assertEquals("preserved", first.getString("another_mod"));
        var cloned = new CompoundTag();
        PersonalPlanetTarget.write(cloned, PersonalPlanetTarget.read(first));
        assertEquals(Optional.of(a), PersonalPlanetTarget.read(cloned));
        PersonalPlanetTarget.write(first, Optional.empty());
        assertTrue(PersonalPlanetTarget.read(first).isEmpty());
        assertEquals(Optional.of(b), PersonalPlanetTarget.read(second));
    }

    @Test
    void missingMalformedAndOversizedTargetsDoNotInventWaypoints() {
        var data = new CompoundTag();
        assertTrue(PersonalPlanetTarget.read(data).isEmpty());
        data.putInt(PersonalPlanetTarget.KEY, 42);
        assertTrue(PersonalPlanetTarget.read(data).isEmpty());
        data.putString(PersonalPlanetTarget.KEY, "not a valid:planet");
        assertTrue(PersonalPlanetTarget.read(data).isEmpty());
        data.putString(PersonalPlanetTarget.KEY, "test:" + "a".repeat(300));
        assertTrue(PersonalPlanetTarget.read(data).isEmpty());
    }
}
