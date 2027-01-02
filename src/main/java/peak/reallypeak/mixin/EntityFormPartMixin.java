package peak.reallypeak.mixin;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import peak.reallypeak.client.photon.EpicFightCapture;
import peak.reallypeak.client.photon.TriangleQuads;


@Mixin(targets = "com.lowdragmc.photon.client.gameobject.emitter.data.model.EntityForm$Part", remap = false)
public class EntityFormPartMixin {

    @Shadow
    @Final
    private FloatArrayList geometry;
    @Shadow
    @Final
    private FloatArrayList uvs;
    @Shadow
    @Final
    private IntArrayList colors;
    @Shadow
    @Final
    @Mutable
    private int corners;

    @Inject(method = "hasFaces", at = @At("HEAD"))
    private void superVisuals$backToQuads(CallbackInfoReturnable<Boolean> cir) {
        if (corners != 3 || !EpicFightCapture.active || colors.isEmpty()) return;
        TriangleQuads.pair(geometry, uvs, colors);
        corners = 4;
    }
}
