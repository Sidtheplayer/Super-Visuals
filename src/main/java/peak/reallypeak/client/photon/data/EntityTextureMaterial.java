package peak.reallypeak.client.photon.data;

import com.lowdragmc.photon.client.gameobject.emitter.data.material.IMaterial;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * A Photon material whose main texture comes from an entity. The mixin only talks to this interface
 *
 */
public interface EntityTextureMaterial extends IMaterial {

    /** Transient per-instance state and the resolution logic. */
    EntityTextureResolver resolver();

    VariousUtilityTextureMaterial.TextureMode getTextureMode();

    void setTextureMode(VariousUtilityTextureMaterial.TextureMode mode);

    String getArmorTextureFilter();

    void setArmorTextureFilter(String filter);

    boolean isAutoDetectFromMesh();

    void setAutoDetectFromMesh(boolean value);

    boolean isArmorVariant();

    void setArmorVariant(boolean value);

    String getPreviewMobId();

    void setPreviewMobId(String id);

    default void setBoundEntity(@Nullable LivingEntity entity) {
        resolver().boundEntity = entity;
    }

    /** Transient override of mode/filter; the persisted config is never touched. */
    default void applyAutoMode(VariousUtilityTextureMaterial.TextureMode mode, String filter) {
        resolver().autoMode = mode;
        resolver().autoFilter = filter;
    }

    default void clearAutoMode() {
        resolver().autoMode = null;
        resolver().autoFilter = null;
    }

    /** Copies the persisted entity settings; the target starts unbound. */
    default void copyEntitySettingsTo(EntityTextureMaterial target) {
        target.setPreviewMobId(getPreviewMobId());
        // after setPreviewMobId, which also changes the mode
        target.setTextureMode(getTextureMode());
        target.setArmorTextureFilter(getArmorTextureFilter());
        target.setAutoDetectFromMesh(isAutoDetectFromMesh());
        target.setArmorVariant(isArmorVariant());
    }
}
