package peak.reallypeak.mixin;

import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.particle.TileParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import peak.reallypeak.client.photon.data.model.SnapshotMeshSource;

/**
 * Freezes the pose at the moment a particle is born, not at the first frame it happens to be drawn.
 * god so many mixins...
 */
@Mixin(value = TileParticle.class, remap = false)
public class TileParticleSnapshotMixin {

    @Inject(method = "setupParticle", at = @At("TAIL"))
    private void superVisuals$captureSnapshot(CallbackInfo ci) {
        var particle = (TileParticle) (Object) this;
        if (particle.getEmitter() instanceof ParticleEmitter emitter
                && emitter.runtime().renderer.getModel().getSource() instanceof SnapshotMeshSource snapshots) {
            snapshots.capture(particle);
        }
    }
}
