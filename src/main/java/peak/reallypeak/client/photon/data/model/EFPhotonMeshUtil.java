package peak.reallypeak.client.photon.data.model;

import com.lowdragmc.photon.client.gameobject.emitter.data.model.IModelSource;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.PhotonMesh;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.MeshData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector4f;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.client.model.VertexBuilder;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.EntitySnapshot;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.events.engine.RenderEngine;
import yesman.epicfight.client.renderer.patched.entity.PatchedEntityRenderer;
import yesman.epicfight.client.renderer.patched.layer.WearableItemLayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SuppressWarnings("unused")
@OnlyIn(Dist.CLIENT)
public class EFPhotonMeshUtil {
    /// Used AI to generate other util methods based on previous methods, cannot be bother with tedious math work
    private EFPhotonMeshUtil() {}

    // ---- EpicFight skinned mesh → PhotonMesh ------------------------------------------------

    public static PhotonMesh getPhotonMesh(LivingEntityPatch<?> entityPatch, OpenMatrix4f[] poseMatrices, float yOffset) {
        return getPhotonMesh(entityPatch, poseMatrices, yOffset, false);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static PhotonMesh getPhotonMesh(LivingEntityPatch<?> entityPatch, OpenMatrix4f[] poseMatrices,
                                           float yOffset, boolean includeHidden) {
        PatchedEntityRenderer patchedrenderer = RenderEngine.getInstance().getEntityRenderer(entityPatch.getOriginal());
        if (patchedrenderer == null) return PhotonMesh.EMPTY;
        AssetAccessor<SkinnedMesh> meshAccessor = patchedrenderer.getMeshProvider(entityPatch);
        if (meshAccessor == null || meshAccessor.isEmpty()) return PhotonMesh.EMPTY;
        List<SkinnedMesh> skinnedMeshList = collectMeshes(entityPatch, meshAccessor.get());
        return bakeMeshes(skinnedMeshList, entityPatch.getArmature(), poseMatrices, yOffset, includeHidden);
    }

    /**
     * Patch mesh only — the entity's base {@link SkinnedMesh} from its renderer, no armor meshes.
     */
    public static PhotonMesh getPhotonMeshBodyOnly(LivingEntityPatch<?> entityPatch, OpenMatrix4f[] poseMatrices,
                                                   float yOffset) {
        return getPhotonMeshBodyOnly(entityPatch, poseMatrices, yOffset, false);
    }

    /** Patch mesh only, optionally including parts the game currently hides (first-person, armor covers, etc.). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static PhotonMesh getPhotonMeshBodyOnly(LivingEntityPatch<?> entityPatch, OpenMatrix4f[] poseMatrices,
                                                   float yOffset, boolean includeHidden) {
        PatchedEntityRenderer patchedrenderer = RenderEngine.getInstance().getEntityRenderer(entityPatch.getOriginal());
        if (patchedrenderer == null) return PhotonMesh.EMPTY;
        AssetAccessor<SkinnedMesh> meshAccessor = patchedrenderer.getMeshProvider(entityPatch);
        if (meshAccessor == null || meshAccessor.isEmpty()) return PhotonMesh.EMPTY;
        SkinnedMesh body = meshAccessor.get();
        if (body == null) return PhotonMesh.EMPTY;
        return bakeMeshes(collectBodyMesh(entityPatch, body), entityPatch.getArmature(),
                poseMatrices, yOffset, includeHidden);
    }

    /** For AfterImages -- gets PoseMatrices from {@link EntitySnapshot}. */
    public static MeshData getEntitySnapShotPhotonMeshData(LivingEntityPatch<?> entityPatch) {
        var snapshot = entityPatch.captureEntitySnapshot();
        var mesh = getPhotonMesh(entityPatch, snapshot.poseMatrices(), 0.0f);
        var modelSource = new StaticMeshSource(mesh);
        return new MeshData(modelSource);
    }

    /** Body mesh + any worn armor meshes. */
    public static List<SkinnedMesh> collectMeshes(LivingEntityPatch<?> patch, SkinnedMesh body) {
        List<SkinnedMesh> meshes = new ArrayList<>();
        meshes.add(body);
        for (ItemStack stack : patch.getOriginal().getArmorSlots()) {
            if (!(stack.getItem() instanceof ArmorItem)) continue;
            SkinnedMesh armor = WearableItemLayer.getCachedModel(stack.getItem());
            if (armor != null) meshes.add(armor);
        }
        return meshes;
    }

    /** Body mesh only — the patch's own mesh, no armor. */
    public static List<SkinnedMesh> collectBodyMesh(LivingEntityPatch<?> patch, SkinnedMesh body) {
        return List.of(body);
    }

    // ---- skinned mesh → geometry array (dynamic) --------------------------------------------

    /// ** Used to transition mesh when the skinnedMesh topology is dynamically changing
    public static int skinInto(float[] out, int offset, SkinnedMesh mesh, Armature armature,
                               OpenMatrix4f[] rawPoses, OpenMatrix4f[] scratch, float yOffset) {
        return skinInto(out, offset, mesh, armature, rawPoses, scratch, yOffset, false);
    }

    /**
     * Same as {@link #skinInto(float[], int, SkinnedMesh, Armature, OpenMatrix4f[], OpenMatrix4f[], float)}
     * but {@code includeHidden} lets hidden parts contribute too.
     * <p>!! Must match the {@code includeHidden} passed to {@link #bakeMeshes} that produced the
     * topology this buffer is skinned for — otherwise vertex counts diverge.</p>
     */
    public static int skinInto(float[] out, int offset, SkinnedMesh mesh, Armature armature,
                               OpenMatrix4f[] rawPoses, OpenMatrix4f[] scratch, float yOffset,
                               boolean includeHidden) {
        Vector4f pos = new Vector4f();
        Vector3f norm = new Vector3f();

        for (SkinnedMesh.SkinnedMeshPart part : mesh.getAllParts()) {
            if (!includeHidden && part.isHidden()) continue;
            OpenMatrix4f transform = part.getVanillaPartTransform();
            for (int i = 0; i < rawPoses.length; i++) {
                scratch[i].load(rawPoses[i]);
                scratch[i].mulBack(armature.searchJointById(i).getToOrigin());
                if (transform != null) scratch[i].mulBack(transform);
            }
            List<VertexBuilder> verts = part.getVertices();
            for (int i = 0; i + 2 < verts.size(); i += 3) {
                offset = writeCorner(out, offset, mesh, verts.get(i), scratch, pos, norm, yOffset);
                offset = writeCorner(out, offset, mesh, verts.get(i + 1), scratch, pos, norm, yOffset);
                offset = writeCorner(out, offset, mesh, verts.get(i + 2), scratch, pos, norm, yOffset);
            }
        }
        return offset;
    }

    private static int writeCorner(float[] out, int o, SkinnedMesh mesh, VertexBuilder vi,
                                   OpenMatrix4f[] poses, Vector4f pos, Vector3f norm, float yOffset) {
        mesh.getVertexPosition(vi.position, pos, poses);
        mesh.getVertexNormal(vi.position, vi.normal, norm, poses);
        out[o] = pos.x;
        out[o + 1] = pos.y + yOffset;
        out[o + 2] = pos.z;
        out[o + 3] = norm.x;
        out[o + 4] = norm.y;
        out[o + 5] = norm.z;
        return o + 6;
    }

    // ---- skinned mesh → PhotonMesh (bake) ---------------------------------------------------

    public static PhotonMesh bakeMeshes(List<SkinnedMesh> meshes, Armature armature,
                                        OpenMatrix4f[] poses, float yOffset) {
        return bakeMeshes(meshes, armature, poses, yOffset, false);
    }

    public static PhotonMesh bakeMeshes(List<SkinnedMesh> meshes, Armature armature,
                                        OpenMatrix4f[] poses, float yOffset, boolean includeHidden) {
        PhotonMesh.Builder builder = new PhotonMesh.Builder();
        for (SkinnedMesh mesh : meshes) bakeMeshInto(builder, mesh, armature, poses, yOffset, includeHidden);
        return builder.build();
    }

    /** Like {@link #bakeMeshes}, with one submesh per skinned mesh so each can have its own texture. */
    public static PhotonMesh bakeSubmeshes(List<SkinnedMesh> meshes, Armature armature,
                                           OpenMatrix4f[] poses, float yOffset, boolean includeHidden) {
        PhotonMesh.Builder builder = new PhotonMesh.Builder();
        for (SkinnedMesh mesh : meshes) {
            bakeMeshInto(builder, mesh, armature, poses, yOffset, includeHidden);
            builder.endSubmesh();
        }
        return builder.build();
    }

    /** Convenience: bake a single skinned mesh. */
    public static PhotonMesh bakeMesh(SkinnedMesh mesh, Armature armature,
                                      OpenMatrix4f[] poses, float yOffset, boolean includeHidden) {
        PhotonMesh.Builder builder = new PhotonMesh.Builder();
        bakeMeshInto(builder, mesh, armature, poses, yOffset, includeHidden);
        return builder.build();
    }

    public static void bakeMeshInto(PhotonMesh.Builder builder, SkinnedMesh mesh, Armature armature,
                                    OpenMatrix4f[] rawPoses, float yOffset) {
        bakeMeshInto(builder, mesh, armature, rawPoses, yOffset, false);
    }

    public static void bakeMeshInto(PhotonMesh.Builder builder, SkinnedMesh mesh, Armature armature,
                                    OpenMatrix4f[] rawPoses, float yOffset, boolean includeHidden) {
        OpenMatrix4f[] combined = OpenMatrix4f.allocateMatrixArray(rawPoses.length);
        Vector4f pos = new Vector4f();
        Vector3f norm = new Vector3f();

        for (SkinnedMesh.SkinnedMeshPart part : mesh.getAllParts()) {
            if (!includeHidden && part.isHidden()) continue;
            OpenMatrix4f transform = part.getVanillaPartTransform();
            for (int i = 0; i < rawPoses.length; i++) {
                combined[i].load(rawPoses[i]);
                combined[i].mulBack(armature.searchJointById(i).getToOrigin());
                if (transform != null) combined[i].mulBack(transform);
            }
            List<VertexBuilder> verts = part.getVertices();
            for (int i = 0; i + 2 < verts.size(); i += 3) {
                float[] a = vertexFloats(mesh, verts.get(i), combined, pos, norm, yOffset);
                float[] b = vertexFloats(mesh, verts.get(i + 1), combined, pos, norm, yOffset);
                float[] c = vertexFloats(mesh, verts.get(i + 2), combined, pos, norm, yOffset);
                builder.triangle(a, b, c);
            }
        }
    }

    private static float[] vertexFloats(SkinnedMesh mesh, VertexBuilder vi, OpenMatrix4f[] poses,
                                        Vector4f posScratch, Vector3f normScratch, float yOffset) {
        mesh.getVertexPosition(vi.position, posScratch, poses);
        mesh.getVertexNormal(vi.position, vi.normal, normScratch, poses);
        float[] uvs = mesh.uvs();
        return new float[]{
                posScratch.x, posScratch.y + yOffset, posScratch.z,
                uvs[vi.uv * 2], uvs[vi.uv * 2 + 1],
                normScratch.x, normScratch.y, normScratch.z
        };
    }

    public record TexturedMesh(@Nullable ResourceLocation texture, PhotonMesh mesh) {}

    /** Armor meshes only (no-body). */
    public static List<SkinnedMesh> collectArmorMeshes(LivingEntityPatch<?> patch) {
        List<SkinnedMesh> meshes = new ArrayList<>();
        for (ItemStack stack : patch.getOriginal().getArmorSlots()) {
            if (!(stack.getItem() instanceof ArmorItem)) continue;
            SkinnedMesh armor = WearableItemLayer.getCachedModel(stack.getItem());
            if (armor != null) meshes.add(armor);
        }
        return meshes;
    }

    /**
     * All armor meshes baked into a single PhotonMesh, regardless of texture.
     * Only correct for emission-shape / geometry sampling — rendering it with one texture
     * will sample the wrong image for armor pieces with different textures.
     */
    public static PhotonMesh getPhotonMeshArmorOnly(LivingEntityPatch<?> patch,
                                                    OpenMatrix4f[] poses,
                                                    float yOffset,
                                                    boolean includeHidden) {
        List<SkinnedMesh> armor = collectArmorMeshes(patch);
        if (armor.isEmpty()) return PhotonMesh.EMPTY;
        return bakeMeshes(armor, patch.getArmature(), poses, yOffset, includeHidden);
    }

    /** Body mesh only (no armor), baked. */
    public static PhotonMesh getBodyMeshBaked(LivingEntityPatch<?> patch,
                                              OpenMatrix4f[] poses,
                                              float yOffset,
                                              boolean includeHidden) {
        SkinnedMesh body = resolveBodyMesh(patch);
        if (body == null) return PhotonMesh.EMPTY;
        return bakeMeshes(List.of(body), patch.getArmature(), poses, yOffset, includeHidden);
    }

    /** Body mesh + its vanilla renderer texture. */
    @Nullable
    public static TexturedMesh getBodyTexturedMesh(LivingEntityPatch<?> patch,
                                                   OpenMatrix4f[] poses,
                                                   float yOffset,
                                                   boolean includeHidden) {
        SkinnedMesh body = resolveBodyMesh(patch);
        if (body == null) return null;
        PhotonMesh mesh = bakeMeshes(List.of(body), patch.getArmature(), poses, yOffset, includeHidden);
        return new TexturedMesh(resolveBodyTexture(patch), mesh);
    }

    /**
     * Armor meshes grouped by their texture: pieces sharing the same texture are baked together
     * (same UV image space), different textures become separate groups.
     */
    public static List<TexturedMesh> getArmorTexturedMeshes(LivingEntityPatch<?> patch,
                                                            OpenMatrix4f[] poses,
                                                            float yOffset,
                                                            boolean includeHidden) {
        Map<ResourceLocation, List<SkinnedMesh>> groups = new LinkedHashMap<>();
        for (ItemStack stack : patch.getOriginal().getArmorSlots()) {
            if (!(stack.getItem() instanceof ArmorItem)) continue;
            SkinnedMesh armor = WearableItemLayer.getCachedModel(stack.getItem());
            if (armor == null) continue;
            ResourceLocation tex = WearableItemLayer.getArmorResource(
                    patch.getOriginal(), stack, stack.getEquipmentSlot(), null);
            groups.computeIfAbsent(tex, k -> new ArrayList<>()).add(armor);
        }
        List<TexturedMesh> out = new ArrayList<>();
        for (var e : groups.entrySet()) {
            PhotonMesh mesh = bakeMeshes(e.getValue(), patch.getArmature(), poses, yOffset, includeHidden);
            out.add(new TexturedMesh(e.getKey(), mesh));
        }
        return out;
    }

    /** Body + armor, one TexturedMesh per distinct texture (the list you'd assign to emitters). */
    public static List<TexturedMesh> getTexturedMeshes(LivingEntityPatch<?> patch,
                                                       OpenMatrix4f[] poses,
                                                       float yOffset,
                                                       boolean includeHidden) {
        List<TexturedMesh> out = new ArrayList<>();
        var body = getBodyTexturedMesh(patch, poses, yOffset, includeHidden);
        if (body != null) out.add(body);
        out.addAll(getArmorTexturedMeshes(patch, poses, yOffset, includeHidden));
        return out;
    }

// ---- internal resolvers ------------------------------------------------------

    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static SkinnedMesh resolveBodyMesh(LivingEntityPatch<?> patch) {
        PatchedEntityRenderer renderer = RenderEngine.getInstance().getEntityRenderer(patch.getOriginal());
        if (renderer == null) return null;
        AssetAccessor<SkinnedMesh> accessor = renderer.getMeshProvider(patch);
        if (accessor == null || accessor.isEmpty()) return null;
        return accessor.get();
    }

    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ResourceLocation resolveBodyTexture(LivingEntityPatch<?> patch) {
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(patch.getOriginal());
        if (renderer instanceof LivingEntityRenderer living) {
            return living.getTextureLocation(patch.getOriginal());
        }
        return null;
    }

    // in EFPhotonMeshUtil:

    /** One armor piece paired with the texture its UVs reference. */
    public record ArmorEntry(SkinnedMesh mesh, @Nullable ResourceLocation texture, int tint) {}

    public static List<ArmorEntry> collectArmorEntries(LivingEntityPatch<?> patch) {
        List<ArmorEntry> result = new ArrayList<>();
        for (ItemStack stack : patch.getOriginal().getArmorSlots()) {
            if (!(stack.getItem() instanceof ArmorItem)) continue;
            SkinnedMesh armor = WearableItemLayer.getCachedModel(stack.getItem());
            if (armor == null) continue;
            ResourceLocation tex = WearableItemLayer.getArmorResource(patch.getOriginal(), stack,
                    stack.getEquipmentSlot(), null);
            int tint = stack.is(ItemTags.DYEABLE)
                    ? DyedItemColor.getOrDefault(stack, DyedItemColor.LEATHER_COLOR) : -1;
            result.add(new ArmorEntry(armor, tex, tint));
        }
        return result;
    }

    // ---- arbitrary mesh → PhotonMesh --------------------------------------------------------

    /**
     * Bakes an arbitrary triangle mesh into a {@link PhotonMesh}.
     *
     * @param positions x,y,z per vertex (length must be a multiple of 3)
     * @param uvs       u,v per vertex (length must be a multiple of 2); null → (0, 0) per vertex
     * @param indices   triangle indices; null → {@code positions} is already a triangle list
     *                  (groups of 3 vertices)
     * @param normals   nx,ny,nz per vertex; null → flat face normals computed per triangle
     * @param yOffset   added to every vertex's y (same convention as {@link #bakeMeshes})
     *
     * <p>Corner layout matches {@link #vertexFloats}: {@code [x, y, z, u, v, nx, ny, nz]}.
     * Winding is taken as given — Photon's UVs are top-left like Minecraft's, so OBJ-style data
     * may need V flipped by the caller before passing it in.</p>
     */
    public static PhotonMesh bakeRawMesh(float[] positions, float @Nullable [] uvs,
                                         int @Nullable [] indices, float @Nullable [] normals,
                                         float yOffset) {
        if (positions == null || positions.length < 9) return PhotonMesh.EMPTY;

        final int vertexCount = positions.length / 3;
        final boolean hasNormals = normals != null && normals.length >= vertexCount * 3;
        final PhotonMesh.Builder builder = new PhotonMesh.Builder();

        if (indices == null) {
            for (int t = 0; t + 2 < vertexCount; t += 3) {
                addRawTriangle(builder, positions, uvs, hasNormals ? normals : null,
                        t, t + 1, t + 2, yOffset);
            }
        } else {
            for (int i = 0; i + 2 < indices.length; i += 3) {
                int a = indices[i], b = indices[i + 1], c = indices[i + 2];
                if (a < 0 || b < 0 || c < 0) continue;
                if (a >= vertexCount || b >= vertexCount || c >= vertexCount) continue;
                addRawTriangle(builder, positions, uvs, hasNormals ? normals : null, a, b, c, yOffset);
            }
        }
        return builder.build();
    }

    /** Triangle-soup overload, no normals (flat face normals computed). */
    public static PhotonMesh bakeRawMesh(float[] positions, float @Nullable [] uvs, float yOffset) {
        return bakeRawMesh(positions, uvs, null, null, yOffset);
    }

    /** Triangle-soup overload with per-vertex normals. */
    public static PhotonMesh bakeRawMesh(float[] positions, float @Nullable [] uvs,
                                         float @Nullable [] normals, float yOffset) {
        return bakeRawMesh(positions, uvs, null, normals, yOffset);
    }

    private static void addRawTriangle(PhotonMesh.Builder builder,
                                       float[] positions, float @Nullable [] uvs, float @Nullable [] normals,
                                       int a, int b, int c, float yOffset) {
        if (normals != null) {
            builder.triangle(
                    rawCorner(positions, uvs, a, normals[a * 3], normals[a * 3 + 1], normals[a * 3 + 2], yOffset),
                    rawCorner(positions, uvs, b, normals[b * 3], normals[b * 3 + 1], normals[b * 3 + 2], yOffset),
                    rawCorner(positions, uvs, c, normals[c * 3], normals[c * 3 + 1], normals[c * 3 + 2], yOffset));
            return;
        }
        // Flat normal from the triangle's winding: (b-a) x (c-a).
        float ax = positions[a * 3], ay = positions[a * 3 + 1], az = positions[a * 3 + 2];
        float bx = positions[b * 3], by = positions[b * 3 + 1], bz = positions[b * 3 + 2];
        float cx = positions[c * 3], cy = positions[c * 3 + 1], cz = positions[c * 3 + 2];
        float ux = bx - ax, uy = by - ay, uz = bz - az;
        float vx = cx - ax, vy = cy - ay, vz = cz - az;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 1e-8f) {
            nx /= len; ny /= len; nz /= len;
        } else {
            nx = 0f; ny = 1f; nz = 0f; // degenerate triangle: pick a stable fallback
        }
        builder.triangle(
                rawCorner(positions, uvs, a, nx, ny, nz, yOffset),
                rawCorner(positions, uvs, b, nx, ny, nz, yOffset),
                rawCorner(positions, uvs, c, nx, ny, nz, yOffset));
    }

    private static float[] rawCorner(float[] positions, float @Nullable [] uvs, int v,
                                     float nx, float ny, float nz, float yOffset) {
        int p = v * 3;
        float u = 0f, vv = 0f;
        if (uvs != null && v >= 0 && v * 2 + 1 < uvs.length) {
            u = uvs[v * 2];
            vv = uvs[v * 2 + 1];
        }
        return new float[]{
                positions[p], positions[p + 1] + yOffset, positions[p + 2],
                u, vv,
                nx, ny, nz
        };
    }

    // ---- static model source ----------------------------------------------------------------

    public record StaticMeshSource(PhotonMesh mesh) implements IModelSource {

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

        @Override
        public boolean equals(Object o) {
            return o == this || (o instanceof StaticMeshSource(PhotonMesh mesh1) && mesh1 == this.mesh);
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(mesh);
        }
    }
}