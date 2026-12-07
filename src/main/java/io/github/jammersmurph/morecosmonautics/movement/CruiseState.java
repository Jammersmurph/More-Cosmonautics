package io.github.jammersmurph.morecosmonautics.movement;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Navigation-only metadata. Native positions, velocities, prediction and clocks are never changed. */
public final class CruiseState {
    private static final int MAGIC = 0x4d434d31; // Existing tagged metadata prefix.
    private static final int VERSION = 5;
    private static final String ANCHOR_TAG = "morecosmonautics:CruiseAnchor";
    public String anchor = "";
    public Object universe;
    public boolean failed;
    public boolean syncWanted;
    public String courseTarget = "";
    public boolean courseConflict;
    public final Map<String, String> shipCourses = new HashMap<>();
    public final Set<String> ragdollBodies = new HashSet<>();
    public final Map<String, String> completedCourses = new HashMap<>();

    public void reset() {
        anchor = "";
        universe = null;
        failed = syncWanted = courseConflict = false;
        courseTarget = "";
        shipCourses.clear();
        ragdollBodies.clear();
        completedCourses.clear();
    }

    public void copyTo(CruiseState other) {
        other.anchor = anchor;
        other.universe = universe;
        other.failed = failed;
        other.syncWanted = false;
        other.courseTarget = courseTarget;
        other.courseConflict = courseConflict;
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
        ragdollBodies.clear();
        completedCourses.clear();
        var courses = tag.getCompound("morecosmonautics:ShipCourses");
        if (courses.getAllKeys().size() <= 512) {
            for (String id : courses.getAllKeys()) {
                String target = courses.getString(id);
                if (id.length() <= 64 && courses.contains(id, Tag.TAG_STRING) && validTarget(target)) {
                    shipCourses.put(id, target);
                }
            }
        }
        var completed = tag.getCompound("morecosmonautics:CompletedCourses");
        if (completed.getAllKeys().size() <= 512) {
            for (String id : completed.getAllKeys()) {
                String target = completed.getString(id);
                if (id.length() <= 64 && !target.isEmpty() && validTarget(target)) completedCourses.put(id, target);
            }
        }
        var ragdolls = tag.getCompound("morecosmonautics:RagdollBodies");
        if (ragdolls.getAllKeys().size() <= 512) {
            for (String id : ragdolls.getAllKeys()) {
                if (id.length() <= 64 && ragdolls.contains(id, Tag.TAG_BYTE) && ragdolls.getBoolean(id)) {
                    ragdollBodies.add(id);
                }
            }
        }
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeInt(MAGIC);
        buffer.writeVarInt(VERSION);
        buffer.writeUtf(anchor.length() <= 256 ? anchor : "", 256);
        buffer.writeUtf(validTarget(courseTarget) ? courseTarget : "", 256);
        buffer.writeBoolean(courseConflict || !validTarget(courseTarget));
    }

    /** Read old navigation identity, but discard all retired factor/limit data. */
    public void read(FriendlyByteBuf buffer, Object liveUniverse) {
        reset();
        universe = liveUniverse;
        if (buffer.readableBytes() < 4 || buffer.getInt(buffer.readerIndex()) != MAGIC) return;
        int mark = buffer.readerIndex();
        try {
            buffer.readInt();
            int version = buffer.readVarInt();
            if (version != VERSION && version != 4) {
                buffer.readerIndex(mark);
                return;
            }
            String name = buffer.readUtf(256);
            if (version == 4) buffer.readVarInt(); // Obsolete compression factor.
            String target = buffer.readUtf(256);
            boolean conflict = buffer.readBoolean();
            if (version == 4) {
                buffer.readDouble(); // Obsolete off-course limit.
                buffer.readDouble(); // Obsolete height band.
            }
            anchor = name;
            courseTarget = validTarget(target) ? target : "";
            courseConflict = conflict || !validTarget(target);
        } catch (RuntimeException malformed) {
            buffer.readerIndex(mark);
        }
    }

    private static boolean validTarget(String target) {
        return target.length() <= 256 && (target.isEmpty() || ResourceLocation.tryParse(target) != null);
    }
}
