package io.github.jammersmurph.morecosmonautics.worlds;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

/** Real 1.21.1 codecs and noise sampling, without starting a server or touching a save. */
class WorldsDatapackTest {
    private static final String NS = "morecosmonautics_worlds";
    private static final List<String> WORLDS = List.of("venus", "nacre", "cinder", "aster", "vesper", "ferrum");
    private static final Map<String, JsonElement> FILES = new HashMap<>();
    private static final Map<ResourceKey<?>, HolderLookup.RegistryLookup<?>> LOOKUPS = new HashMap<>();
    private static HolderLookup.Provider provider;

    @BeforeAll
    static void loadRegistries() throws Exception {
        SharedConstants.tryDetectVersion();
        // Bootstrap touches NeoForge feature flags, which normally read the mod list.
        // An empty list keeps this a loader-free data/codec test.
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        try (var zip = new ZipFile(Path.of(System.getProperty("worldsDatapack")).toFile())) {
            for (var entry : zip.stream().filter(e -> e.getName().endsWith(".json")
                    || e.getName().equals("pack.mcmeta")).toList()) {
                try (var reader = new InputStreamReader(zip.getInputStream(entry), java.nio.charset.StandardCharsets.UTF_8)) {
                    FILES.put(entry.getName(), JsonParser.parseReader(reader));
                }
            }
        }
        provider = VanillaRegistries.createLookup();
        for (var key : provider.listRegistries().toList()) {
            addVanillaLookup(key);
        }
        // VanillaRegistries also exposes built-in registries, including blocks,
        // particles and generator codecs, through its serialization context.
        load(Registries.NOISE, "worldgen/noise", NormalNoise.NoiseParameters.DIRECT_CODEC);
        load(Registries.CONFIGURED_FEATURE, "worldgen/configured_feature", ConfiguredFeature.DIRECT_CODEC);
        load(Registries.PLACED_FEATURE, "worldgen/placed_feature", PlacedFeature.DIRECT_CODEC);
        load(Registries.BIOME, "worldgen/biome", Biome.DIRECT_CODEC);
        load(Registries.NOISE_SETTINGS, "worldgen/noise_settings", NoiseGeneratorSettings.DIRECT_CODEC);
        load(Registries.DIMENSION_TYPE, "dimension_type", DimensionType.DIRECT_CODEC);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addVanillaLookup(ResourceKey<? extends Registry<?>> key) {
        LOOKUPS.put(key, provider.lookupOrThrow((ResourceKey) key));
    }

    private static <T> void load(ResourceKey<? extends Registry<T>> key, String directory, Codec<T> codec) {
        MappedRegistry<T> registry = new MappedRegistry<>(key, Lifecycle.stable());
        provider.lookup(key).ifPresent(existing -> existing.listElements().forEach(holder ->
                registry.register(holder.key(), holder.value(), RegistrationInfo.BUILT_IN)));
        String prefix = "data/" + NS + "/" + directory + "/";
        var ops = RegistryOps.create(JsonOps.INSTANCE, provider);
        FILES.entrySet().stream().filter(entry -> entry.getKey().startsWith(prefix))
                .sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                    String name = entry.getKey().substring(prefix.length()).replaceFirst("\\.json$", "");
                    T value = codec.parse(ops, entry.getValue()).getOrThrow(
                            error -> new IllegalArgumentException(entry.getKey() + ": " + error));
                    registry.register(ResourceKey.create(key, ResourceLocation.fromNamespaceAndPath(NS, name)),
                            value, RegistrationInfo.BUILT_IN);
                });
        registry.freeze();
        LOOKUPS.put(key, registry.asLookup());
        provider = HolderLookup.Provider.create(LOOKUPS.values().stream());
    }

    @Test
    void allSixDimensionStemsDecodeAndHaveClearDefaultChartAltitude() {
        var ops = RegistryOps.create(JsonOps.INSTANCE, provider);
        for (String world : WORLDS) {
            LevelStem stem = LevelStem.CODEC.parse(ops, file("dimension", world)).getOrThrow();
            assertEquals(-64, stem.type().value().minY());
            assertEquals(384, stem.type().value().height());
            assertTrue(stem.type().value().minY() + stem.type().value().height() < 1000);
            int transition = file("universe_planets", world).getAsJsonObject()
                    .getAsJsonObject("dimension_data").get("dimension_transfer_height").getAsInt();
            assertTrue(transition > 1000);
        }
    }

    @Test
    void allCustomBlocksAndVanillaFeaturesResolveThroughRealCodecs() {
        assertEquals(18, FILES.keySet().stream()
                .filter(key -> key.startsWith("data/" + NS + "/worldgen/biome/")).count());
        for (String world : WORLDS) {
            var key = ResourceKey.create(Registries.NOISE_SETTINGS, ResourceLocation.fromNamespaceAndPath(NS, world));
            var settings = provider.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(key).value();
            assertTrue(BuiltInRegistries.BLOCK.containsKey(settings.defaultBlock().getBlockHolder().getKey().location()));
        }
    }

    @Test
    void terrainIsNotFlatAndAsterHasIslandsAboveVoid() {
        for (String world : WORLDS) {
            var key = ResourceKey.create(Registries.NOISE_SETTINGS, ResourceLocation.fromNamespaceAndPath(NS, world));
            var settings = provider.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(key).value();
            var state = RandomState.create(settings, provider.lookupOrThrow(Registries.NOISE), 12345L);
            DensityFunction density = state.router().finalDensity();
            int minimum = Integer.MAX_VALUE;
            int maximum = Integer.MIN_VALUE;
            int solids = 0;
            int gaps = 0;
            for (int x = -4096; x <= 4096; x += 256) {
                for (int z = -4096; z <= 4096; z += 256) {
                    int surface = -65;
                    for (int y = 316; y >= -64; y -= 4) {
                        if (density.compute(new DensityFunction.SinglePointContext(x, y, z)) > 0) {
                            surface = y;
                            break;
                        }
                    }
                    minimum = Math.min(minimum, surface);
                    maximum = Math.max(maximum, surface);
                    if (density.compute(new DensityFunction.SinglePointContext(x, 128, z)) > 0) { solids++; }
                    else { gaps++; }
                    if (world.equals("aster")) {
                        assertTrue(density.compute(new DensityFunction.SinglePointContext(x, -60, z)) < 0);
                    }
                }
            }
            assertTrue(maximum - minimum >= 16, world + " terrain should vary: " + minimum + ".." + maximum);
            if (world.equals("aster")) {
                assertTrue(solids > 0 && gaps > 0, "Floating islands need solid areas and void gaps");
            }
            if (world.equals("nacre")) {
                assertTrue(minimum < 80 && maximum > 80, "Nacre needs both ocean and islands: " + minimum + ".." + maximum);
            }
            System.out.println(world + " sampled terrain: " + minimum + ".." + maximum);
        }
    }

    @Test
    void packIsAdditiveAndAtmospheresAndTravelLinksAreExplicit() {
        assertEquals(48, FILES.get("pack.mcmeta").getAsJsonObject().getAsJsonObject("pack").get("pack_format").getAsInt());
        assertTrue(FILES.keySet().stream().noneMatch(name -> name.startsWith("data/rocketnautics/")));
        for (String world : WORLDS) {
            var planet = file("universe_planets", world).getAsJsonObject();
            var data = planet.getAsJsonObject("dimension_data");
            assertEquals(NS + ":" + world, data.get("linked_dimension").getAsString());
            assertEquals("all", data.get("allowed_transfer").getAsString());
            var atmosphere = data.getAsJsonObject("atmosphere_composition").getAsJsonArray("5000");
            boolean breathable = world.equals("nacre") || world.equals("vesper");
            assertEquals(breathable, atmosphere.isEmpty(), world);
        }
        var lantern = file("universe_planets", "vesper_lantern").getAsJsonObject();
        assertFalse(lantern.has("dimension_data"));
        assertEquals("resloc", lantern.getAsJsonObject("planet_texture").get("type").getAsString(),
                "Biome-sampled bodies require a linked dimension; decorative moon must use a resource texture");
    }

    private static JsonElement file(String directory, String name) {
        return java.util.Objects.requireNonNull(FILES.get("data/" + NS + "/" + directory + "/" + name + ".json"));
    }
}
