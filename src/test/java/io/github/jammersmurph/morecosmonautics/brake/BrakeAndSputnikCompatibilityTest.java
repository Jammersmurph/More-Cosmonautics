package io.github.jammersmurph.morecosmonautics.brake;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import static org.junit.jupiter.api.Assertions.*;

/** Published mod bytecode is read only; upstream classes are not loaded or bundled. */
class BrakeAndSputnikCompatibilityTest {
    @Test
    void bothSupportedCosmonauticsVersionsExposeTheStoppedOrbitAndPersistenceHooks() throws Exception {
        for (String property : List.of("cosmonautics.legacyJar", "cosmonautics.currentJar")) {
            try (var jar = new ZipFile(System.getProperty(property))) {
                var node = read(jar.getInputStream(jar.getEntry("dev/devce/websnodelib/api/WNode.class")));
                for (String signature : List.of("load(Lnet/minecraft/nbt/CompoundTag;)V",
                        "save()Lnet/minecraft/nbt/CompoundTag;", "addElement(Ldev/devce/websnodelib/api/WElement;)V",
                        "evaluate()V", "getElements()Ljava/util/List;",
                        "getRegistryAccess()Lnet/minecraft/core/HolderLookup$Provider;")) {
                    assertTrue(node.methods.stream().anyMatch(method ->
                            signature.equals(method.name + method.desc)), property + ": " + signature);
                }
                var position = read(jar.getInputStream(jar.getEntry(
                        "dev/devce/rocketnautics/content/orbit/universe/DeepSpacePosition.class")));
                assertTrue(position.fields.stream().anyMatch(field -> field.name.equals("currentOrbit")
                        && field.desc.endsWith("/KeplerianOrbit;")));
                int constructors = 0;
                for (var method : position.methods) {
                    if (!method.name.equals("createOrbitAroundSource")) continue;
                    for (var instruction : method.instructions) {
                        if (instruction instanceof MethodInsnNode call && call.name.equals("<init>")
                                && call.owner.endsWith("/KeplerianOrbit")
                                && call.desc.equals("(Ldev/devce/rocketnautics/shaded/orekit/utils/TimeStampedPVCoordinates;"
                                        + "Ldev/devce/rocketnautics/shaded/orekit/frames/Frame;D)V")) {
                            assertEquals(4, org.objectweb.asm.Type.getArgumentTypes(method.desc).length);
                            constructors++;
                        }
                    }
                }
                assertEquals(1, constructors, property);
            }
        }
    }

    @Test
    void bothHologramRenderersGateTheCrashPathOnThePredictionStepSetting() throws Exception {
        for (String property : List.of("cosmonautics.legacyJar", "cosmonautics.currentJar")) {
            try (var jar = new ZipFile(System.getProperty(property))) {
                var renderer = read(jar.getInputStream(jar.getEntry(
                        "dev/devce/rocketnautics/client/render/HologramTableRenderer.class")));
                int configReads = 0;
                for (var method : renderer.methods) {
                    if (!method.name.equals("renderSafe")) continue;
                    for (var instruction : method.instructions) {
                        if (instruction instanceof MethodInsnNode call && call.name.equals("getAsInt")
                                && call.owner.equals("net/neoforged/neoforge/common/ModConfigSpec$IntValue")
                                && call.desc.equals("()I")) {
                            assertInstanceOf(FieldInsnNode.class, instruction.getPrevious());
                            assertEquals("orbitPredictionSteps", ((FieldInsnNode) instruction.getPrevious()).name);
                            configReads++;
                        }
                    }
                }
                assertEquals(1, configReads, property);
            }
        }
    }

    @Test
    void sharedInstanceBrakingHasNoCourseClockBodyOrDepartureGates() throws Exception {
        String controller = Files.readString(Path.of(
                "src/main/java/io/github/jammersmurph/morecosmonautics/brake/OrbitalBrakeController.java"));
        String bridge = Files.readString(Path.of(
                "src/main/java/io/github/jammersmurph/morecosmonautics/compat/OrbitalBrakeBridge.java"));
        for (String forbidden : List.of("courseConflict", "outsideProtected", "cruiseVelocity(",
                "getTimescale", "exclusive(", "getUnloadedSublevels", "hasPermission")) {
            assertFalse(controller.contains(forbidden), forbidden);
            assertFalse(bridge.contains(forbidden), forbidden);
        }
        assertTrue(controller.contains("brakeLocalBlock(ship, power)"));
        assertTrue(controller.contains("brakeOrbit(instance, position, power)"));
    }

    private static ClassNode read(InputStream stream) throws Exception {
        assertNotNull(stream);
        try (stream) {
            var node = new ClassNode();
            new ClassReader(stream).accept(node, 0);
            return node;
        }
    }
}
