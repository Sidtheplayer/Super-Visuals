package peak.reallypeak.client.photon.data.model;

import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigSetter;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.events.engine.RenderEngine;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.List;
import java.util.Objects;


@SuppressWarnings("unchecked")
@OnlyIn(Dist.CLIENT)
@LDLRegisterClient(name = "epicfight_model", registry = "photon:model_source")
public class LivingEpicFightDynamicMesh implements IDynamicMesh, IModelSource {

    // ---- config (template only) -------------------------------
    @Configurable(name = "LivingEpicFightDynamicMesh.subtractEyeHeight",
            tips = "photon.model_source.epicfight_model.subtract_eye_height.tips")
    @Persisted
    private boolean subtractEyeHeight = false;

    @Configurable(name = "LivingEpicFightDynamicMesh.InfoThing",
            tips = "photon.model_source.epicfight_model.info.tips")
    private int InfoThing;


    /** true: registered template, previews local player. false: runtime, bound to one entity. */
    private final boolean editorPreview;


    @Nullable private Entity entity;
    @Nullable private LivingEntityPatch<?> entityPatch;
    @Nullable private AssetAccessor<SkinnedMesh> meshAccessor;


    private PhotonMesh topology = PhotonMesh.EMPTY;
    private boolean topologyBuilt = false;
    private int topologySignature;
    private float[] geometry = new float[0];
    private long revision = 1; // 0 is the topology's own rest pose
    private OpenMatrix4f[] lastPoses;
    private OpenMatrix4f[] scratch;
    @Nullable private PhotonMesh cachedMesh;
    private long cachedMeshRevision = -1;

    /** Editor / registry constructor: lazily resolves the local player's mesh for preview. */
    public LivingEpicFightDynamicMesh() {
        this.editorPreview = true;
    }

    /** Runtime constructor: bound to singel entity */
    public LivingEpicFightDynamicMesh(@Nullable Entity entity, boolean subtractEyeHeight) {
        this.editorPreview = false;
        this.entity = entity;
        this.subtractEyeHeight = subtractEyeHeight;
    }

    public boolean isEditorTemplate() {
        return editorPreview;
    }

    public boolean isSubtractEyeHeight() {
        return subtractEyeHeight;
    }


    @ConfigSetter(field = "subtractEyeHeight")
    public void setSubtractEyeHeight(boolean subtractEyeHeight) {
        this.subtractEyeHeight = subtractEyeHeight;
        invalidate();
    }

    @ConfigSetter(field = "InfoThing")
    public void doNothing(boolean nothing) {
    }


    private boolean ensureBound() {
        return editorPreview ? ensurePreviewBound() : ensureRuntimeBound();
    }

    /** Runtime: resolve THIS entity. Retries while empty. Never touching the stale local player. */
    private boolean ensureRuntimeBound() {
        if (entity == null || !entity.isAlive()) return false;
        var patch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);
        if (patch == null) return false;
        entityPatch = patch;
        var renderer = RenderEngine.getInstance().getEntityRenderer(patch.getOriginal());
        if (renderer == null) return false;
        var accessor = renderer.getMeshProvider(patch);
        if (accessor == null || accessor.isEmpty()) return false;
        meshAccessor = accessor;
        return true;
    }


    private boolean ensurePreviewBound() {
        if (entityPatch != null && meshAccessor != null && !meshAccessor.isEmpty()) return true;
        var player = Minecraft.getInstance().player;
        if (player == null) return false;
        var patch = EpicFightCapabilities.getEntityPatch(player, LivingEntityPatch.class);
        if (patch == null) return false;
        var renderer = RenderEngine.getInstance().getEntityRenderer(patch.getOriginal());
        if (renderer == null) return false;
        var accessor = renderer.getMeshProvider(patch);
        if (accessor == null || accessor.isEmpty()) return false;
        entityPatch = patch;
        meshAccessor = accessor;
        return true;
    }


    private void refresh() {
        if (!ensureBound()) {
            if (topologyBuilt) {
                topology = PhotonMesh.EMPTY;
                topologyBuilt = false;
                topologySignature = 0;
                lastPoses = null;
                geometry = new float[0];
                revision++;
            }
            return;
        }

        Armature armature = entityPatch.getArmature();
        OpenMatrix4f[] poses = armature.getPoseMatrices();
        List<SkinnedMesh> meshes = EFPhotonMeshUtil.collectMeshes(entityPatch, meshAccessor.get());

        //try to subtract by the entity's current eye height so its feet land at entity.getY() properly (I dunno if it actually lands at feet)
        float yOffset = subtractEyeHeight ? -entityPatch.getOriginal().getEyeHeight() : 0f;

        int signature = signatureOf(meshes, yOffset);
        boolean topologyChanged = !topologyBuilt || signature != topologySignature;
        if (topologyChanged) {
            topology = EFPhotonMeshUtil.bakeMeshes(meshes, armature, poses, yOffset);
            topologySignature = signature;
            topologyBuilt = true;
            geometry = new float[topology.vertexCount() * PhotonMesh.FLOATS_PER_GEOMETRY];
        }
        if (scratch == null || scratch.length != poses.length) {
            scratch = OpenMatrix4f.allocateMatrixArray(poses.length);
        }
        if (topologyChanged || posesChanged(poses)) {
            int offset = 0;
            for (SkinnedMesh mesh : meshes) {
                offset = EFPhotonMeshUtil.skinInto(geometry, offset, mesh, armature, poses, scratch, yOffset);
            }
            revision++;
        }
    }

    private static int signatureOf(List<SkinnedMesh> meshes, float yOffset) {
        int h = 1;
        for (SkinnedMesh mesh : meshes) {
            h = 31 * h + System.identityHashCode(mesh);
            for (var part : mesh.getAllParts()) h = 31 * h + (part.isHidden() ? 1 : 0);
        }
        h = 31 * h + Float.floatToIntBits(yOffset);
        return h;
    }

    /** Cheap dirty check — compare against the last snapshot of the (shared, mutated-in-place) pose array */
    private boolean posesChanged(OpenMatrix4f[] now) {
        if (lastPoses == null || lastPoses.length != now.length) {
            lastPoses = OpenMatrix4f.allocateMatrixArray(now.length);
            for (int i = 0; i < now.length; i++) lastPoses[i].load(now[i]);
            return true;
        }
        boolean changed = false;
        for (int i = 0; i < now.length; i++) {
            if (!sameMatrix(lastPoses[i], now[i])) {
                lastPoses[i].load(now[i]);
                changed = true;
            }
        }
        return changed;
    }

    private static boolean sameMatrix(OpenMatrix4f a, OpenMatrix4f b) {
        return a.m00 == b.m00 && a.m01 == b.m01 && a.m02 == b.m02 && a.m03 == b.m03
                && a.m10 == b.m10 && a.m11 == b.m11 && a.m12 == b.m12 && a.m13 == b.m13
                && a.m20 == b.m20 && a.m21 == b.m21 && a.m22 == b.m22 && a.m23 == b.m23
                && a.m30 == b.m30 && a.m31 == b.m31 && a.m32 == b.m32 && a.m33 == b.m33;
    }

    // ---- IDynamicMesh ------
    @Override public IDynamicMesh asDynamic() { return this; }
    @Override public PhotonMesh topology()   { refresh(); return topology; }
    @Override public long revision()         { refresh(); return revision; }
    @Override public float[] geometry()      { refresh(); return geometry; }

    // ---- IModelSource -----
    @Override
    public PhotonMesh getMesh() {
        refresh();
        if (topology.isEmpty()) {
            // don't hand out a stale wrapper if empty....
            cachedMesh = null;
            cachedMeshRevision = -1;
            return topology;
        }
        if (cachedMesh != null && cachedMeshRevision == revision) {
            return cachedMesh;
        }
        cachedMesh = topology.withGeometry(geometry, this::tangents, revision);
        cachedMeshRevision = revision;
        return cachedMesh;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        var other = (LivingEpicFightDynamicMesh) o;
        if (!editorPreview || !other.editorPreview) return false;
        return subtractEyeHeight == other.subtractEyeHeight && InfoThing == other.InfoThing;
    }

    @Override
    public int hashCode() {
        return editorPreview
                ? Objects.hash(subtractEyeHeight, InfoThing)
                : System.identityHashCode(this);
    }

    @Override
    public void invalidate() {
        topology = PhotonMesh.EMPTY;
        topologyBuilt = false;
        topologySignature = 0;
        lastPoses = null;
        geometry = new float[0];
        scratch = null;
        cachedMesh = null;
        cachedMeshRevision = -1;
        revision++;
        entityPatch = null;
        meshAccessor = null;
    }

    @Override
    public IModelSource copy() {
        if (!editorPreview) return this;
        var copy = new LivingEpicFightDynamicMesh();
        copy.subtractEyeHeight = this.subtractEyeHeight;
        copy.InfoThing = this.InfoThing;
        return copy;
    }
}