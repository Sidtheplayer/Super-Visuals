package peak.reallypeak.mixin;

import com.lowdragmc.photon.client.gameobject.particle.aratrail.AraTrailParticle;
import com.lowdragmc.photon.client.gameobject.particle.renderer.AraTrailParticleRenderer;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import peak.reallypeak.client.photon.gameobject.particle.ef_trail.EFTrailRibbonGuard;
import peak.reallypeak.client.photon.gameobject.particle.ef_trail.EFTrailParticle;


@Mixin(value = AraTrailParticleRenderer.class, remap = false)
public abstract class AraTrailParticleRendererMixin {

    @Inject(method = "walkSpan", at = @At("HEAD"), require = 0)
    private void ef$markEFTrail(AraTrailParticle particle, int start, int end, Vector3f localCamPosition,
                          @Coerce Object sink, CallbackInfo ci) {
        EFTrailRibbonGuard.active = particle instanceof EFTrailParticle t
                && t.efTrailExecutor != null
                && t.getEFTrailConfig().isEnable_ribbon_guard();
    }

    @Inject(method = "walkSpan", at = @At("RETURN"), require = 0)
    private void ef$unMark(AraTrailParticle particle, int start, int end, Vector3f localCamPosition,
                        @Coerce Object sink, CallbackInfo ci) {
        EFTrailRibbonGuard.active = false;
    }

}
