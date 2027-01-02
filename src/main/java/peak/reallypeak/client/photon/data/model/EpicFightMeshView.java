package peak.reallypeak.client.photon.data.model;

import com.lowdragmc.photon.client.gameobject.emitter.data.model.IDynamicMesh;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.IModelSource;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.PhotonMesh;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.TextureLayer;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import peak.reallypeak.mixin.ModelTextureInvoker;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * <p>One way of looking at an Epic Fight pose, for Photon to draw. It can</p>
 * <ul>
 * <li>stand where the entity stands, whatever the effect object's transform is (VFX graphs),</li>
 * <li>carry the entity's own textures, body and armor in one atlas ("The Model's Own"),</li>
 * <li>hold still (snapshots, and meshes broken into pieces).</li>
 * </ul>
 * <p>The plain and textured views of a pose share one {@link Pose}, so they never disagree.</p>
 * <p> Compared by identity: two entities must never merge into one render pass in batching...</p>
 */
@OnlyIn(Dist.CLIENT)
public final class EpicFightMeshView implements IModelSource, IDynamicMesh {

    // global, so new contents never carry a revision some GPU buffer already uploaded
    private static final AtomicLong REVISIONS = new AtomicLong();

    private static final class Pose {
        @Nullable
        final LivingEpicFightDynamicMesh live; // null: only ever holds what store() gave it
        final boolean placed;
        final boolean freeze;
        final Matrix4f placement = new Matrix4f();

        PhotonMesh topology = PhotonMesh.EMPTY;
        List<List<TextureLayer>> layers = List.of();
        float[] geometry = new float[0];
        long revision;

        private long seenLive = -1;
        private final Matrix4f seenPlacement = new Matrix4f();

        Pose(@Nullable LivingEpicFightDynamicMesh live, boolean placed, boolean freeze) {
            this.live = live;
            this.placed = placed;
            this.freeze = freeze;
        }

        boolean done() {
            return live == null || (freeze && !topology.isEmpty());
        }

        void update() {
            if (done()) return;
            if (live == null) return;
            var now = live.topology(); // refreshes
            if (now.isEmpty()) {
                // a dead entity keeps its last pose, so death effects have something to work with
                var entity = live.getEntity();
                boolean dead = entity != null && !entity.isAlive();
                if (!dead && !topology.isEmpty()) {
                    store(PhotonMesh.EMPTY, List.of(), new float[0]);
                    seenLive = -1;
                }
                return;
            }
            long liveRevision = live.currentRevision();
            if (now == topology && liveRevision == seenLive && placement.equals(seenPlacement)) return;

            var moved = live.currentGeometry().clone();
            if (placed) transform(moved, placement);
            store(now, live.currentLayers(), moved);
            seenLive = liveRevision;
            seenPlacement.set(placement);
        }

        void store(PhotonMesh topology, List<List<TextureLayer>> layers, float[] geometry) {
            this.topology = topology;
            this.layers = layers;
            this.geometry = geometry;
            this.revision = REVISIONS.incrementAndGet();
        }
    }

    private final Pose pose;
    private final boolean textured;
    @Nullable
    private EpicFightMeshView texturedView;

    private PhotonMesh mesh = PhotonMesh.EMPTY;
    @Nullable
    private PhotonMesh builtShape;
    private long builtRevision = -1;

    private EpicFightMeshView(Pose pose, boolean textured) {
        this.pose = pose;
        this.textured = textured;
    }

    /**
     * Follows {@code live}; {@code placed} puts it where the entity is, see {@link #shown}.
     */
    static EpicFightMeshView following(LivingEpicFightDynamicMesh live, boolean placed, boolean freeze) {
        return new EpicFightMeshView(new Pose(live, placed, freeze), false);
    }

    /**
     * Empty until {@link #store} is called.
     */
    static EpicFightMeshView blank() {
        return new EpicFightMeshView(new Pose(null, false, true), false);
    }

    void store(PhotonMesh topology, List<List<TextureLayer>> layers, float[] geometry) {
        pose.store(topology, layers, geometry);
    }

    @Override
    public PhotonMesh getMesh() {
        pose.update();
        if (pose.topology.isEmpty()) return PhotonMesh.EMPTY;
        var shape = textured
                ? ModelTextureInvoker.superVisuals$of(pose.topology, pose.layers).mesh() // cached per topology
                : pose.topology;
        if (shape != builtShape || builtRevision != pose.revision) {
            mesh = shape.withGeometry(pose.geometry, null, pose.revision);
            builtShape = shape;
            builtRevision = pose.revision;
        }
        return mesh;
    }

    @Override
    public int texture() {
        if (!textured) return 0;
        pose.update();
        if (pose.topology.isEmpty()) return 0;
        return ModelTextureInvoker.superVisuals$of(pose.topology, pose.layers).texture().id();
    }

    @Override
    public IModelSource textured() {
        if (textured) return this;
        if (texturedView == null) texturedView = new EpicFightMeshView(pose, true);
        return texturedView;
    }

    /**
     * Called every frame the effect shows it: keeps the pose where the entity is.
     */
    @Override
    public void shown(Moment moment) {
        if (!pose.placed || pose.done()) return;
        if (pose.live == null) return;
        pose.live.topology(); // binds the patch if that has not happened yet
        var patch = pose.live.patch();
        if (patch == null) return;

        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        var position = patch.getOriginal().getPosition(partial);
        // the same model → world composition the joint executors use
        OpenMatrix4f m = new OpenMatrix4f().rotateDeg(180f, Vec3f.Y_AXIS).mulBack(patch.getModelMatrix(partial));
        var model = new Matrix4f(
                m.m00, m.m01, m.m02, m.m03,
                m.m10, m.m11, m.m12, m.m13,
                m.m20, m.m21, m.m22, m.m23,
                m.m30, m.m31, m.m32, m.m33);
        pose.placement.set(moment.toLocal(new Vector3d(position.x, position.y, position.z)).mul(model));
    }

    private static void transform(float[] geometry, Matrix4f place) {
        var turn = place.normal(new Matrix3f());
        var point = new Vector3f();
        for (int i = 0; i + 5 < geometry.length; i += PhotonMesh.FLOATS_PER_GEOMETRY) {
            place.transformPosition(point.set(geometry[i], geometry[i + 1], geometry[i + 2]));
            geometry[i] = point.x;
            geometry[i + 1] = point.y;
            geometry[i + 2] = point.z;
            turn.transform(point.set(geometry[i + 3], geometry[i + 4], geometry[i + 5])).normalize();
            geometry[i + 3] = point.x;
            geometry[i + 4] = point.y;
            geometry[i + 5] = point.z;
        }
    }

    /**
     * For meshes broken into pieces. The default would lose the textures.
     */
    @Override
    public IModelSource still() {
        pose.update();
        if (pose.done()) return this;
        var frozen = following(pose.live, pose.placed, true);
        frozen.pose.placement.set(pose.placement);
        return frozen;
    }

    @Override
    @Nullable
    public IDynamicMesh asDynamic() {
        return pose.done() ? null : this;
    }

    @Override
    public PhotonMesh topology() {
        return getMesh().topology();
    }

    @Override
    public long revision() {
        getMesh();
        return pose.revision;
    }

    @Override
    public float[] geometry() {
        getMesh();
        return pose.geometry;
    }

    @Override
    public void invalidate() {
    }

    @Override
    public IModelSource copy() {
        return this;
    }
}
