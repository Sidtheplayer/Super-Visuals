package peak.reallypeak.client.photon.data;

import com.lowdragmc.lowdraglib2.configurator.ui.BooleanConfigurator;
import com.lowdragmc.lowdraglib2.configurator.ui.ConfiguratorGroup;
import com.lowdragmc.lowdraglib2.configurator.ui.SelectorConfigurator;
import com.lowdragmc.lowdraglib2.configurator.ui.StringConfigurator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * <p>Inspector rows for materials whose base class builds its own UI and so skips our
 * {@code @Configurable} fields.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class EntityTextureUI {

    private EntityTextureUI() {
    }

    public static ConfiguratorGroup group(EntityTextureMaterial material) {
        var group = new ConfiguratorGroup("super_visuals.material.entity_texture", false);

        var mode = new SelectorConfigurator<>("VariousUtilityTextureMaterial.textureMode",
                material::getTextureMode, material::setTextureMode,
                VariousUtilityTextureMaterial.TextureMode.LOCAL_PLAYER_SKIN, true,
                List.of(VariousUtilityTextureMaterial.TextureMode.values()), m -> "TextureMode." + m.name());
        mode.setTips("super_visuals.material.player_texture.mode.tips");

        var filter = new StringConfigurator("VariousUtilityTextureMaterial.armorTextureFilter",
                material::getArmorTextureFilter, material::setArmorTextureFilter, "", true);
        filter.setTips("super_visuals.material.player_texture.armor_filter.tips");

        var auto = new BooleanConfigurator("VariousUtilityTextureMaterial.autoDetectFromMesh",
                material::isAutoDetectFromMesh, material::setAutoDetectFromMesh, false, true);
        auto.setTips("super_visuals.material.player_texture.auto_detect.tips");

        var variant = new BooleanConfigurator("VariousUtilityTextureMaterial.armorVariant",
                material::isArmorVariant, material::setArmorVariant, false, true);
        variant.setTips("super_visuals.material.player_texture.armor_variant.tips");

        group.addConfigurators(mode, filter, auto, variant, previewMobSelector(material));
        return group;
    }

    public static SelectorConfigurator<String> previewMobSelector(EntityTextureMaterial material) {
        var ids = new ArrayList<String>();
        ids.add("");
        BuiltInRegistries.ENTITY_TYPE.keySet().stream()
                .filter(id -> !(id.getNamespace().equals("minecraft") && id.getPath().equals("player")))
                .filter(id -> isLiving(BuiltInRegistries.ENTITY_TYPE.get(id)))
                .map(ResourceLocation::toString)
                .sorted()
                .forEach(ids::add);

        var selector = new SelectorConfigurator<>("VariousUtilityTextureMaterial.previewMob",
                material::getPreviewMobId, material::setPreviewMobId, "", true, ids,
                id -> id.isEmpty() ? "super_visuals.material.player_texture.preview_mob.none" : id);
        selector.setTips("super_visuals.material.player_texture.preview_mob.tips");
        return selector;
    }

    /**
     * NeoForge's {@code getBaseClass()} can throw or just say Entity, so fall back to constructing one
     */
    private static boolean isLiving(@Nullable EntityType<?> type) {
        if (type == null) return false;
        try {
            Class<?> base = type.getBaseClass();
            if (base != Entity.class && base != Object.class) return LivingEntity.class.isAssignableFrom(base);
        } catch (Throwable ignored) {
        }
        var level = Minecraft.getInstance().level;
        if (level == null) return false;
        try {
            return type.create(level) instanceof LivingEntity;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
