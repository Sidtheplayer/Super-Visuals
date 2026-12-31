package peak.reallypeak.client.compat_events;

import com.lowdragmc.lowdraglib2.utils.consumer.Consumer4;
import com.lowdragmc.photon.Photon;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.apache.commons.lang3.tuple.Pair;
import peak.reallypeak.SuperVisuals;
import peak.reallypeak.Utils.EFUtils;
import peak.reallypeak.client.photon.executor.AnimBoundJointEffect;
import peak.reallypeak.client.photon.executor.JointTrackedEntityEffect;
import reascer.wom.gameasset.WOMSkills;
import reascer.wom.gameasset.animations.weapons.AnimsNapoleon;
import reascer.wom.gameasset.animations.weapons.AnimsSolar;
import reascer.wom.skill.WOMSkillDataKeys;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.types.animation.StartActionEvent;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.compat.ICompatModule;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.entitypatch.EntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static peak.reallypeak.SuperVisuals.id;
import static yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty.*;


public class WomCompatEvent implements ICompatModule {


    private static String getSubID(String x) {
        return id(x).toString();
    }


    public static Function<PlayerPatch<?>, Pair<SkillContainer, Float>> getSolarHeat = (patch -> {
        SkillContainer passive = patch.getSkill(SkillSlots.WEAPON_PASSIVE);
        if (passive == null) return Pair.of(null, 0.0f);
        if (!passive.hasSkill(WOMSkills.SOLAR_PASSIVE.get())) return Pair.of(null, 0.0f);

        float heat = (passive.getDataManager().hasData(WOMSkillDataKeys.HEAT_LEVEL))
                ? passive.getDataManager().getDataValue(WOMSkillDataKeys.HEAT_LEVEL)
                : 0f;

        return Pair.of(passive
                , heat);

    });

    public static Consumer4<IFXObject, EntityPatch<?>, Map<Entity, List<JointTrackedEntityEffect>>, FXRuntime> manageSolarLoopingFX = ((ifxObject, cachedpatch, entityListMap, fxRuntime) -> {
        if (fxRuntime == null || ifxObject != fxRuntime.root) {
            return;
        }

        if (!(cachedpatch instanceof PlayerPatch<?> playerPatch)) {
            return;
        }

        Pair<SkillContainer, Float> solar;

        try {
            solar = getSolarHeat.apply(playerPatch);
        } catch (Throwable t) {
            fxRuntime.destroy(false);
            return;
        }

        if (solar == null) {
            fxRuntime.destroy(false);
            return;
        }

        SkillContainer container = solar.getLeft();
        if (container == null) {
            fxRuntime.destroy(false);
            return;
        }

        var dataManager = container.getDataManager();
        if (dataManager == null) {
            fxRuntime.destroy(false);
            return;
        }

        if (!dataManager.hasData(WOMSkillDataKeys.SOLAR_OBSCURIDAD)
                || !dataManager.hasData(WOMSkillDataKeys.HEAT_LEVEL)) {
            fxRuntime.destroy(false);
            return;
        }

        Boolean obscuridad = dataManager.getDataValue(WOMSkillDataKeys.SOLAR_OBSCURIDAD);
        Float sheat = dataManager.getDataValue(WOMSkillDataKeys.HEAT_LEVEL);
        if (obscuridad == null || sheat == null) {
            fxRuntime.destroy(false);
            return;
        }


        boolean shouldDestroy = !obscuridad || sheat <= 0.0f;

        if (shouldDestroy) {
            fxRuntime.destroy(false);
        }


    });

    private static ResourceLocation pd(String s){return Photon.id(s);}


    public static void hookOnToWomAnimations(FMLClientSetupEvent e) {
        //Preload shit
        FXHelper.keepPreloaded(
                id("obscuridad_start"),
                id("super_fire"), id("super_fire_weapon"),
                id("super_fire_weapon_lq"), id("super_fire_weapon_mid"),
                id("nepo_smoke_burst"), id("ender_shoot"),

                pd("moonless_trail"),
                pd("backup_trail"),
                pd("nepoleon_trail"),
                pd("agony_trail"),
                pd("antitheus_trail"),
                pd("moonless_blade_edge"),
                pd("iron_staff_trail"),
                pd("gold_staff_trail"),
                pd("dia_staff_trail")
        );

        int overload_delay = EFUtils.AnimationTimeUtils.getWholeTicksFromAnimTime(0.0f);

        EpicFightEventHooks.Animation.START_ACTION.registerEvent((event) -> {
            if (!(event.getEntityPatch() instanceof PlayerPatch<?> patch)) return;
            if (!patch.isLogicalClient()) return;


            if (event.getAnimation().equals(AnimsSolar.SOLAR_BRASERO_OBSCURIDAD)) {
                JointTrackedEntityEffect hx = new JointTrackedEntityEffect(
                        FXHelper.getFX(id("obscuridad_start")),
                        patch.getOriginal().level(), patch.getOriginal(),
                        Armatures.BIPED.get().toolL,
                        new Vec3f(0, 0, 0),
                        EntityEffectExecutor.AutoRotate.NONE,
                        false
                );
                hx.setAllowMulti(true);
                hx.setDelay(15);
                hx.start();
                startObscuridadFlames(patch);
            }





            if (event.getAnimation().equals(AnimsNapoleon.NAPOLEON_OVERLOAD)) {
                nepoSmokeBurst(event, patch, overload_delay);
                AnimsNapoleon.NAPOLEON_OVERLOAD.get().getProperty(TICK_EVENTS);
            }


        }, getSubID("wom_additions"));


    }

    private static void startObscuridadFlames(PlayerPatch<?> patch) {
        float heat = getSolarHeat.apply(patch).getRight();
        if (heat <= 0.0F) return;
        Vec3f solarweapon = new Vec3f(0, 0.6, 0);

        JointTrackedEntityEffect fx = new JointTrackedEntityEffect(
                FXHelper.getFX(id("solar_fire_weapon")),
                patch.getOriginal().level(), patch.getOriginal(),
                Armatures.BIPED.get().toolR,
                solarweapon,
                EntityEffectExecutor.AutoRotate.NONE,
                true
        );
        fx.setAllowMulti(false);
        fx.setDelay(15);
        fx.start();
        fx.addTickCallback(manageSolarLoopingFX);


        JointTrackedEntityEffect xfx = new JointTrackedEntityEffect(
                FXHelper.getFX(id("solar_fire_weapon_lq")),
                patch.getOriginal().level(), patch.getOriginal(),
                Armatures.BIPED.get().toolR,
                solarweapon,
                EntityEffectExecutor.AutoRotate.NONE,
                true
        );
        xfx.setAllowMulti(false);
        xfx.setDelay(15);
        xfx.start();
        xfx.addTickCallback(manageSolarLoopingFX);


        JointTrackedEntityEffect hx = new JointTrackedEntityEffect(
                FXHelper.getFX(id("solar_fire")),
                patch.getOriginal().level(), patch.getOriginal(),
                Armatures.BIPED.get().toolL,
                new Vec3f(0.25, 0, 0),
                EntityEffectExecutor.AutoRotate.NONE,
                false
        );
        hx.setAllowMulti(false);
        hx.start();
        hx.setDelay(15);
        hx.addTickCallback(manageSolarLoopingFX);
    }

    private static void nepoSmokeBurst(StartActionEvent evt, LivingEntityPatch<?> patch, int overload_delay) {
        FX smoke = FXHelper.getFX(id("nepo_smokeburst"));
        if (smoke == null) return;

        Joint joint = Armatures.BIPED.get().toolR;
        Level level = patch.getOriginal().level();
        Entity entity = patch.getOriginal();

        // Base smoke
        AnimBoundJointEffect center = new AnimBoundJointEffect(
                smoke, level, entity,
                joint,
                new Vec3f(0, 0, -1.5f),
                EntityEffectExecutor.AutoRotate.NONE,
                true,
                evt.getAnimation()
        );

        center.setRotation(-90, 0, 0);
        center.setAllowMulti(true);
        center.setForcedDeath(false);
        center.setDelay(overload_delay);
        center.start();


        // First radial
        AnimBoundJointEffect first = new AnimBoundJointEffect(
                smoke, level, entity,
                joint,
                new Vec3f(0.6f, 0, -1.5f),
                EntityEffectExecutor.AutoRotate.XROT,
                true,
                evt.getAnimation()
        );

        first.setRotation(0, 0, 0);
        first.setAllowMulti(true);
        first.setForcedDeath(false);
        first.setDelay(overload_delay);
        first.start();


        // Second radial
        AnimBoundJointEffect second = new AnimBoundJointEffect(
                smoke, level, entity,
                joint,
                new Vec3f(-0.3f, 0, -1.5f),
                EntityEffectExecutor.AutoRotate.XROT,
                true,
                evt.getAnimation()
        );

        second.setRotation(0, 0, 120);
        second.setAllowMulti(true);
        second.setForcedDeath(false);
        second.setDelay(overload_delay);
        second.start();


        // Third radial
        AnimBoundJointEffect third = new AnimBoundJointEffect(
                smoke, level, entity,
                joint,
                new Vec3f(-0.3f, 0, -1.5f),
                EntityEffectExecutor.AutoRotate.XROT,
                true,
                evt.getAnimation()
        );

        third.setRotation(0, 0, 240);
        third.setAllowMulti(true);
        third.setForcedDeath(false);
        third.setDelay(overload_delay);
        third.start();
    }


    @Override
    public void onModEventBus(IEventBus iEventBus) {

    }

    @Override
    public void onGameEventBus(IEventBus iEventBus) {

    }

    @Override
    public void onModEventBusClient(IEventBus iEventBus) {
        iEventBus.addListener(WomCompatEvent::hookOnToWomAnimations);
    }

    @Override
    public void onGameEventBusClient(IEventBus iEventBus) {

    }
}
