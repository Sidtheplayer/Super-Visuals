package peak.reallypeak.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.lowdragmc.photon.client.gameobject.particle.aratrail.AraTrailParticle;
import com.lowdragmc.photon.client.gameobject.particle.renderer.AraTrailParticleRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import peak.reallypeak.client.photon.gameobject.particle.ef_trail.EFTrailParticle;


@Mixin(value = AraTrailParticleRenderer.class, remap = false)
public abstract class AraTrailParticleRendererMixin {


    @WrapOperation(
            method = "walkSpan",
            at = @At(value = "INVOKE",
                    target = "Lcom/lowdragmc/photon/client/gameobject/particle/renderer/RibbonSides;scales([F[F[FIF[F)V"),
            require = 0)
    private void ef$scales(float[] positions, float[] offsets, float[] normals, int count, float facing, float[] sides, Operation<Void> original, @Local(argsOnly = true) AraTrailParticle particle) {
        if (particle instanceof EFTrailParticle ef && ef.getEFTrailConfig().isDisable_ribbon_guard()) {
            java.util.Arrays.fill(sides, 0, 2 * count, 1f);   // every side keeps its full reach
            return;
        }
        original.call(positions, offsets, normals, count, facing, sides);
    }
}


