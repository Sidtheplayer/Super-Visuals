package peak.reallypeak.client.photon.data;

import com.lowdragmc.kilagraph.rendertype.RenderTypeGraphTypes;
import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.configurator.ui.ConfiguratorGroup;
import com.lowdragmc.lowdraglib2.editor.resource.IResourcePath;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.photon.client.fx.PreloadContext;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.IMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.MaterialContext;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.ShaderGraphMaterial;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import peak.reallypeak.mixin.ShaderGraphMaterialAccessor;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * <p>Shader graph material that feeds an entity texture into the graph's {@code "Main Texture"} variable,
 * the name Photon's Kila export gives the main sampler.</p>
 * <p>The export bakes a fixed location into the graph, so without this the entity would be lost.</p>
 * <p>Caution! Renaming that variable in the graph disconnects the entity texture.</p>
 */
@OnlyIn(Dist.CLIENT)
@ParametersAreNonnullByDefault
@LDLRegisterClient(name = "various_utility_shader_graph", registry = "photon:material")
@Getter
@Setter
public class VariousUtilityShaderGraphMaterial extends ShaderGraphMaterial implements EntityTextureMaterial {

    private static final String MAIN_TEXTURE = "Main Texture";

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
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private transient boolean injected;

    public VariousUtilityShaderGraphMaterial() {
    }

    public VariousUtilityShaderGraphMaterial(IResourcePath graphPath) {
        super(graphPath);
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

    @Override
    public ShaderInstance getShader(MaterialContext context) {
        var texture = resolver.resolve();
        if (texture == null && injected) {
            // drop the value store so the graph default or inspector override comes back
            setGraphPath(getGraphPath());
            injected = false;
        }
        if (texture != null) {
            getUsedChannelMask(); // public route to the base class's private refreshEntry()
            var values = ((ShaderGraphMaterialAccessor) this).superVisuals$getValues();
            if (values != null) {
                values.setSampler(MAIN_TEXTURE, new RenderTypeGraphTypes.Sampler2DValue(
                        texture.toString(), RenderTypeGraphTypes.SamplerMode.CUSTOM,
                        RenderTypeGraphTypes.SamplerFilter.NEAREST,
                        RenderTypeGraphTypes.SamplerAddress.CLAMP, false));
                injected = true;
            }
        }
        return super.getShader(context); // applies the value store to the shared shader
    }

    @Override
    public void preload(MaterialContext context, PreloadContext preload) {
        super.preload(context, preload);
        preload.onRenderThread(() -> {
            var texture = resolver.resolve();
            if (texture != null) preload.texture(texture);
        });
    }

    @Override
    public IMaterial copy() {
        var copy = new VariousUtilityShaderGraphMaterial();
        var provider = Platform.getFrozenRegistry();
        copy.deserializeNBT(provider, serializeNBT(provider));
        return copy;
    }


    @Override
    public boolean equals(Object o) {
        return this == o;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(this);
    }

    @Override
    public void buildConfigurator(ConfiguratorGroup father) {
        super.buildConfigurator(father);
        father.addConfigurators(EntityTextureUI.group(this));
    }
}
