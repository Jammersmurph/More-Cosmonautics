package io.github.jammersmurph.morecosmonautics.brake;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.devce.rocketnautics.shaded.orekit.frames.Frame;
import dev.devce.rocketnautics.shaded.orekit.utils.TimeStampedPVCoordinates;
import net.minecraft.network.FriendlyByteBuf;

/** Scoped constructor support for a full stop, plus its serialized zero-momentum state. */
public final class BrakeOrbitFactory {
    private static final ThreadLocal<Boolean> HOLD = ThreadLocal.withInitial(() -> false);
    private BrakeOrbitFactory() {}

    public static void holding(boolean hold) { if (hold) HOLD.set(true); else HOLD.remove(); }

    public static void release(Object position) {
        if (position instanceof BrakeOrbitAccess access
                && access.morecosmonautics$brakeOrbit() instanceof StoppedBrakeOrbit stopped) {
            access.morecosmonautics$brakeOrbit(stopped.released());
        }
    }

    public static void write(Object position, FriendlyByteBuf buffer) {
        boolean held = position instanceof BrakeOrbitAccess access
                && access.morecosmonautics$brakeOrbit() instanceof StoppedBrakeOrbit stopped && stopped.held();
        buffer.writeBoolean(held);
    }

    public static void read(Object position, FriendlyByteBuf buffer) {
        boolean held = buffer.readableBytes() > 0 && buffer.readBoolean();
        if (position instanceof BrakeOrbitAccess access
                && access.morecosmonautics$brakeOrbit() instanceof StoppedBrakeOrbit stopped) {
            access.morecosmonautics$brakeOrbit(new StoppedBrakeOrbit(stopped.getPVCoordinates(),
                    stopped.getFrame(), stopped.getMu(), held));
        }
    }

    public static Object create(Object coordinates, Object frame, double mu, Operation<Object> nativeConstructor) {
        var pv = (TimeStampedPVCoordinates) coordinates;
        if (HOLD.get() || pv.getMomentum().getNormSq() == 0) {
            return new StoppedBrakeOrbit(pv, (Frame) frame, mu, HOLD.get());
        }
        return nativeConstructor.call(coordinates, frame, mu);
    }
}
