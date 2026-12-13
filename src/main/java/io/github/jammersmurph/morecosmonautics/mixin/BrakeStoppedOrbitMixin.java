package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.brake.BrakeOrbitFactory;
import io.github.jammersmurph.morecosmonautics.brake.BrakeOrbitAccess;
import dev.devce.rocketnautics.shaded.orekit.orbits.KeplerianOrbit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Mixin(targets = "dev.devce.rocketnautics.content.orbit.universe.DeepSpacePosition", remap = false)
public abstract class BrakeStoppedOrbitMixin implements BrakeOrbitAccess {
    @Shadow private KeplerianOrbit currentOrbit;
    @Override public KeplerianOrbit morecosmonautics$brakeOrbit() { return currentOrbit; }
    @Override public void morecosmonautics$brakeOrbit(KeplerianOrbit orbit) { currentOrbit = orbit; }
    @WrapOperation(method = "createOrbitAroundSource(Ldev/devce/rocketnautics/shaded/orekit/utils/TimeStampedPVCoordinates;Ldev/devce/rocketnautics/shaded/orekit/frames/Frame;Ldev/devce/rocketnautics/content/orbit/universe/PointGravitySource;Ldev/devce/rocketnautics/shaded/hipparchus/geometry/euclidean/threed/Vector3D;)Ldev/devce/rocketnautics/shaded/orekit/orbits/KeplerianOrbit;",
            at = @At(value = "NEW", target = "(Ldev/devce/rocketnautics/shaded/orekit/utils/TimeStampedPVCoordinates;Ldev/devce/rocketnautics/shaded/orekit/frames/Frame;D)Ldev/devce/rocketnautics/shaded/orekit/orbits/KeplerianOrbit;"))
    @Coerce
    private Object morecosmonautics$representStoppedOrbit(@Coerce Object coordinates, @Coerce Object frame,
            double mu, Operation<Object> original) {
        return BrakeOrbitFactory.create(coordinates, frame, mu, original);
    }
}
