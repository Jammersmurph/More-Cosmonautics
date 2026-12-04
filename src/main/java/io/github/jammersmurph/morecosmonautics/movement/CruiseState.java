package io.github.jammersmurph.morecosmonautics.movement;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

/** Position-owned metadata, copied with native predictions and synchronized by a tagged optional trailer. */
public final class CruiseState {
    private static final int MAGIC = 0x4d434d31; // MCM1
    private static final int VERSION = 4;
    private static final String ANCHOR_TAG = "morecosmonautics:CruiseAnchor";
    public String anchor = "";
    public Object universe;
    public int factor = 1;
    public boolean enabled;
    public boolean failed;
    public boolean syncWanted;
    public long beforeTicks;
    public double appliedFactor = 1;
    public String courseTarget = "";
    public boolean courseConflict;
    /** Server-only mirror for ships temporarily unloaded from this native instance. */
    public final Map<String, String> shipCourses = new HashMap<>();
    /** Known physical ragdoll parts are passengers, not uncharted spacecraft. */
    public final Set<String> ragdollBodies = new HashSet<>();
    /** Arrival completion for unloaded ships; consumed only if their stored target still matches. */
    public final Map<String, String> completedCourses = new HashMap<>();
    public double offCourseSpeedLimit;
    public double heightLimit;
    /** Per-propagation server sample; never persisted or sent. */
    public double heightBefore;
    public boolean heightSampled;
    public boolean serverOwned;
    public int loadedShips;
    // Server-only, read-only diagnostics. Never copied to predictions or sent/saved.
    public Object impulseBaselineOrbit;
    public Object impulseBaselineDate;
    public CruiseMetric.Vector lastOrbitalImpulse = CruiseMetric.Vector.ZERO;
    public long lastOrbitalImpulseTicks = Long.MIN_VALUE;
    public String lastOrbitalImpulseFrame = "";
    public boolean impulseTraceFailed;

    public void reset() {
        anchor = "";
        universe = null;
        factor = 1;
        enabled = failed = syncWanted = false;
        appliedFactor = 1;
        courseTarget = "";
        courseConflict = false;
        shipCourses.clear();
        ragdollBodies.clear();
        completedCourses.clear();
        offCourseSpeedLimit = 0;
        heightLimit = 0;
        heightSampled = false;
        serverOwned = false;
        loadedShips = 0;
        impulseBaselineOrbit = impulseBaselineDate = null;
        lastOrbitalImpulse = CruiseMetric.Vector.ZERO;
        lastOrbitalImpulseTicks = Long.MIN_VALUE;
        lastOrbitalImpulseFrame = "";
        impulseTraceFailed = false;
    }

    public void copyTo(CruiseState other) {
        other.anchor = anchor;
        other.universe = universe;
        other.factor = factor;
        other.enabled = enabled;
        other.failed = failed;
        other.appliedFactor = appliedFactor;
        other.syncWanted = false;
        other.courseTarget = courseTarget;
        other.courseConflict = courseConflict;
        other.offCourseSpeedLimit = offCourseSpeedLimit;
        other.heightLimit = heightLimit;
        other.heightSampled = false;
        other.serverOwned = false;
        other.loadedShips = 0;
    }

    public void save(CompoundTag tag) {
        if (!anchor.isEmpty()) tag.putString(ANCHOR_TAG, anchor);
        var courses = new CompoundTag();
        shipCourses.forEach(courses::putString);
        if (!shipCourses.isEmpty()) tag.put("morecosmonautics:ShipCourses", courses);
        var ragdolls = new CompoundTag();
        ragdollBodies.forEach(id -> ragdolls.putBoolean(id, true));
        if (!ragdollBodies.isEmpty()) tag.put("morecosmonautics:RagdollBodies", ragdolls);
        var completed = new CompoundTag();
        completedCourses.forEach(completed::putString);
        if (!completedCourses.isEmpty()) tag.put("morecosmonautics:CompletedCourses", completed);
    }

    public void load(CompoundTag tag) {
        String saved = tag.getString(ANCHOR_TAG);
        anchor = saved.length() <= 256 ? saved : "";
        shipCourses.clear();
        var courses = tag.getCompound("morecosmonautics:ShipCourses");
        ragdollBodies.clear();
        completedCourses.clear();
        var completed = tag.getCompound("morecosmonautics:CompletedCourses");
        if (completed.getAllKeys().size() <= 512) {
            for (String id : completed.getAllKeys()) {
                String target = completed.getString(id);
                if (id.length() <= 64 && target.length() <= 256 && ResourceLocation.tryParse(target) != null) {
                    completedCourses.put(id, target);
                }
            }
        }
        var ragdolls = tag.getCompound("morecosmonautics:RagdollBodies");
        if (ragdolls.getAllKeys().size() <= 512) {
            for (String id : ragdolls.getAllKeys()) {
                if (id.length() <= 64 && ragdolls.contains(id, Tag.TAG_BYTE) && ragdolls.getBoolean(id)) ragdollBodies.add(id);
            }
        }
        if (courses.getAllKeys().size() <= 512) {
            for (String id : courses.getAllKeys()) {
                if (!courses.contains(id, Tag.TAG_STRING)) continue;
                String target = courses.getString(id);
                if (id.length() <= 64 && target.length() <= 256
                        && (target.isEmpty() || ResourceLocation.tryParse(target) != null)) shipCourses.put(id, target);
            }
        }
    }

    /** Native BufferPayload is length-delimited; old receivers simply ignore this trailing metadata. */
    public void write(FriendlyByteBuf buffer) {
        buffer.writeInt(MAGIC);
        buffer.writeVarInt(VERSION);
        boolean valid = anchor.length() <= 256;
        buffer.writeUtf(valid ? anchor : "", 256);
        buffer.writeVarInt(valid && enabled && !failed ? CruiseMetric.clamp(factor) : 1);
        buffer.writeUtf(courseTarget.length() <= 256 ? courseTarget : "", 256);
        buffer.writeBoolean(courseConflict || courseTarget.length() > 256);
        buffer.writeDouble(Double.isFinite(offCourseSpeedLimit) ? Math.max(0,
                Math.min(OffCourseBrake.MAX_CONFIGURED_LIMIT, offCourseSpeedLimit)) : 0);
        buffer.writeDouble(Double.isFinite(heightLimit) ? Math.max(0, Math.min(OrbitalHeightBand.MAX_LIMIT, heightLimit)) : 0);
    }

    /** Native/old senders with no trailer stay uncompressed. Never consume an unrelated trailer. */
    public void read(FriendlyByteBuf buffer, Object liveUniverse) {
        reset();
        universe = liveUniverse;
        if (buffer.readableBytes() < 4 || buffer.getInt(buffer.readerIndex()) != MAGIC) return;
        int mark = buffer.readerIndex();
        try {
            buffer.readInt();
            if (buffer.readVarInt() != VERSION) {
                buffer.readerIndex(mark);
                return;
            }
            String name = buffer.readUtf(256);
            int received = buffer.readVarInt();
            String target = buffer.readUtf(256);
            boolean conflict = buffer.readBoolean();
            double limit = buffer.readDouble();
            double height = buffer.readDouble();
            if (received < 1 || received > CruiseMetric.MAX_FACTOR || !Double.isFinite(limit)
                    || limit < 0 || limit > OffCourseBrake.MAX_CONFIGURED_LIMIT
                    || !Double.isFinite(height) || height < 0 || height > OrbitalHeightBand.MAX_LIMIT) {
                buffer.readerIndex(mark);
                return;
            }
            anchor = name;
            factor = received;
            enabled = received > 1;
            courseTarget = target;
            courseConflict = conflict;
            offCourseSpeedLimit = limit;
            heightLimit = height;
        } catch (RuntimeException malformed) {
            buffer.readerIndex(mark);
        }
    }
}
