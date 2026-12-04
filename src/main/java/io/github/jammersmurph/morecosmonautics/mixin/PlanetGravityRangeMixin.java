package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.jammersmurph.morecosmonautics.compat.PlanetGravityRangeBridge;
import java.util.Collection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.orbit.universe.DeepSpacePosition", remap = false)
public abstract class PlanetGravityRangeMixin {
    @ModifyExpressionValue(method = "determineControllingGravitySource", at = @At(value = "INVOKE",
            target = "Ldev/devce/rocketnautics/content/orbit/universe/UniverseDefinition;getGravitySources()Ljava/util/Collection;"))
    private Collection<?> morecosmonautics$limitLandablePlanetRange(Collection<?> sources,
            @Coerce Object coordinates, @Coerce Object frame, @Coerce Object universe) {
        return PlanetGravityRangeBridge.candidates(sources, coordinates, frame, universe);
    }
}
