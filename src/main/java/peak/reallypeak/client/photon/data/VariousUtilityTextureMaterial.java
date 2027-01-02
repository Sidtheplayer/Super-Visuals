package peak.reallypeak.client.photon.data;

import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.configurator.ui.Configurator;
import com.lowdragmc.lowdraglib2.configurator.ui.ConfiguratorGroup;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.photon.Photon;
import com.lowdragmc.photon.client.fx.PreloadContext;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.MaterialContext;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

// texture material where the texture comes from an entity instead of a fixed file
// texture field is just the fallback when nothing resolves
@OnlyIn(Dist.CLIENT)
@ParametersAreNonnullByDefault
@LDLRegisterClient(name = "various_utility_texture", registry = "photon:material")
@Setter
@Getter
public class VariousUtilityTextureMaterial extends TextureMaterial implements EntityTextureMaterial {

    private static final ResourceLocation FALLBACK_TEXTUR = Photon.id("textures/particle/circle.png");

    // how the texture gets picked each draw
    public enum TextureMode {
        FIXED,             // use what's set
        LOCAL_PLAYER_SKIN, // your own skin
        BODY,              // bound entity's body texture
        ARMOR,             // bound entity's armor texture (first one matching the filter)
        ENTITY_TYPE        // body of the mob selected in preview
    }

    @Configurable(name = "VariousUtilityTextureMaterial.textureMode",
            tips = "super_visuals.material.player_texture.mode.tips")
    @Persisted
    private TextureMode textureMode = TextureMode.LOCAL_PLAYER_SKIN;

    // armor texture suffix, e.g. "layer_1" for helmet/chest/boots or "layer_2" for leggings
    // empty = any armor piece
    @Configurable(name = "VariousUtilityTextureMaterial.armorTextureFilter",
            tips = "super_visuals.material.player_texture.armor_filter.tips")
    @Persisted
    private String armorTextureFilter = "";

    // when on the mixin picks the mode from the mesh's part selection
    // BODY -> BODY, ARMOR_ONLY -> ARMOR, BODY_AND_ARMOR -> depends on armorVariant below
    @Configurable(name = "VariousUtilityTextureMaterial.autoDetectFromMesh",
            tips = "super_visuals.material.player_texture.auto_detect.tips")
    @Persisted
    private boolean autoDetectFromMesh = false;

    // for BODY_AND_ARMOR meshes: tick = this material is the armor one, untick = body one
    @Configurable(name = "VariousUtilityTextureMaterial.armorVariant",
            tips = "super_visuals.material.player_texture.armor_variant.tips")
    @Persisted
    private boolean armorVariant = false;

    // mob id picked from the configurator list, used by ENTITY_TYPE and as preview entity
    @Persisted
    private String previewMobId = "";

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private final transient EntityTextureResolver resolver = new EntityTextureResolver(this);

    @SuppressWarnings("unused")
    public VariousUtilityTextureMaterial() {
        super(FALLBACK_TEXTUR);
    }

    public VariousUtilityTextureMaterial(ResourceLocation location) {
        super(location);
    }


    @Override
    public EntityTextureResolver resolver() {
        return resolver;
    }

    // short text for the preview button showing the resolved texture paths
    private String previewInfoText() {
        if (previewMobId == null || previewMobId.isEmpty()) {
            return "No preview mob selected";
        }
        var entity = resolver.previewEntity();
        if (entity == null) {
            return previewMobId + " (cannot create entity — join a world)";
        }
        var body = EntityTextureResolver.bodyTexture(entity);
        var armor = EntityTextureResolver.armorTexture(entity, armorTextureFilter);
        return "body=" + body + "  armor=" + (armor == null ? "null" : armor);
    }

    // picks the mob and flips mode to ENTITY_TYPE, back to local player when cleared
    public void setPreviewMobId(@Nullable String id) {
        this.previewMobId = id == null ? "" : id;
        if (!this.previewMobId.isEmpty()) {
            this.textureMode = TextureMode.ENTITY_TYPE;
        } else if (this.textureMode == TextureMode.ENTITY_TYPE) {
            this.textureMode = TextureMode.LOCAL_PLAYER_SKIN;
        }
    }

    // ---- material lifecycle ----------------------------------------------------------------

    @Override
    public void setupUniform(MaterialContext context) {
        // resolve before the parent binds the texture
        this.texture = resolver.apply(this.texture);
        super.setupUniform(context);
    }

    @Override
    public void preload(MaterialContext context, PreloadContext preload) {
        super.preload(context, preload);
        // parent queued the configured texture, also queue the entity's
        preload.onRenderThread(() -> {
            this.texture = resolver.apply(this.texture);
            preload.texture(this.texture);
        });
    }

    @Override
    public TextureMaterial copy() {
        var mat = new VariousUtilityTextureMaterial(resolver.authored(this.texture));
        copyEntitySettingsTo(mat);
        mat.discardThreshold = discardThreshold;
        mat.hdr = hdr.copy();
        mat.hdrMode = hdrMode;
        mat.blendFrames = blendFrames;
        mat.pixelArt.setEnable(pixelArt.isEnable());
        mat.pixelArt.bits = pixelArt.bits;
        mat.softParticles.copyFrom(softParticles);
        mat.litParticles.copyFrom(litParticles);
        return mat;
    }

    @Override
    public void buildConfigurator(ConfiguratorGroup father) {
        super.buildConfigurator(father);

        var info = new Configurator();
        var infoButton = new Button().setText(previewInfoText());
        infoButton.setOnClick(e -> infoButton.setText(previewInfoText()));
        info.addInlineChild(infoButton);

        father.addConfigurators(EntityTextureUI.previewMobSelector(this), info);
    }
}