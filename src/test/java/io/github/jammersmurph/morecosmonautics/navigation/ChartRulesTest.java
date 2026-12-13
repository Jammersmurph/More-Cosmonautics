package io.github.jammersmurph.morecosmonautics.navigation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChartRulesTest {
    @Test
    void recognizesActualRegisteredHologramBlockRatherThanItsDisplayName() {
        assertTrue(ChartRules.isHologramTable("rocketnautics:hologram_block"));
        assertFalse(ChartRules.isHologramTable("rocketnautics:hologram_table"));
        assertFalse(ChartRules.isHologramTable("minecraft:crafting_table"));
        assertFalse(ChartRules.isHologramTable("other:hologram_block"));
        assertFalse(ChartRules.isHologramTable(null));
    }

    @Test
    void acceptsSignedWholeCoordinatesIncludingBorders() {
        for (String value : new String[]{"0", "-1", "1234", "-29999984", "29999984"}) {
            assertTrue(ChartRules.coordinate(value).isPresent(), value);
        }
    }

    @Test
    void rejectsPartialMalformedOverflowAndOutOfBoundsInput() {
        for (String value : new String[]{"", "-", "1.5", "1e3", "1 2", " 12",
                "29999985", "-29999985", "2147483648", "-2147483648"}) {
            assertTrue(ChartRules.coordinate(value).isEmpty(), value);
        }
    }

    @Test
    void recordedHeightComesFromServerSetting() {
        assertEquals(1000, ChartRules.arrival(10, -30, 1000).getY());
        assertEquals(800, ChartRules.arrival(10, -30, 800).getY());
        assertEquals(10, ChartRules.arrival(10, -30, 800).getX());
        assertEquals(-30, ChartRules.arrival(10, -30, 800).getZ());
        assertThrows(IllegalArgumentException.class, () -> ChartRules.arrival(Integer.MIN_VALUE, 0, 1000));
        assertThrows(IllegalArgumentException.class, () -> ChartRules.arrival(0, 0, 2032));
        assertThrows(IllegalArgumentException.class, () -> ChartRules.arrival(0, 0, 0));
    }

    @Test
    void pointIdentityIsStableButDistinguishesCoordinatesHeightAndDatapackDimensions() {
        var moon = ChartRules.pointId("rocketnautics:moon", 0, 1000, 0);
        assertEquals(moon, ChartRules.pointId("rocketnautics:moon", 0, 1000, 0));
        assertNotEquals(moon, ChartRules.pointId("my_planets:io", 0, 1000, 0));
        assertNotEquals(moon, ChartRules.pointId("rocketnautics:moon", 1, 1000, 0));
        assertNotEquals(moon, ChartRules.pointId("rocketnautics:moon", 0, 1000, 1));
        assertNotEquals(moon, ChartRules.pointId("rocketnautics:moon", 0, 900, 0));
    }

    @Test
    void navigationConfigDefaultsToOneThousand() {
        assertEquals(1000, NavigationSettings.CHART_ARRIVAL_HEIGHT.getDefault());
        assertSame(NavigationSettings.CHART_ARRIVAL_HEIGHT,
                NavigationSettings.SPEC.getValues().get("chartArrivalHeight"));
    }

    @Test
    void obsoleteTravelOptionsAreAbsentButUsefulSettingsRemain() {
        for (String key : java.util.List.of("deepSpaceTravelTimescale", "spaceShipThrustMultiplier",
                "deepSpaceDistanceCompression", "offCourseShipSpeedLimit", "deepSpaceShipHeightLimit")) {
            assertNull(NavigationSettings.SPEC.getValues().get(key));
        }
        assertEquals(false, NavigationSettings.DISABLE_JETPACK.getDefault());
        assertTrue(NavigationSettings.LIMIT_PLANETARY_GRAVITY_RANGE.getDefault());
        assertNull(NavigationSettings.SPEC.getValues().get("responsiveShipEngines"));
        assertNull(NavigationSettings.SPEC.getValues().get("enableEmergencyOrbitBrake"));
        assertTrue(NavigationSettings.ENABLE_ORBITAL_BRAKE_RECIPE.getDefault());
        assertEquals(4, NavigationSettings.SPEC.getValues().size());
    }
}
