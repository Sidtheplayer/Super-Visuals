package peak.reallypeak.mixin;

import com.lowdragmc.kilagraph.rendertype.runtime.KGMaterialValues;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.ShaderGraphMaterial;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ShaderGraphMaterial.class, remap = false)
public interface ShaderGraphMaterialAccessor {

    @Accessor("values")
    KGMaterialValues superVisuals$getValues();
}
