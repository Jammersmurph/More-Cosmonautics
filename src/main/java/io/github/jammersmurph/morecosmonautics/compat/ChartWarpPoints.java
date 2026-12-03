package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.navigation.ChartRules;
import io.github.jammersmurph.morecosmonautics.navigation.PlanetOption;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Optional CosmoWarp bridge. Uses its public point API and registered components. */
public final class ChartWarpPoints {
    private ChartWarpPoints() {}

    public static boolean isMedium(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return !stack.isEmpty() && id.getNamespace().equals("cosmowarp")
                && (id.getPath().equals("warp_crystal") || id.getPath().equals("memory_card"));
    }

    @SuppressWarnings("unchecked")
    private static <T> DataComponentType<T> component(String name) {
        var type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("cosmowarp", name));
        if (type == null) {
            throw new IllegalStateException("Missing CosmoWarp component: " + name);
        }
        return (DataComponentType<T>) type;
    }

    /** Returns a modified copy; failures never partially mutate the player's item. */
    public static ItemStack record(ItemStack original, PlanetOption planet, BlockPos arrival)
            throws ReflectiveOperationException {
        if (!isMedium(original) || original.getCount() != 1) {
            throw new IllegalArgumentException("A single warp crystal or memory card is required");
        }
        DataComponentType<List<Object>> pointsType = component("warp_points");
        DataComponentType<UUID> selectedType = component("selected_warp_point");
        List<Object> points = new ArrayList<>(original.getOrDefault(pointsType, List.of()));
        Class<?> pointClass = Class.forName("dev.waco0311.cosmowarp.data.WarpPoint");
        var dimension = ResourceKey.create(Registries.DIMENSION, planet.dimension());
        UUID selected = null;
        for (Object point : points) {
            if (dimension.equals(pointClass.getMethod("dimension").invoke(point))
                    && arrival.equals(pointClass.getMethod("pos").invoke(point))) {
                selected = (UUID) pointClass.getMethod("id").invoke(point);
                break;
            }
        }
        if (selected == null) {
            if (BuiltInRegistries.ITEM.getKey(original.getItem()).getPath().equals("memory_card")) {
                Object value = Class.forName("dev.waco0311.cosmowarp.Config")
                        .getField("MEMORY_CARD_CAPACITY").get(null);
                int capacity = (int) value.getClass().getMethod("get").invoke(value);
                if (points.size() >= capacity) {
                    return ItemStack.EMPTY; // Native capacity: do not overwrite or bypass it.
                }
            }
            selected = ChartRules.pointId(planet.dimension().toString(),
                    arrival.getX(), arrival.getY(), arrival.getZ());
            Object point = pointClass.getConstructor(UUID.class, String.class, ResourceKey.class, BlockPos.class)
                    .newInstance(selected, planet.name() + " approach", dimension, arrival);
            points.add(point);
        }
        ItemStack result = original.copy();
        result.set(pointsType, List.copyOf(points));
        result.set(selectedType, selected);
        return result;
    }
}
