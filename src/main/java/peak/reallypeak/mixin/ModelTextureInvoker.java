package peak.reallypeak.mixin;

import com.lowdragmc.photon.client.gameobject.emitter.data.model.ModelTexture;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.PhotonMesh;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.TextureLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/**
 * <p> Photon's atlas composer is package-private One layer list per submesh.</p>
 */
@Mixin(value = ModelTexture.class, remap = false)
public interface ModelTextureInvoker {

    @Invoker("of")
    static ModelTexture.Textured superVisuals$of(PhotonMesh mesh, List<List<TextureLayer>> layers) {
        throw new AssertionError();
    }
}
