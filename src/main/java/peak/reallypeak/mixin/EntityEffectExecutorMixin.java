package peak.reallypeak.mixin;

import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.gameobject.IFXObject;

import com.lowdragmc.photon.client.gameobject.emitter.data.shape.MeshData;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import peak.reallypeak.client.photon.data.model.LivingEpicFightDynamicMesh;

import java.util.HashMap;
import java.util.Map;


@Mixin(value = EntityEffectExecutor.class, remap = false)
public class EntityEffectExecutorMixin {

    @Shadow
    @Final
    public Entity entity;

    @Unique
    private final Map<Boolean, LivingEpicFightDynamicMesh> PeakFX$runtimeMeshCache = new HashMap<>();

    @Inject(method = "updateFXObjectFrame", at = @At("HEAD"))
    public void PeakFX$bindEmitterModel(IFXObject fxObject, float partialTicks, CallbackInfo ci) {
        superVisuals$delegate(fxObject);
    }

    @Unique
    private void superVisuals$delegate(IFXObject fxObject) {
        if (!(fxObject instanceof ParticleEmitter emitter)) return;

        var values = emitter.runtime();
        if (values.renderer.renderMode.get() != ParticleRendererSetting.Mode.Model) return;


        if (!(values.renderer.getModelSource() instanceof LivingEpicFightDynamicMesh template)) return;
        if (!template.isEditorTemplate()) return;

        boolean flag = template.isSubtractEyeHeight();
        var runtime = PeakFX$runtimeMeshCache.computeIfAbsent(flag,
                f -> new LivingEpicFightDynamicMesh(this.entity, f));
        values.renderer.model.set(new MeshData(runtime));
    }



}