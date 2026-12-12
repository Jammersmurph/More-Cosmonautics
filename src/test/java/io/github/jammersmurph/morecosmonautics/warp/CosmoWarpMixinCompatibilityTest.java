package io.github.jammersmurph.morecosmonautics.warp;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import static org.junit.jupiter.api.Assertions.*;

/** Validate against both real published mod artifacts without loading upstream classes or needing Prism files.
 * This is a bytecode contract test, not a full NeoForge startup/gameplay test. */
class CosmoWarpMixinCompatibilityTest {
    private static final String MIXINS = "io/github/jammersmurph/morecosmonautics/mixin/";
    private static final String DRIVES = "dev/waco0311/cosmowarp/block/entity/";
    private static final String INJECTION = "Lorg/spongepowered/asm/mixin/injection/";

    @Test
    void legacyAndSafeWarpEachMatchExactlyOneHeightHookForBothDrives() throws Exception {
        for (String property : List.of("cosmowarp.legacyJar", "cosmowarp.safeJar")) {
            try (var jar = new ZipFile(Path.of(System.getProperty(property)).toFile())) {
                for (String drive : List.of("WarpDrive", "TestDrive")) {
                    var target = read(jar.getInputStream(jar.getEntry(DRIVES + drive + "BlockEntity.class")));
                    var mixin = read(getClass().getClassLoader().getResourceAsStream(
                            MIXINS + drive + "DepartureMixin.class"));
                    String entry = drive.equals("WarpDrive") ? "executeWarp" : "executeFire";
                    assertEquals(1, heightHookMatches(mixin, target, entry),
                            property + ": exactly one required height override for " + drive);
                    verifyRequiredHooksAndShadows(mixin, target);
                }
                var result = read(jar.getInputStream(jar.getEntry(DRIVES + "WarpDriveBlockEntity$WarpResult.class")));
                assertTrue(result.fields.stream().anyMatch(field -> field.name.equals("NOT_SERVER")),
                        "Surface denial must retain a native result without resolving client classes");
                var point = read(jar.getInputStream(jar.getEntry("dev/waco0311/cosmowarp/data/WarpPoint.class")));
                assertTrue(point.methods.stream().anyMatch(method -> method.name.equals("<init>")
                        && method.desc.equals("(Ljava/util/UUID;Ljava/lang/String;"
                                + "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/core/BlockPos;)V")),
                        "Chart recording must preserve the public WarpPoint constructor");
            }
        }
    }

    @Test
    void missingWarpCallsCannotSilentlyPassTheRequiredGroup() throws Exception {
        var mixin = read(getClass().getClassLoader().getResourceAsStream(MIXINS + "WarpDriveDepartureMixin.class"));
        var target = new ClassNode();
        target.methods.add(new MethodNode(0, "executeWarp", "()V", null, null));
        assertEquals(0, heightHookMatches(mixin, target, "executeWarp"),
                "The min=1 group will reject an unknown API instead of skipping both overrides");
    }

    private static int heightHookMatches(ClassNode mixin, ClassNode target, String entry) {
        int hooks = 0, matches = 0;
        for (var method : mixin.methods) {
            var modify = annotation(method.visibleAnnotations, method.invisibleAnnotations, INJECTION + "ModifyArg;");
            if (modify == null) continue;
            hooks++;
            assertEquals(List.of(entry), value(modify, "method"));
            assertEquals(2, value(modify, "index"), "Only the destination argument is modified");
            assertEquals(0, value(modify, "require"), "Each version-specific call is individually optional");
            assertEquals(0, value(modify, "expect"), "Debug injection counting must allow the inactive version");
            var group = annotation(method.visibleAnnotations, method.invisibleAnnotations, INJECTION + "Group;");
            assertNotNull(group, "Optional targets must not silently disable the override");
            assertEquals("morecosmonautics$arrivalHeight", value(group, "name"));
            assertEquals(1, value(group, "min"));
            assertEquals(1, value(group, "max"));
            var at = (AnnotationNode) value(modify, "at");
            String selector = (String) value(at, "target");
            for (var targetMethod : target.methods) {
                if (targetMethod.name.equals(entry)) matches += invocationCount(targetMethod, selector);
            }
            assertEquals("(Lorg/joml/Vector3d;)Lorg/joml/Vector3d;", method.desc);
            assertEquals(1, invocationCount(method,
                    "Lio/github/jammersmurph/morecosmonautics/warp/WarpArrival;"
                            + "destination(Lorg/joml/Vector3d;)Lorg/joml/Vector3d;"));
        }
        assertEquals(2, hooks, "Keep legacy and SafeWarp compatibility together");
        return matches;
    }

    private static void verifyRequiredHooksAndShadows(ClassNode mixin, ClassNode target) {
        for (var field : mixin.fields) {
            if (annotation(field.visibleAnnotations, field.invisibleAnnotations,
                    "Lorg/spongepowered/asm/mixin/Shadow;") == null) continue;
            assertTrue(target.fields.stream().anyMatch(nativeField ->
                    nativeField.name.equals(field.name) && nativeField.desc.equals(field.desc)), field.name);
        }
        for (var method : mixin.methods) {
            if (annotation(method.visibleAnnotations, method.invisibleAnnotations,
                    "Lorg/spongepowered/asm/mixin/Shadow;") != null) {
                assertTrue(target.methods.stream().anyMatch(nativeMethod ->
                        nativeMethod.name.equals(method.name) && nativeMethod.desc.equals(method.desc)), method.name);
            }
            var inject = annotation(method.visibleAnnotations, method.invisibleAnnotations, INJECTION + "Inject;");
            if (inject == null) {
                inject = annotation(method.visibleAnnotations, method.invisibleAnnotations,
                        "Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;");
            }
            if (inject == null) continue;
            for (Object name : (List<?>) value(inject, "method")) {
                var nativeMethod = target.methods.stream().filter(candidate -> candidate.name.equals(name))
                        .findFirst().orElseThrow(() -> new AssertionError("Missing native gate: " + name));
                Object atValue = value(inject, "at");
                var ats = atValue instanceof List<?> list ? list : List.of(atValue);
                for (Object at : ats) {
                    var annotation = (AnnotationNode) at;
                    if ("INVOKE".equals(value(annotation, "value")))
                        assertEquals(1, invocationCount(nativeMethod, (String) value(annotation, "target")));
                }
            }
        }
    }

    private static int invocationCount(MethodNode method, String selector) {
        int matches = 0;
        for (var instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call
                    && selector.equals("L" + call.owner + ";" + call.name + call.desc)) matches++;
        }
        return matches;
    }

    private static AnnotationNode annotation(List<AnnotationNode> visible, List<AnnotationNode> invisible, String type) {
        var annotations = new ArrayList<AnnotationNode>();
        if (visible != null) annotations.addAll(visible);
        if (invisible != null) annotations.addAll(invisible);
        return annotations.stream().filter(annotation -> annotation.desc.equals(type)).findFirst().orElse(null);
    }

    private static Object value(AnnotationNode annotation, String key) {
        if (annotation.values != null) {
            for (int i = 0; i < annotation.values.size(); i += 2)
                if (key.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        }
        return null;
    }

    private static ClassNode read(InputStream input) throws Exception {
        assertNotNull(input, "Missing class in optional compatibility artifact");
        try (input) {
            var node = new ClassNode();
            new ClassReader(input).accept(node, 0);
            return node;
        }
    }
}
