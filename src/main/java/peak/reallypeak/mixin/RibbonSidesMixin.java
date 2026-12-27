package peak.reallypeak.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import peak.reallypeak.client.photon.gameobject.particle.ef_trail.EFTrailRibbonGuard;

import java.util.Arrays;

@Mixin(targets = "com.lowdragmc.photon.client.gameobject.particle.renderer.RibbonSides", remap = false)
public abstract class RibbonSidesMixin {
    ///FIXME: IF Static EFTrailRibbonGuard is causing problems then figureOut something else
    @Inject(method = "scales", at = @At("HEAD"), cancellable = true)
    private static void ef$skipFoldGuard(float[] positions, float[] offsets, float[] normals, int count,
                                         float facing, float[] sides, CallbackInfo ci) {
        if (EFTrailRibbonGuard.active) {
            Arrays.fill(sides, 0, 2 * count, 1f);
            ci.cancel();
        }
    }

}
