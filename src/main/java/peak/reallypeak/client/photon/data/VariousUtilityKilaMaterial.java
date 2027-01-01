package peak.reallypeak.client.photon.data;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.configurator.ui.ConfiguratorGroup;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.photon.client.fx.PreloadContext;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.IMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.MaterialContext;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.kila.KilaMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.kila.KilaTexture;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import javax.annotation.ParametersAreNonnullByDefault;

/** kila material where the main texture comes from an entity
* only the main slot follows the entity, a procedural main has no texture to swap
* the resolved loc goes straight into main Texture, swapping it back would rebuild the layout every frame
*/
@OnlyIn(Dist.CLIENT)
@ParametersAreNonnullByDefault
@LDLRegisterClient(name = "various_utility_kila_material", registry = "photon:material")
@Getter
@Setter
public class VariousUtilityKilaMaterial extends KilaMaterial implements EntityTextureMaterial {

    @Persisted
    private VariousUtilityTextureMaterial.TextureMode textureMode =
            VariousUtilityTextureMaterial.TextureMode.LOCAL_PLAYER_SKIN;
    @Persisted
    private String armorTextureFilter = "";
    @Persisted
    private boolean autoDetectFromMesh = false;
    @Persisted
    private boolean armorVariant = false;
    @Persisted
    private String previewMobId = "";

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private final transient EntityTextureResolver resolver = new EntityTextureResolver(this);

    public VariousUtilityKilaMaterial() {
        // entity textures are pixel art, uv must not wrap
        main.texture.nearest = true;
        main.texture.wrap(KilaTexture.Wrap.CLAMP, KilaTexture.Wrap.CLAMP);
    }

    @Override
    public EntityTextureResolver resolver() {
        return resolver;
    }

    public void setPreviewMobId(String id) {
        previewMobId = id;
        if (!previewMobId.isEmpty()) {
            textureMode = VariousUtilityTextureMaterial.TextureMode.ENTITY_TYPE;
        } else if (textureMode == VariousUtilityTextureMaterial.TextureMode.ENTITY_TYPE) {
            textureMode = VariousUtilityTextureMaterial.TextureMode.LOCAL_PLAYER_SKIN;
        }
    }

    // write the current entity texture into the main slot
    public void syncMainTexture() {
        main.texture.texture = resolver.apply(main.texture.getTexture());
    }

    @Override
    public ShaderInstance begin(MaterialContext context) {
        syncMainTexture();
        return super.begin(context);
    }

    @Override
    public void preload(MaterialContext context, PreloadContext preload) {
        preload.onRenderThread(this::syncMainTexture);
        super.preload(context, preload);
    }

    // base copy makes a plain KilaMaterial which drops our fields
    @Override
    public IMaterial copy() {
        var copy = new VariousUtilityKilaMaterial();
        var provider = Platform.getFrozenRegistry();
        copy.deserializeNBT(provider, serializeNBT(provider));
        copy.main.texture.texture = resolver.authored(main.texture.getTexture());
        return copy;
    }

    @Override
    public void buildConfigurator(ConfiguratorGroup father) {
        super.buildConfigurator(father);
        father.addConfigurators(EntityTextureUI.group(this));
    }
}