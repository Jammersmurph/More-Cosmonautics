package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JetpackRulesTest {
    @Test
    void toggleIsOptInAndBelongsToSyncedServerConfiguration() {
        assertFalse(NavigationSettings.DISABLE_JETPACK.getDefault());
        assertSame(NavigationSettings.DISABLE_JETPACK,
                NavigationSettings.SPEC.getValues().get("disableCosmonauticsJetpack"));
    }

    @Test
    void onlyTheActualCosmonauticsJetpackIsDisabled() {
        assertTrue(JetpackRules.isJetpack("rocketnautics:jetpack"));
        for (String id : new String[]{"other:jetpack", "create:copper_backtank",
                "rocketnautics:copper_leg_thrusters", "rocketnautics:space_helmet", "", null}) {
            assertFalse(JetpackRules.isJetpack(id));
        }
    }

    @Test
    void canonicalAndDatapackOutputRecipesAreRemovedButNotUnrelatedEquipment() {
        assertTrue(JetpackRules.removeRecipe(true, JetpackRules.RECIPE, ""));
        assertTrue(JetpackRules.removeRecipe(true, "custom:alternate_jetpack", JetpackRules.ITEM));
        assertFalse(JetpackRules.removeRecipe(true, "other:jetpack", "other:jetpack"));
        assertFalse(JetpackRules.removeRecipe(true, "rocketnautics:helmet", "rocketnautics:space_helmet"));
    }

    @Test
    void disabledToggleLeavesAllRecipesNative() {
        assertFalse(JetpackRules.removeRecipe(false, JetpackRules.RECIPE, JetpackRules.ITEM));
        assertFalse(JetpackRules.removeRecipe(false, "custom:alternate_jetpack", JetpackRules.ITEM));
    }
}
