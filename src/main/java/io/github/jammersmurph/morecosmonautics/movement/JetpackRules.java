package io.github.jammersmurph.morecosmonautics.movement;

/** Registry identities, not translated names or other mods' similarly named equipment. */
public final class JetpackRules {
    public static final String ITEM = "rocketnautics:jetpack";
    public static final String RECIPE = "rocketnautics:crafting/equipment/jetpack";
    private JetpackRules() {}

    public static boolean isJetpack(String item) { return ITEM.equals(item); }
    public static boolean removeRecipe(boolean disabled, String recipe, String output) {
        return disabled && (RECIPE.equals(recipe) || isJetpack(output));
    }
}
