package peak.reallypeak.client.compat_events;

import com.lowdragmc.lowdraglib2.utils.consumer.Consumer4;
import com.lowdragmc.photon.Photon;
import com.lowdragmc.photon.client.fx.*;
import com.lowdragmc.photon.client.gameobject.IFXObject;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.apache.commons.lang3.tuple.Pair;
import org.joml.Vector3f;
import peak.reallypeak.client.photon.executor.AnimBoundJointEffect;
import peak.reallypeak.client.photon.executor.JointTrackedEntityEffect;
import reascer.wom.gameasset.WOMAnimations;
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
import static peak.reallypeak.Utils.EFUtils.AnimationTimeUtils.getWholeTicksFromAnimTime;
import static peak.reallypeak.Utils.FXTracker.*;
import static yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty.*;


public class WomCompatEvent implements ICompatModule {

    private static final String KEY_SOLAR_WEAPON_R  = "solar_fire_weapon";
    private static final String KEY_SOLAR_WEAPON_LQ = "solar_fire_weapon_lq";
    private static final String KEY_SOLAR_FIRE_L    = "solar_fire";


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


    private static boolean isSolarWeapon(PlayerPatch<?> patch) {
        var capability = patch.getAdvancedHoldingItemCapability(patch.getPrimaryHand());
        if (capability == null) return false;
        var innate = capability.getInnateSkill(patch, patch.getValidItemInHand(patch.getPrimaryHand()));
        return innate == WOMSkills.SOLAR_ARCANO.get()
                && capability.getPassiveSkill(patch) == WOMSkills.SOLAR_PASSIVE.value();
    }

    private static boolean isInObscuridad(PlayerPatch<?> patch) {
        if (!isSolarWeapon(patch)) return false;

        Pair<SkillContainer, Float> solar = getSolarHeat.apply(patch);
        if (solar == null || solar.getLeft() == null) return false;
        Float heat = solar.getRight();
        if (heat == null || heat <= 0f) return false;

        SkillContainer innateContainer = patch.getSkill(SkillSlots.WEAPON_INNATE);
        if (innateContainer == null) return false;
        var dm = innateContainer.getDataManager();
        if (dm == null || !dm.hasData(WOMSkillDataKeys.SOLAR_OBSCURIDAD)) return false;
        Boolean flag = dm.getDataValue(WOMSkillDataKeys.SOLAR_OBSCURIDAD);
        return flag == true;
    }

    private static void destroyAllSolarFX(int entityId) {
        destroyTracked(entityId, KEY_SOLAR_WEAPON_R, true);
        destroyTracked(entityId, KEY_SOLAR_WEAPON_LQ, true);
        destroyTracked(entityId, KEY_SOLAR_FIRE_L, false);
    }


    private static String findKeyByExecutorRuntime(int entityId, FXRuntime fxRuntime) {
        for (var e : ifxExecutorTable.row(entityId).entrySet()) {
            if (e.getValue() instanceof JointTrackedEntityEffect jte) {
                try {
                    if (jte.getRuntime() == fxRuntime) return e.getKey();
                } catch (Throwable ignored) {}
            }
        }
        return null;
    }

    private static void destroyTracked(int entityId, String key, boolean force) {
        FXRuntime rt = fxRuntimeTable.remove(entityId, key);
        if (rt != null) rt.destroy(force);
        ifxExecutorTable.remove(entityId, key);
    }



    private static String findKeyForRuntime(int entityId, FXRuntime fxRuntime) {
        for (Map.Entry<String, FXRuntime> e : fxRuntimeTable.row(entityId).entrySet()) {
            if (e.getValue() == fxRuntime) return e.getKey();
        }
        return null;
    }

    public static Consumer4<IFXObject, EntityPatch<?>, Map<Entity, List<JointTrackedEntityEffect>>, FXRuntime>
            manageSolarLoopingFX = (ifxObject, patch, entityListMap, fxRuntime) -> {
        if (fxRuntime == null || ifxObject != fxRuntime.root) return;
        if (!(patch instanceof PlayerPatch<?> playerPatch)) return;
        if (!playerPatch.isLogicalClient()) return;

        int entityId = playerPatch.getId();


        String key = findKeyForRuntime(entityId, fxRuntime);
        if (key == null) {
            key = findKeyByExecutorRuntime(entityId, fxRuntime);
            if (key != null) {
                putRuntime(entityId, key, fxRuntime);
            }
        }


        if (!isInObscuridad(playerPatch)) {
            if (key != null) {
                boolean force = !key.equals( KEY_SOLAR_FIRE_L);
                destroyTracked(entityId, key, force);
            } else if (fxRuntime.isValid()) {

                fxRuntime.destroy(false);
            }
        }
    };

    private static ResourceLocation pd(String s){
        return Photon.id(s);

    }


    public static void hookOnToWomAnimations(FMLClientSetupEvent e) {


        //Preload shit
        FXHelper.keepPreloaded(
                id("obscuridad_start"), id("antitheus_ascension"),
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

        int overload_delay = getWholeTicksFromAnimTime(0.0f);

        EpicFightEventHooks.Animation.START_ACTION.registerEvent((event) -> {
            LivingEntityPatch<?> patch = event.getEntityPatch();
            if (!patch.isLogicalClient()) return;
            boolean isPlayerPatch = patch instanceof PlayerPatch<?>;


            if (event.getAnimation().equals(AnimsSolar.SOLAR_BRASERO_OBSCURIDAD) && isPlayerPatch) {
                 FX fx =  FXHelper.getFX(id("obscuridad_start"));
                 if(fx == null)return;
                JointTrackedEntityEffect hx = new JointTrackedEntityEffect(fx
                        ,
                        patch.getOriginal().level(), patch.getOriginal(),
                        Armatures.BIPED.get().toolL,
                        new Vec3f(0, 0, 0),
                        EntityEffectExecutor.AutoRotate.NONE,
                        false
                );
                hx.setAllowMulti(true);
                hx.setScale(new Vector3f(2.5f));
                hx.setDelay(30);
                hx.start();
                startObscuridadFlames((PlayerPatch<?>) patch);
            }

            if (event.getAnimation().equals(AnimsSolar.SOLAR_BRASERO_CREMATORIO)) {
                int id = event.getEntityPatch().getId();
                destroyAllSolarFX(id);
            }

            if(event.getAnimation().equals(WOMAnimations.ANTITHEUS_ASCENSION)){
                FX fx =  FXHelper.getFX(id("antitheus_ascension"));
                if(fx == null)return;
                AnimBoundJointEffect effect = new AnimBoundJointEffect(
                        fx,
                        patch.getOriginal().level(),
                        patch.getOriginal(),
                        patch.getArmature().rootJoint,
                        Vec3f.ZERO,
                        EntityEffectExecutor.AutoRotate.NONE,
                        false,
                        event.getAnimation()
                );
                effect.setUseEFPlaySpeed(true);
                effect.setOffset(0,0.5,0);
                effect.start();
            }





            if (event.getAnimation().equals(AnimsNapoleon.NAPOLEON_OVERLOAD)) {
                nepoSmokeBurst(event, patch, overload_delay);
                AnimsNapoleon.NAPOLEON_OVERLOAD.get().getProperty(TICK_EVENTS);
            }


        }, getSubID("wom_additions"));


        EpicFightEventHooks.Player.TICK_EPICFIGHT_MODE.registerEvent(event -> {
            PlayerPatch<?> patch = event.getPlayerPatch();
            if (!patch.isLogicalClient()) return;  ///NOTE CHECK FOR LOGICAL CLIENT EVERY EVENT HOOK WE DO HERE

            if (isInObscuridad(patch)) {
                startObscuridadFlames(patch);
            } else {
                destroyAllSolarFX(patch.getId());
            }
        }, getSubID("manage_wom_looping"));


    }



    private static void startObscuridadFlames(PlayerPatch<?> patch) {
        int entityId = patch.getId();
        float heat = getSolarHeat.apply(patch).getRight();
        if (heat <= 0.0F) return;

        Vec3f solarweapon = new Vec3f(0, 0.6, 0);

        if (!ifxExecutorTable.contains(entityId, KEY_SOLAR_WEAPON_R)) {
            FX fxObj = FXHelper.getFX(id("solar_fire_weapon"));
            if (fxObj != null) {
                JointTrackedEntityEffect fx = new JointTrackedEntityEffect(
                        fxObj, patch.getOriginal().level(), patch.getOriginal(),
                        Armatures.BIPED.get().toolR, solarweapon,
                        EntityEffectExecutor.AutoRotate.NONE, true);
                fx.setAllowMulti(false);
                fx.setDelay(15);
                putFXExec(entityId, KEY_SOLAR_WEAPON_R, fx);              // mark BEFORE start
                fx.addTickCallback(manageSolarLoopingFX);
                fx.start();
                FXRuntime rt = fx.getRuntime();
                if (rt != null) putRuntime(entityId, KEY_SOLAR_WEAPON_R, rt);
            }
        }

        if (!ifxExecutorTable.contains(entityId, KEY_SOLAR_WEAPON_LQ)) {
            FX fxObj = FXHelper.getFX(id("solar_fire_weapon_lq"));
            if (fxObj != null) {
                JointTrackedEntityEffect xfx = new JointTrackedEntityEffect(
                        fxObj, patch.getOriginal().level(), patch.getOriginal(),
                        Armatures.BIPED.get().toolR, solarweapon,
                        EntityEffectExecutor.AutoRotate.NONE, true);
                xfx.setAllowMulti(false);
                xfx.setForcedDeath(true);
                xfx.setDelay(15);
                putFXExec(entityId, KEY_SOLAR_WEAPON_LQ, xfx);
                xfx.addTickCallback(manageSolarLoopingFX);
                xfx.start();
                FXRuntime rt = xfx.getRuntime();
                if (rt != null) putRuntime(entityId, KEY_SOLAR_WEAPON_LQ, rt);
            }
        }

        if (!ifxExecutorTable.contains(entityId, KEY_SOLAR_FIRE_L)) {
            FX fxObj = FXHelper.getFX(id("solar_fire"));
            if (fxObj != null) {
                JointTrackedEntityEffect hx = new JointTrackedEntityEffect(
                        fxObj, patch.getOriginal().level(), patch.getOriginal(),
                        Armatures.BIPED.get().toolL, new Vec3f(0.25f, 0, 0),
                        EntityEffectExecutor.AutoRotate.NONE, false);
                hx.setAllowMulti(false);
                hx.setDelay(15);
                putFXExec(entityId, KEY_SOLAR_FIRE_L, hx);
                hx.addTickCallback(manageSolarLoopingFX);
                hx.start();
                FXRuntime rt = hx.getRuntime();
                if (rt != null) putRuntime(entityId, KEY_SOLAR_FIRE_L, rt);
            }
        }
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
        center.setUseEFPlaySpeed(true);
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
        center.setUseEFPlaySpeed(true);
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
        center.setUseEFPlaySpeed(true);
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
