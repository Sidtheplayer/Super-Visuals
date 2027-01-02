package peak.reallypeak.mixin;

import com.lowdragmc.photon.client.gameobject.emitter.data.model.EntityForm;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import peak.reallypeak.client.photon.EpicFightCapture;
import yesman.epicfight.config.ClientConfig;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;


@Mixin(value = EntityForm.class, remap = false)
public class EntityFormMixin {
//I just Hope this shit works
    @Unique
    private boolean superVisuals$computeShader;

    @Inject(method = "take(Lnet/minecraft/world/entity/Entity;ZF)V", at = @At("HEAD"))
    private void superVisuals$skinOnCpu(Entity entity, boolean layers, float partial, CallbackInfo ci) {
        superVisuals$computeShader = ClientConfig.activateComputeShader;
        ClientConfig.activateComputeShader = false;

        var patch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);
        EpicFightCapture.active = patch != null && patch.overrideRender();
    }


    @Inject(method = "take(Lnet/minecraft/world/entity/Entity;ZF)V", at = @At("RETURN"))
    private void superVisuals$restoreSkinning(Entity entity, boolean layers, float partial, CallbackInfo ci) {
        ClientConfig.activateComputeShader = superVisuals$computeShader;
        EpicFightCapture.active = false;
    }
}
