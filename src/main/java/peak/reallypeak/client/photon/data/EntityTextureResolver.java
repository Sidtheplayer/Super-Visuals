package peak.reallypeak.client.photon.data;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.client.renderer.patched.layer.WearableItemLayer;

/**
 * Entity >> texture resolution shared by every {@link EntityTextureMaterial}; 1 instance per material,
 * holding only transient state.
 */
@OnlyIn(Dist.CLIENT)
public final class EntityTextureResolver {

    private final EntityTextureMaterial owner;

    @Nullable
    LivingEntity boundEntity;
    @Nullable
    VariousUtilityTextureMaterial.TextureMode autoMode;
    @Nullable
    String autoFilter;

    @Nullable
    private LivingEntity previewEntity;
    private String previewEntityId = "";

    // what the user configured, and what we last wrote over it
    @Nullable
    private ResourceLocation authored;
    @Nullable
    private ResourceLocation written;

    EntityTextureResolver(EntityTextureMaterial owner) {
        this.owner = owner;
    }

    /**
     * The texture that should replace {@code current}. A value we didn't write is the user's own, and is
     * what comes back when nothing resolves (FIXED mode, no armor, main menu).
     */
    ResourceLocation apply(ResourceLocation current) {
        if (!current.equals(written)) authored = current;
        var resolved = resolve();
        written = resolved != null ? resolved : authored;
        return written;
    }

    /** {@code current} with our own write undone, for copies. */
    ResourceLocation authored(ResourceLocation current) {
        return current.equals(written) && authored != null ? authored : current;
    }

    @Nullable
    ResourceLocation resolve() {
        var mode = autoMode != null ? autoMode : owner.getTextureMode();
        if (mode == null) mode = VariousUtilityTextureMaterial.TextureMode.LOCAL_PLAYER_SKIN;
        var filter = autoFilter != null ? autoFilter : owner.getArmorTextureFilter();
        return switch (mode) {
            case FIXED -> null;
            case LOCAL_PLAYER_SKIN -> {
                var player = Minecraft.getInstance().player;
                yield player != null ? player.getSkin().texture() : null;
            }
            case BODY -> {
                var entity = effectiveEntity();
                yield entity != null ? bodyTexture(entity) : null;
            }
            case ARMOR -> {
                var entity = effectiveEntity();
                yield entity != null ? armorTexture(entity, filter) : null;
            }
            case ENTITY_TYPE -> {
                var entity = previewEntity();
                yield entity != null ? bodyTexture(entity) : null;
            }
        };
    }

    /** Bound entity, then preview mob, then local player. */
    @Nullable
    private LivingEntity effectiveEntity() {
        if (boundEntity != null) return boundEntity;
        var preview = previewEntity();
        return preview != null ? preview : Minecraft.getInstance().player;
    }

    /** {@code getTextureLocation} is on the base EntityRenderer, hence the raw cast. */
    public static ResourceLocation bodyTexture(LivingEntity entity) {
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        return renderer.getTextureLocation(entity);
    }

    @Nullable
    static ResourceLocation armorTexture(LivingEntity entity, @Nullable String filter) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            var stack = entity.getItemBySlot(slot);
            if (!(stack.getItem() instanceof ArmorItem)) continue;
            var texture = WearableItemLayer.getArmorResource(entity, stack, slot, null);
            if (matchesFilter(texture, filter)) return texture;
        }
        return null;
    }

    /** Suffix match that works with or without ".png": "layer_1" matches "..._layer_1.png". */
    public static boolean matchesFilter(ResourceLocation texture, @Nullable String filter) {
        if (filter == null || filter.isEmpty()) return true;
        var path = texture.toString();
        if (path.endsWith(filter)) return true;
        return path.endsWith(".png") && path.substring(0, path.length() - 4).endsWith(filter);
    }

    @Nullable
    LivingEntity previewEntity() {
        var id = owner.getPreviewMobId();
        var level = Minecraft.getInstance().level;
        if (id == null || id.isEmpty() || level == null) return null;
        if (previewEntity != null && previewEntity.level() == level && id.equals(previewEntityId)) {
            return previewEntity;
        }
        var location = ResourceLocation.tryParse(id);
        // the entity type registry is defaulted -- an unknown id would silently give a pig?
        if (location == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(location)) return null;
        try {
            Entity created = BuiltInRegistries.ENTITY_TYPE.get(location).create(level);
            if (!(created instanceof LivingEntity living)) return null;
            previewEntity = living;
            previewEntityId = id;
            return living;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
