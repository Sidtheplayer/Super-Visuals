package peak.reallypeak.client.photon.data.model;

import com.lowdragmc.photon.client.gameobject.emitter.data.model.IModelSource;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.MultiMeshModelSource;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.PhotonMesh;
import com.lowdragmc.photon.client.gameobject.particle.TileParticle;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * <p>After images: each particle draws the pose the entity had when that particle was born.</p>
 * <p>Built on Photon's multi-mesh path: one slot per frozen pose, see {@link #pickMeshIndex} it returns the
 * particle's own slot instead of a weighted random one and Slot 0 stays empty and hides a particle.</p>
 * <p><b> Current Limitations: </b> every occupied slot is its own draw call. Once the slots wrap around, the oldest
 * after images disappear.</p>
 * <p>One instance per emitter runtime, never shared.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class SnapshotMeshSource extends MultiMeshModelSource {

    // global, so a slot's new contents never carry a revision its GPU backend already uploaded
    private static final AtomicLong REVISIONS = new AtomicLong();

    private static final class Slot implements IModelSource {
        private PhotonMesh mesh = PhotonMesh.EMPTY;
        private long generation;

        @Override
        public PhotonMesh getMesh() {
            return mesh;
        }

        @Override
        public void invalidate() {
        }

        @Override
        public IModelSource copy() {
            return this;
        }
    }

    private record Binding(int serial, int slot, long generation) {
    }

    private final LivingEpicFightDynamicMesh live;
    private final boolean freezeFacing;
    private final Slot[] slots;
    private final Map<TileParticle, Binding> bindings = new WeakHashMap<>();

    private int newest;
    private long lastRevision;
    private float lastYaw;

    public SnapshotMeshSource(LivingEpicFightDynamicMesh live, int slotCount, boolean freezeFacing) {
        this.live = live;
        this.freezeFacing = freezeFacing;
        this.slots = new Slot[Math.max(1, slotCount) + 1];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = new Slot();
            addSource(slots[i], 1f);
        }
    }

    public LivingEpicFightDynamicMesh live() {
        return live;
    }

    /** Gives {@code particle} the pose of this moment. Called at birth. */
    public void capture(TileParticle particle) {
        int slot = snapshot();
        bindings.put(particle, new Binding(particle.getSerial(), slot, slots[slot].generation));
    }

    /** Freezes the live pose, reusing the newest slot if nothing moved. 0 = nothing to freeze. */
    private int snapshot() {
        long revision = live.revision();
        var topology = live.topology();
        if (topology.isEmpty()) return 0;

        float yaw = facingYaw();
        if (newest != 0 && revision == lastRevision && yaw == lastYaw) return newest;

        newest = newest % (slots.length - 1) + 1;
        lastRevision = revision;
        lastYaw = yaw;

        var frozen = live.geometry().clone();
        if (freezeFacing) rotateY(frozen, (float) Math.toRadians(180f - yaw));

        var slot = slots[newest];
        slot.mesh = topology.withGeometry(frozen, null, REVISIONS.incrementAndGet());
        slot.generation++;
        return newest;
    }

    private float facingYaw() {
        if (!freezeFacing) return 0f;
        var entity = live.getEntity();
        if (entity instanceof LivingEntity living) return living.yBodyRot;
        return entity == null ? 0f : entity.getYRot();
    }

    /** Rotates positions and normals ({@code [x, y, z, nx, ny, nz]} per vertex) about the Y axis. */
    private static void rotateY(float[] geometry, float radians) {
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        for (int i = 0; i + 2 < geometry.length; i += 3) {
            float x = geometry[i];
            float z = geometry[i + 2];
            geometry[i] = x * cos + z * sin;
            geometry[i + 2] = z * cos - x * sin;
        }
    }

    @Override
    public int pickMeshIndex(TileParticle particle) {
        var binding = bindings.get(particle);
        // born before the mixin installed this source, or a recycled particle object
        if (binding == null || binding.serial() != particle.getSerial()) {
            capture(particle);
            binding = bindings.get(particle);
        }
        // its slot was reused: hide it, rather than jump to a newer pose
        return slots[binding.slot()].generation == binding.generation() ? binding.slot() : 0;
    }

    @Override
    public IModelSource copy() {
        return this;
    }

    // override to make sure render passes of two emitters must never merge
    @Override
    public boolean equals(Object o) {
        return this == o;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(this);
    }
}
