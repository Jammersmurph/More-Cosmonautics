#!/usr/bin/env python3
"""Build an independently authored 1.21.1 datapack. No upstream files are copied."""
import argparse
import hashlib
import json
from pathlib import Path
import zipfile

ROOT = Path(__file__).resolve().parent.parent
SPEC = ROOT / "datapacks/expedition-worlds/worlds.json"


def block(name):
    return {"Name": "minecraft:" + name}


def add(a, b):
    return {"type": "minecraft:add", "argument1": a, "argument2": b}


def mul(a, b):
    return {"type": "minecraft:mul", "argument1": a, "argument2": b}


def gradient(start, end, low, high):
    return {"type": "minecraft:y_clamped_gradient", "from_y": start,
            "to_y": end, "from_value": low, "to_value": high}


def noise(ns, name, xz=1.0, y=0.0):
    return {"type": "minecraft:noise", "noise": f"{ns}:{name}",
            "xz_scale": xz, "y_scale": y}


def condition(test, result):
    return {"type": "minecraft:condition", "if_true": test, "then_run": result}


def surface(ns, world):
    rules = []
    if world["terrain"] != "islands":
        rules.append(condition({
            "type": "minecraft:vertical_gradient", "random_name": f"{ns}:bedrock",
            "true_at_and_below": {"above_bottom": 0},
            "false_at_and_above": {"above_bottom": 5}
        }, {"type": "minecraft:block", "result_state": block("bedrock")}))
    for region in world["regions"]:
        layers = []
        for depth, material in [(0, region["top"]), (3, region["under"])]:
            layers.append(condition({
                "type": "minecraft:stone_depth", "offset": depth,
                "surface_type": "floor", "add_surface_depth": False,
                "secondary_depth_range": 0
            }, {"type": "minecraft:block", "result_state": block(material)}))
        rules.append(condition({
            "type": "minecraft:biome", "biome_is": [f"{ns}:{world['id']}/{region['id']}"]
        }, {"type": "minecraft:sequence", "sequence": layers}))
    rules.append({"type": "minecraft:block", "result_state": block(world["rock"])})
    return {"type": "minecraft:sequence", "sequence": rules}


def noise_settings(ns, world):
    if world["terrain"] == "islands":
        band = {"type": "minecraft:min",
                "argument1": gradient(16, 128, -1.5, 0.7),
                "argument2": gradient(128, 240, 0.7, -1.5)}
        density = {"type": "minecraft:min",
                   "argument1": add(mul(1.8, noise(ns, "continents", 0.9)), -0.2),
                   "argument2": add(band, mul(0.9, noise(ns, "islands", 1.0, 1.0)))}
    else:
        center = world["center"]
        density = add(
            gradient(center - 128, center + 128, 2.0, -2.0),
            add(mul(world["relief"], noise(ns, "continents")),
                mul(0.18, noise(ns, "detail", 1.0, 1.0))))
    # Continuous density provides smooth slopes; islands have no bedrock floor.
    router = {key: 0.0 for key in [
        "barrier", "fluid_level_floodedness", "fluid_level_spread", "lava",
        "temperature", "vegetation", "continents", "erosion", "depth", "ridges",
        "initial_density_without_jaggedness", "vein_toggle", "vein_ridged", "vein_gap"]}
    router["temperature"] = noise(ns, "biomes", 1.0)
    router["vegetation"] = noise(ns, "biomes", 0.73)
    router["continents"] = noise(ns, "continents")
    router["final_density"] = {"type": "minecraft:interpolated", "argument": density}
    return {
        "aquifers_enabled": False, "default_block": block(world["rock"]),
        "default_fluid": block(world["fluid"]), "disable_mob_generation": False,
        "legacy_random_source": False,
        "noise": {"min_y": -64, "height": 384, "size_horizontal": 1, "size_vertical": 2},
        "noise_router": router, "ore_veins_enabled": False,
        "sea_level": world["sea_level"], "spawn_target": [],
        "surface_rule": surface(ns, world)
    }


def biome(ns, world, region):
    features = [[] for _ in range(11)]
    features[6] = [f"{ns}:{world['id']}/ore_{ore}" for ore in world["ores"]]
    if region.get("magma"):
        features[7].append(f"{ns}:magma_patches")
    if region.get("fungi"):
        features[9].append(f"{ns}:lantern_fungi")
    effects = {
        "fog_color": int(region["fog"], 16), "sky_color": int(region["sky"], 16),
        "water_color": int(region.get("water", "3f76e4"), 16),
        "water_fog_color": int(region.get("water_fog", "050533"), 16)
    }
    if world["id"] in ("venus", "cinder"):
        effects["particle"] = {"options": {"type": "minecraft:ash"}, "probability": 0.004}
    if world["id"] == "vesper":
        effects["particle"] = {"options": {"type": "minecraft:warped_spore"}, "probability": 0.003}
    spawners = {}
    if world["id"] == "nacre":
        spawners = {
            "water_creature": [{"type": "minecraft:squid", "weight": 8, "minCount": 1, "maxCount": 3}],
            "water_ambient": [{"type": "minecraft:tropical_fish", "weight": 15, "minCount": 3, "maxCount": 6}]
        }
    return {
        "has_precipitation": False, "temperature": region["temperature"], "downfall": 0.0,
        "effects": effects, "carvers": {}, "features": features,
        "spawners": spawners, "spawn_costs": {}
    }


def planet(ns, world, transfer):
    if world["breathable"]:
        atmosphere = {"5000": [], "21000": ["low_density", "drowning"]}
    else:
        flags = ["drowning"] if world["pressure"] >= 100000 else ["low_density", "drowning"]
        atmosphere = {"5000": flags, "21000": ["low_density", "drowning"]}
    colors = []
    for region, color in zip(world["regions"], world["palette"]):
        colors.append({
            "matching_tags": [f"{ns}:{world['id']}/{region['id']}"],
            "red": int(color[0:2], 16), "green": int(color[2:4], 16), "blue": int(color[4:6], 16)
        })
    fallback = world["palette"][0]
    return {
        "name": world["name"], "parent": world["parent"], "priority": 0,
        "radius": world["radius"], "acceleration_at_surface": world["gravity"],
        "position": {"type": "circular_orbit_period",
                     "orbit_axis": {"x": 0.0, "y": 1.0, "z": 0.0},
                     "period_seconds": world["orbit_seconds"]},
        "rotation": {"type": "period", "period_seconds": world["day_seconds"],
                     "rotation_axis": {"x": 0.0, "y": -1.0, "z": 0.0}},
        "dimension_data": {
            "linked_dimension": f"{ns}:{world['id']}", "allowed_transfer": "all",
            "dimension_transfer_height": transfer, "dimension_day_time_controller_name": "sol",
            "apply_gravity_correction_to_entities_in_dimension": True,
            "render_universe_in_dimension": True, "atmosphere_composition": atmosphere,
            "entity_drag_multiplier": [
                {"altitude": 4000.0, "value": 1.0, "slope": 0.0},
                {"altitude": 7000.0, "value": 0.0, "slope": -0.0006}
            ]
        },
        "planet_extras": {"light_source_name": "sol", "has_clouds": world["clouds"]},
        "planet_texture": {
            "type": "biome_sampler", "colors": colors,
            "fallback_red": int(fallback[0:2], 16),
            "fallback_green": int(fallback[2:4], 16),
            "fallback_blue": int(fallback[4:6], 16)
        }
    }


def documents(spec):
    ns = spec["namespace"]
    result = {"pack.mcmeta": {"pack": {
        "pack_format": 48,
        "description": "More Cosmonautics: Venus, Nacre, Cinder, Aster, Vesper and Ferrum"
    }}}

    def put(kind, name, value):
        result[f"data/{ns}/{kind}/{name}.json"] = value

    for name, octave, amplitudes in [
        ("continents", -8, [1.0, 1.0, 0.5]),
        ("detail", -3, [1.0, 0.5]),
        ("islands", -5, [1.0, 0.8, 0.4]),
        ("biomes", -9, [1.0, 0.5])
    ]:
        put("worldgen/noise", name, {"firstOctave": octave, "amplitudes": amplitudes})
    # A custom replacement tag makes ores work in basalt/granite/etc., not just stone.
    put("tags/block", "ore_replaceable", {"replace": False, "values": [
        f"minecraft:{name}" for name in ["stone", "basalt", "smooth_basalt", "blackstone",
                                       "granite", "diorite", "tuff", "calcite", "terracotta",
                                       "yellow_terracotta", "orange_terracotta", "red_sandstone"]]})
    put("worldgen/configured_feature", "magma_patches", {
        "type": "minecraft:ore", "config": {
            "size": 16, "discard_chance_on_air_exposure": 0.0,
            "targets": [{"target": {"predicate_type": "minecraft:tag_match", "tag": f"{ns}:ore_replaceable"},
                         "state": block("magma_block")}]
        }
    })
    put("worldgen/placed_feature", "magma_patches", {
        "feature": f"{ns}:magma_patches", "placement": [
            {"type": "minecraft:count", "count": 12}, {"type": "minecraft:in_square"},
            {"type": "minecraft:height_range", "height": {
                "type": "minecraft:uniform", "min_inclusive": {"absolute": 20},
                "max_inclusive": {"absolute": 160}}},
            {"type": "minecraft:biome"}
        ]
    })
    # Reference the vanilla configured feature; do not duplicate its implementation/data.
    put("worldgen/placed_feature", "lantern_fungi", {
        "feature": "minecraft:warped_fungus", "placement": [
            {"type": "minecraft:count", "count": 6}, {"type": "minecraft:in_square"},
            {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
            {"type": "minecraft:biome"}
        ]
    })
    for world in spec["worlds"]:
        wid = world["id"]
        put("universe_planets", wid, planet(ns, world, spec["transition_height"]))
        put("dimension_physics", wid, {
            "dimension": f"{ns}:{wid}", "priority": 0, "universal_drag": 0,
            "base_gravity": [0, -world["gravity"], 0], "base_pressure": world["pressure"],
            "magnetic_north": [0, 0, -1]
        })
        put("dimension_type", wid, {
            "ultrawarm": False, "natural": False, "piglin_safe": False,
            "respawn_anchor_works": False, "bed_works": False,
            "has_raids": False, "has_skylight": True, "has_ceiling": False,
            "coordinate_scale": 1.0, "ambient_light": world["ambient_light"],
            "logical_height": 384, "min_y": -64, "height": 384,
            "infiniburn": "#minecraft:infiniburn_overworld",
            "effects": "minecraft:overworld",
            "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0
        })
        if wid == "vesper":
            result[f"data/{ns}/dimension_type/{wid}.json"]["fixed_time"] = 18000
        put("worldgen/noise_settings", wid, noise_settings(ns, world))
        entries = []
        for index, region in enumerate(world["regions"]):
            rid = f"{wid}/{region['id']}"
            put("worldgen/biome", rid, biome(ns, world, region))
            put("tags/worldgen/biome", rid, {"replace": False, "values": [f"{ns}:{rid}"]})
            # Entire temperature range is covered. Three disjoint climate bands.
            bands = [(-1.0, -0.2), (-0.2, 0.2), (0.2, 1.0)]
            entries.append({"biome": f"{ns}:{rid}", "parameters": {
                "temperature": list(bands[index]), "humidity": [-1.0, 1.0],
                "continentalness": [-1.0, 1.0], "erosion": [-1.0, 1.0],
                "depth": [-1.0, 1.0], "weirdness": [-1.0, 1.0], "offset": 0.0
            }})
        put("dimension", wid, {
            "type": f"{ns}:{wid}", "generator": {
                "type": "minecraft:noise", "settings": f"{ns}:{wid}",
                "biome_source": {"type": "minecraft:multi_noise", "biomes": entries}
            }
        })
        for ore, count in world["ores"].items():
            put("worldgen/configured_feature", f"{wid}/ore_{ore}", {
                "type": "minecraft:ore", "config": {
                    "size": 12 if ore != "gold" else 7,
                    "discard_chance_on_air_exposure": 0.0,
                    "targets": [{"target": {"predicate_type": "minecraft:tag_match",
                                            "tag": f"{ns}:ore_replaceable"},
                                 "state": block(f"{ore}_ore")}]
                }
            })
            put("worldgen/placed_feature", f"{wid}/ore_{ore}", {
                "feature": f"{ns}:{wid}/ore_{ore}", "placement": [
                    {"type": "minecraft:count", "count": count},
                    {"type": "minecraft:in_square"},
                    {"type": "minecraft:height_range", "height": {
                        "type": "minecraft:uniform", "min_inclusive": {"absolute": -32},
                        "max_inclusive": {"absolute": 240}}},
                    {"type": "minecraft:biome"}
                ]
            })
    # A decorative (not landable) companion supplies Vesper's large pale moon.
    lantern = planet(ns, spec["worlds"][0], spec["transition_height"])
    lantern.pop("dimension_data")
    lantern.update(name="Vesper Lantern", parent="Vesper", radius=700000,
                   acceleration_at_surface=1.2,
                   position={"type": "circular_orbit_period",
                             "orbit_axis": {"x": 0.0, "y": 1.0, "z": 0.0},
                             "period_seconds": 60000},
                   rotation={"type": "tidal_lock", "rotations_per_orbit": -1.0},
                   planet_extras={"light_source_name": "sol"},
                   planet_texture={"type": "resloc", "texture": "minecraft:textures/block/end_stone.png"})
    put("universe_planets", "vesper_lantern", lantern)
    return result


def validate(docs, spec):
    """Reference/invariant validation. Minecraft codec validation is a separate test."""
    ns = spec["namespace"]
    assert docs["pack.mcmeta"]["pack"]["pack_format"] == 48
    names = {w["name"] for w in spec["worlds"]} | {"sol"}
    assert len({w["id"] for w in spec["worlds"]}) == 6
    for world in spec["worlds"]:
        wid = world["id"]
        assert world["parent"] in names
        assert world["radius"] > 0 and world["gravity"] > 0 and world["orbit_seconds"] > 0
        assert 320 < 1000 < spec["transition_height"]
        stem = docs[f"data/{ns}/dimension/{wid}.json"]
        assert stem["type"] == f"{ns}:{wid}"
        for entry in stem["generator"]["biome_source"]["biomes"]:
            target = entry["biome"].split(":", 1)[1]
            assert f"data/{ns}/worldgen/biome/{target}.json" in docs
        for region in world["regions"]:
            b = docs[f"data/{ns}/worldgen/biome/{wid}/{region['id']}.json"]
            for group in b["features"]:
                for ref in group:
                    if ref.startswith(ns + ":"):
                        assert f"data/{ns}/worldgen/placed_feature/{ref.split(':', 1)[1]}.json" in docs
    assert not any(path.startswith("data/rocketnautics/") for path in docs)


def build(output):
    spec = json.loads(SPEC.read_text())
    docs = documents(spec)
    validate(docs, spec)
    output.mkdir(parents=True, exist_ok=True)
    archive = output / f"more-cosmonautics-expedition-worlds-{spec['pack_version']}.zip"
    with zipfile.ZipFile(archive, "w", compression=zipfile.ZIP_DEFLATED) as pack:
        for name, value in sorted(docs.items()):
            info = zipfile.ZipInfo(name, date_time=(2026, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            pack.writestr(info, json.dumps(value, indent=2, sort_keys=True) + "\n")
    checksum = hashlib.sha256(archive.read_bytes()).hexdigest()
    archive.with_suffix(".zip.sha256").write_text(f"{checksum}  {archive.name}\n")
    print(f"Built {archive}: {len(docs)} JSON documents, six landable worlds")
    return archive


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=ROOT / "build/datapacks")
    build(parser.parse_args().output)
