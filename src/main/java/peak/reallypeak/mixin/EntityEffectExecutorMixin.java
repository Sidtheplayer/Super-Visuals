package peak.reallypeak.mixin;

import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.IMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.UIResourceMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.DynamicMeshSource;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.IModelSource;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.ResourceMeshSource;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.MeshData;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import com.lowdragmc.photon.gui.editor.resource.MeshResource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import peak.reallypeak.client.photon.data.EntityTextureMaterial;
import peak.reallypeak.client.photon.data.VariousUtilityTextureMaterial;
import peak.reallypeak.client.photon.data.model.LivingEpicFightDynamicMesh;
import peak.reallypeak.client.photon.data.model.SnapshotMeshSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

@Mixin(value = EntityEffectExecutor.class, remap = false)
public class EntityEffectExecutorMixin {

    @Shadow
    @Final
    public Entity entity;

    @Unique
    private record PeakFX$SourceKey(boolean subtractEyeHeight, boolean includeHidden,
                                    LivingEpicFightDynamicMesh.PartSelection partSelection,
                                    String armorTextureFilter) {
    }

    @Unique
    private final Map<PeakFX$SourceKey, DynamicMeshSource> PeakFX$sources = new HashMap<>();

    @Inject(method = "updateFXObjectFrame", at = @At("TAIL"))
    private void PeakFX$bindEmitterModel(IFXObject fxObject, float partialTicks, CallbackInfo ci) {
        if (!(fxObject instanceof ParticleEmitter emitter)) return;
        var values = emitter.runtime();
        if (values.renderer.renderMode.get() != ParticleRendererSetting.Mode.Model) return;

        // swap template for a runtime bound to this entity
        var currentSource = values.renderer.getModelSource();
        boolean alreadySwapped =
                currentSource instanceof SnapshotMeshSource
                        || (currentSource instanceof DynamicMeshSource dms
                        && dms.getDynamic() instanceof LivingEpicFightDynamicMesh m
                        && !m.isEditorTemplate())
                        || (currentSource instanceof LivingEpicFightDynamicMesh dynamicMesh
                        && !dynamicMesh.isEditorTemplate());
        if (!alreadySwapped) {
            var template = PeakFX$resolveTemplate(currentSource);
            if (template != null && template.isSnapshotMode()) {
                //these are never cached the slots belong to this emitter's particles
                var snapshots = new SnapshotMeshSource(template.createRuntime(entity),
                        template.getSnapshotSlots(), template.isSnapshotFreezeFacing());
                values.renderer.model.set(new MeshData(snapshots));
            } else if (template != null) {
                var key = new PeakFX$SourceKey(
                        template.isSubtractEyeHeight(),
                        template.isIncludeHidden(),
                        template.getPartSelection(),
                        template.getArmorTextureFilter() == null ? "" : template.getArmorTextureFilter());
                var source = PeakFX$sources.computeIfAbsent(key,
                        k -> new DynamicMeshSource(template.createRuntime(entity)));
                values.renderer.model.set(new MeshData(source));
            }
        }

        // get the mesh by unwrapping DynamicMeshSource
        IModelSource resolvedSource = values.renderer.getModelSource();
        if (resolvedSource instanceof DynamicMeshSource dms) resolvedSource = (IModelSource) dms.getDynamic();
        if (resolvedSource instanceof SnapshotMeshSource snapshots) resolvedSource = snapshots.live();
        LivingEpicFightDynamicMesh mesh;
        if (resolvedSource instanceof LivingEpicFightDynamicMesh m) {
            mesh = m;
        } else {
            mesh = PeakFX$resolveTemplate(resolvedSource);
        }
        if (mesh == null) return;

        var selection = mesh.getPartSelection();
        var meshFilter = mesh.getArmorTextureFilter() == null ? "" : mesh.getArmorTextureFilter();

        // per-emitter material copies, so boundEntity/auto mode don't collide and the shared config isn't mutated
        // done once, isOverridden tells us if we already installed our copies
        var materialsSlot = values.renderer.materials;
        if (!materialsSlot.isOverridden()) {
            var original = materialsSlot.get();
            var copied = new ArrayList<MaterialSetting>(original.size());
            boolean anyOurs = false;
            for (MaterialSetting setting : original) {
                var material = setting.getMaterial();
                var raw = material instanceof UIResourceMaterial uim ? uim.getRawMaterial() : material;

                if (raw instanceof EntityTextureMaterial template) {
                    copied.add(superVisuals$getNewSetting(setting, template.copy()));
                    anyOurs = true;
                } else {
                    copied.add(setting);
                }
            }
            if (anyOurs) {
                materialsSlot.set(copied);
            }
        }

        // bind the entity and apply auto mode on the copied materials
        for (MaterialSetting setting : materialsSlot.get()) {
            var material = setting.getMaterial();
            if (!(material instanceof EntityTextureMaterial mat)) continue;

            if (this.entity instanceof LivingEntity living) {
                mat.setBoundEntity(living);
            }

            if (!mat.isAutoDetectFromMesh()) {
                mat.clearAutoMode();
                continue;
            }

            var mode = switch (selection) {
                case BODY -> VariousUtilityTextureMaterial.TextureMode.BODY;
                case ARMOR_ONLY -> VariousUtilityTextureMaterial.TextureMode.ARMOR;
                case BODY_AND_ARMOR -> mat.isArmorVariant()
                        ? VariousUtilityTextureMaterial.TextureMode.ARMOR
                        : VariousUtilityTextureMaterial.TextureMode.BODY;
            };
            var filter = mode == VariousUtilityTextureMaterial.TextureMode.ARMOR ? meshFilter : "";
            mat.applyAutoMode(mode, filter);
        }
    }

    @Unique
    private static @NotNull MaterialSetting superVisuals$getNewSetting(MaterialSetting setting, IMaterial copy) {
        var newSetting = new MaterialSetting(copy);
        newSetting.setRenderStateSource(setting.getRenderStateSource());
        newSetting.setDepthTest(setting.isDepthTest());
        newSetting.setBlend(setting.getBlendMode());
        newSetting.setCull(setting.isCull());
        newSetting.setDepthMask(setting.isDepthMask());
        newSetting.setAppliedCoverage(setting.isAppliedCoverage());
        return newSetting;
    }

    /* find the editor template inside photon's mesh references
     emitter configs usually hold a ResourceMeshSource pointing at a mesh library entry whose getSource() is the template we need
     without unwrapping it the template's preview mesh renders the local player for every emitter
    */
    @Unique
    @Nullable
    private LivingEpicFightDynamicMesh PeakFX$resolveTemplate(@Nullable IModelSource source) {
        if (source == null) return null;
        if (source instanceof LivingEpicFightDynamicMesh m && m.isEditorTemplate()) return m;
        try {
            var dynamic = source.asDynamic();
            if (dynamic instanceof LivingEpicFightDynamicMesh m && m.isEditorTemplate()) return m;
        } catch (Throwable ignored) {
        }
        try {
            IModelSource current = source;
            int guard = 0;
            while (current instanceof ResourceMeshSource rms && guard++ < 8) {
                var md = MeshResource.INSTANCE.getResourceInstance().getResource(rms.getResourcePath());
                if (md == null) return null;
                current = md.getSource();
                if (current instanceof LivingEpicFightDynamicMesh m && m.isEditorTemplate()) return m;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}