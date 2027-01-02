package peak.reallypeak.client.photon.data.model;

import peak.reallypeak.client.photon.data.EntityTextureResolver;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigSetter;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.*;
import lombok.AccessLevel;
import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@SuppressWarnings({"unused", "unchecked"})
@OnlyIn(Dist.CLIENT)
@LDLRegisterClient(name = "epicfight_model", registry = "photon:model_source")
public class LivingEpicFightDynamicMesh implements IDynamicMesh, IModelSource {

    //  config

    /**
     * Determine which skinned meshes this source bakes
     */
    public enum PartSelection {

        BODY,
        ///All armor meshes only (filtered by armorTextureFilter if set).
        ARMOR_ONLY,
        /// DEFAULT
        BODY_AND_ARMOR
    }

    @Getter
    @Configurable(name = "LivingEpicFightDynamicMesh.subtractEyeHeight",
            tips = "photon.model_source.epicfight_model.subtract_eye_height.tips")
    @Persisted
    private boolean subtractEyeHeight = false;

    /**
     * Include mesh parts the game currently hides (first-person hiding, armor covers, etc.)
     */
    @Getter
    @Configurable(name = "LivingEpicFightDynamicMesh.includeHidden",
            tips = "photon.model_source.epicfight_model.include_hidden.tips")
    @Persisted
    private boolean includeHidden = false;

    @Getter
    @Configurable(name = "LivingEpicFightDynamicMesh.partSelection",
            tips = "photon.model_source.epicfight_model.part_selection.tips")
    @Persisted
    private PartSelection partSelection = PartSelection.BODY_AND_ARMOR;

    /**
     * If non-empty, only armor pieces whose texture resource location ends with this string are
     * included (e.g. "layer_1" for vanilla armor layer 1). Empty = all armor.
     */
    @Getter
    @Configurable(name = "LivingEpicFightDynamicMesh.armorTextureFilter",
            tips = "photon.model_source.epicfight_model.armor_texture_filter.tips")
    @Persisted
    private String armorTextureFilter = "";

    /**
     * Each new particle keeps the pose the entity had at its birth. Use World simulation space.
     */
    @Getter
    @Configurable(name = "LivingEpicFightDynamicMesh.snapshotMode",
            tips = "photon.model_source.epicfight_model.snapshot_mode.tips")
    @Persisted
    private boolean snapshotMode = false;

    /** How many distinct frozen poses can be visible at once. */
    @Getter
    @Configurable(name = "LivingEpicFightDynamicMesh.snapshotSlots",
            tips = "photon.model_source.epicfight_model.snapshot_slots.tips")
    @ConfigNumber(range = {1, 64}, wheel = 1)
    @Persisted
    private int snapshotSlots = 16;

    /** Bake the entity's body yaw into each snapshot; untick if the emitter already rotates particles. */
    @Getter
    @Configurable(name = "LivingEpicFightDynamicMesh.snapshotFreezeFacing",
            tips = "photon.model_source.epicfight_model.snapshot_freeze_facing.tips")
    @Persisted
    private boolean snapshotFreezeFacing = true;

    /**
     * VFX graphs: put the mesh where the entity is, facing the way it faces. Off: model space, at the
     * effect object.
     */
    @Getter
    @Configurable(name = "LivingEpicFightDynamicMesh.vfxPlaceOnEntity",
            tips = "photon.model_source.epicfight_model.vfx_place_on_entity.tips")
    @Persisted
    private boolean vfxPlaceOnEntity = true;

    @Configurable(name = "LivingEpicFightDynamicMesh.InfoThing",
            tips = "photon.model_source.epicfight_model.info.tips")
    private boolean InfoThing;


    /**
     * true: registered template. false: runtime bound to one entity.
     */
    @Getter(AccessLevel.NONE)
    private final boolean editorPreview;

    @Getter(onMethod_ = @Nullable)
    private Entity entity;
    private LivingEntityPatch<?> entityPatch;
    private AssetAccessor<SkinnedMesh> meshAccessor;

    //Cache
    private PhotonMesh topology = PhotonMesh.EMPTY;
    private boolean topologyBuilt = false;
    private int topologySignature;
    private float[] geometry = new float[0];
    private long revision = 1;
    private OpenMatrix4f[] lastPoses;
    private OpenMatrix4f[] scratch;
    @Nullable
    private PhotonMesh cachedMesh;
    private long cachedMeshRevision = -1;
    /** One list per submesh of {@link #topology}. */
    private List<List<TextureLayer>> textureLayers = List.of();
    @Nullable
    private IModelSource texturedView;

    private record Piece(SkinnedMesh mesh, TextureLayer layer) {
    }


    /**
     * Editor/registry constructor: unbound, lazily resolves the local player for preview.
     */
    public LivingEpicFightDynamicMesh() {
        this.editorPreview = true;
    }

    /**
     * Runtime constructor: bound to one entity, never falls back to the local player
     */
    private LivingEpicFightDynamicMesh(Entity entity, boolean subtractEyeHeight,
                                       boolean includeHidden, PartSelection partSelection,
                                       String armorTextureFilter) {
        this.editorPreview = false;
        this.entity = entity;
        this.subtractEyeHeight = subtractEyeHeight;
        this.includeHidden = includeHidden;
        this.partSelection = partSelection == null ? PartSelection.BODY_AND_ARMOR : partSelection;
        this.armorTextureFilter = armorTextureFilter == null ? "" : armorTextureFilter;
    }

    public boolean isEditorTemplate() {
        return editorPreview;
    }

    /**
     * Factory used by the mixin: template >> runtime version bound to {@code entity} with the template's config.
     */
    public LivingEpicFightDynamicMesh createRuntime(Entity entity) {
        return new LivingEpicFightDynamicMesh(entity, subtractEyeHeight, includeHidden,
                partSelection, armorTextureFilter);
    }

    //  Config setters

    @ConfigSetter(field = "subtractEyeHeight")
    public void setSubtractEyeHeight(boolean subtractEyeHeight) {
        this.subtractEyeHeight = subtractEyeHeight;
        invalidate();
    }

    @ConfigSetter(field = "includeHidden")
    public void setIncludeHidden(boolean includeHidden) {
        this.includeHidden = includeHidden;
        invalidate();
    }

    @ConfigSetter(field = "partSelection")
    public void setPartSelection(PartSelection partSelection) {
        this.partSelection = partSelection == null ? PartSelection.BODY_AND_ARMOR : partSelection;
        invalidate();
    }

    @ConfigSetter(field = "armorTextureFilter")
    public void setArmorTextureFilter(String armorTextureFilter) {
        this.armorTextureFilter = armorTextureFilter == null ? "" : armorTextureFilter;
        invalidate();
    }

    @ConfigSetter(field = "InfoThing")
    public void doNothing(boolean nothing) {
    }


    private boolean ensureBound() {
        if (editorPreview) {
            // preview: follow the local player; rebind if the player instance changed
            var player = Minecraft.getInstance().player;
            if (player == null) return false;
            if (entity != player) {
                invalidate();
                entity = player;
            }
        }
        if (entity == null || !entity.isAlive()) return false;
        if (entityPatch == null) {
            entityPatch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);
            if (entityPatch == null) return false;
        }
        // Re-fetch the accessor every refresh: a resource reload swaps the renderer's accessor.
        var renderer = RenderEngine.getInstance().getEntityRenderer(entityPatch.getOriginal());
        if (renderer == null) return false;
        var accessor = renderer.getMeshProvider(entityPatch);
        if (accessor == null || accessor.isEmpty()) return false;
        meshAccessor = accessor;
        return true;
    }

    //Mesh selection

    private List<Piece> collectPieces(LivingEntityPatch<?> patch, SkinnedMesh body) {
        var pieces = new ArrayList<Piece>();
        if (partSelection != PartSelection.ARMOR_ONLY) {
            var texture = EntityTextureResolver.bodyTexture(patch.getOriginal());
            pieces.add(new Piece(body, new TextureLayer(texture, -1)));
        }
        if (partSelection != PartSelection.BODY) {
            for (var armor : EFPhotonMeshUtil.collectArmorEntries(patch)) {
                var texture = armor.texture();
                if (armorTextureFilter != null && !armorTextureFilter.isEmpty()
                        && (texture == null || !EntityTextureResolver.matchesFilter(texture, armorTextureFilter))) {
                    continue;
                }
                var shown = texture != null ? texture : MissingTextureAtlasSprite.getLocation();
                pieces.add(new Piece(armor.mesh(), new TextureLayer(shown, armor.tint())));
            }
        }
        return pieces;
    }

    private void refresh() {
        if (!ensureBound()) {
            if (topologyBuilt) {
                topology = PhotonMesh.EMPTY;
                topologyBuilt = false;
                topologySignature = 0;
                lastPoses = null;
                geometry = new float[0];
                cachedMesh = null;
                cachedMeshRevision = -1;
                textureLayers = List.of();
                revision++;
            }
            return;
        }

        Armature armature = entityPatch.getArmature();
        OpenMatrix4f[] poses = armature.getPoseMatrices();
        var pieces = collectPieces(entityPatch, meshAccessor.get());
        List<SkinnedMesh> meshes = pieces.stream().map(Piece::mesh).toList();
        List<List<TextureLayer>> layers = pieces.stream().map(piece -> List.of(piece.layer())).toList();

        // subtract by the entity's current eye height so its feet land at entity.getY() properly
        float yOffset = subtractEyeHeight ? -entityPatch.getOriginal().getEyeHeight() : 0f;

        // textures too: the atlas is cached per topology, so a new skin or armor dye needs a new one
        int signature = 31 * signatureOf(meshes, yOffset, includeHidden) + layers.hashCode();
        boolean topologyChanged = !topologyBuilt || signature != topologySignature;
        if (topologyChanged) {
            topology = EFPhotonMeshUtil.bakeSubmeshes(meshes, armature, poses, yOffset, includeHidden);
            textureLayers = layers;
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
                offset = EFPhotonMeshUtil.skinInto(geometry, offset, mesh, armature, poses,
                        scratch, yOffset, includeHidden);
            }
            revision++;
        }
    }

    /**
     * Vertex count/order changes when the mesh set changes, a part is hidden/shown (only when
     * {@code !includeHidden}), the Y shift changes, or hidden-inclusion toggles.
     */
    private static int signatureOf(List<SkinnedMesh> meshes, float yOffset, boolean includeHidden) {
        int h = 1;
        for (SkinnedMesh mesh : meshes) {
            h = 31 * h + System.identityHashCode(mesh);
            if (!includeHidden) {
                for (var part : mesh.getAllParts()) h = 31 * h + (part.isHidden() ? 1 : 0);
            }
        }
        h = 31 * h + Float.floatToIntBits(yOffset);
        h = 31 * h + (includeHidden ? 1 : 0);
        return h;
    }

    /**
     * Cheap dirty check — compare against the last snapshot of the (shared, mutated-in-place) pose array.
     */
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

    //  IDynamicMesh

    @Override
    public IDynamicMesh asDynamic() {
        return this;
    }

    @Override
    public PhotonMesh topology() {
        refresh();
        return topology;
    }

    @Override
    public long revision() {
        refresh();
        return revision;
    }

    @Override
    public float[] geometry() {
        refresh();
        return geometry;
    }

    //  IModelSource

    /**
     * How VFX graphs bind this model is that they hold a fresh copy of the template and ask it who it is for this effect.
     * Particle emitters never call this; the executor mixin binds those.
     */
    @Override
    public IModelSource taken(Moment moment) {
        if (!editorPreview) return this;
        // the editor's scene is not the game world: keep previewing the local player there
        if (moment.level() != Minecraft.getInstance().level) return this;
        if (!(moment.owner() instanceof LivingEntity owner)) return EpicFightMeshView.blank();

        var runtime = new LivingEpicFightDynamicMesh(owner,
                subtractEyeHeight && !vfxPlaceOnEntity, // a placed mesh already has its feet on the ground
                includeHidden, partSelection, armorTextureFilter);
        var view = EpicFightMeshView.following(runtime, vfxPlaceOnEntity, snapshotMode);
        view.shown(moment);
        return view;
    }

    @Override
    public IModelSource textured() {
        if (texturedView == null) {
            texturedView = EpicFightMeshView.following(this, false, false).textured();
        }
        return texturedView;
    }

    @Override
    public IModelSource still() {
        return EpicFightMeshView.following(this, false, true);
    }

    // read after topology(), which refreshes; these do not

    long currentRevision() {
        return revision;
    }

    float[] currentGeometry() {
        return geometry;
    }

    List<List<TextureLayer>> currentLayers() {
        return textureLayers;
    }

    @Nullable
    LivingEntityPatch<?> patch() {
        return entityPatch;
    }

    @Override
    public PhotonMesh getMesh() {
        refresh();
        if (topology.isEmpty()) {
            cachedMesh = null;
            cachedMeshRevision = -1;
            return topology;
        }
        if (cachedMesh != null && cachedMeshRevision == revision) return cachedMesh;
        cachedMesh = topology.withGeometry(geometry, this::tangents, revision);
        cachedMeshRevision = revision;
        return cachedMesh;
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
        textureLayers = List.of();
        revision++;
        entityPatch = null;
        meshAccessor = null;
        // entity stays cuz it's the binding target (runtime) or the preview player (editor)
    }

    @Override
    public IModelSource copy() {
        if (!editorPreview) return this;
        var copy = new LivingEpicFightDynamicMesh();
        copy.subtractEyeHeight = this.subtractEyeHeight;
        copy.includeHidden = this.includeHidden;
        copy.partSelection = this.partSelection;
        copy.armorTextureFilter = this.armorTextureFilter;
        copy.snapshotMode = this.snapshotMode;
        copy.snapshotSlots = this.snapshotSlots;
        copy.snapshotFreezeFacing = this.snapshotFreezeFacing;
        copy.vfxPlaceOnEntity = this.vfxPlaceOnEntity;
        return copy;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LivingEpicFightDynamicMesh other)) return false;
        if (editorPreview != other.editorPreview) return false;
        if (!editorPreview) return false;
        return subtractEyeHeight == other.subtractEyeHeight
                && includeHidden == other.includeHidden
                && partSelection == other.partSelection
                && Objects.equals(armorTextureFilter, other.armorTextureFilter)
                && snapshotMode == other.snapshotMode
                && snapshotSlots == other.snapshotSlots
                && snapshotFreezeFacing == other.snapshotFreezeFacing
                && vfxPlaceOnEntity == other.vfxPlaceOnEntity;
    }

    @Override
    public int hashCode() {
        return editorPreview
                ? Objects.hash(subtractEyeHeight, includeHidden, partSelection, armorTextureFilter,
                        snapshotMode, snapshotSlots, snapshotFreezeFacing,
                        vfxPlaceOnEntity)
                : System.identityHashCode(this);
    }
}