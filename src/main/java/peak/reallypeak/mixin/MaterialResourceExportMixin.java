package peak.reallypeak.mixin;

import com.lowdragmc.lowdraglib2.editor.resource.IResourcePath;
import com.lowdragmc.lowdraglib2.editor.resource.IResourceProvider;
import com.lowdragmc.lowdraglib2.editor.ui.resource.ResourceProviderContainer;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.IMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.ShaderGraphMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.kila.KilaMaterial;
import com.lowdragmc.photon.gui.editor.resource.MaterialResource;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import peak.reallypeak.client.photon.data.EntityTextureMaterial;
import peak.reallypeak.client.photon.data.VariousUtilityShaderGraphMaterial;

/**
 * <p>"Export shader graph" on an entity-textured Kila material produces an entity-textured graph material.</p>
 */
@Mixin(value = MaterialResource.class, remap = false)
public class MaterialResourceExportMixin {

    @Redirect(method = "writeExport", at = @At(value = "NEW",
            target = "com/lowdragmc/photon/client/gameobject/emitter/data/material/ShaderGraphMaterial"))
    private static ShaderGraphMaterial superVisuals$keepEntityTexture(
            IResourcePath graphPath,
            // writeExport's own arguments
            ResourceProviderContainer<IMaterial> c, KilaMaterial kila,
            IResourceProvider<CompoundTag> graphTarget, IResourceProvider<IMaterial> materialTarget, String name) {
        if (!(kila instanceof EntityTextureMaterial source)) return new ShaderGraphMaterial(graphPath);
        var material = new VariousUtilityShaderGraphMaterial(graphPath);
        source.copyEntitySettingsTo(material);
        return material;
    }
}
