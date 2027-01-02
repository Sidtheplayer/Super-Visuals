package peak.reallypeak.mixin;

import com.lowdragmc.photon.client.vfx.data.EntityLimbs;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import peak.reallypeak.client.photon.EpicFightLimbs;

import java.util.List;


@Mixin(value = EntityLimbs.class, remap = false)
public class EntityLimbsMixin {

    @Inject(method = "of", at = @At("HEAD"), cancellable = true)
    private static void superVisuals$epicFightLimbs(Entity entity, CallbackInfoReturnable<List<EntityLimbs.Limb>> cir) {
        var limbs = EpicFightLimbs.of(entity);
        if (limbs != null) cir.setReturnValue(limbs);
    }
}
