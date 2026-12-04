package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** A read-only view of a body from Cosmonautics' synchronized server universe. */
public record StarMapBody(String name, String parent, ResourceLocation dimension, boolean star,
                          Point position, List<Point> orbit) {
    public StarMapBody {
        orbit = List.copyOf(orbit);
    }

    public record Point(double x, double y, double z) {
        public boolean finite() {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
        }
        public double distance(Point other) {
            return Math.hypot(Math.hypot(x - other.x, y - other.y), z - other.z);
        }
    }
}
