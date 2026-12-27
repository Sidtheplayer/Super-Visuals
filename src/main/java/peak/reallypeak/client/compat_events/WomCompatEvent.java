package peak.reallypeak.client.compat_events;

import com.lowdragmc.photon.Photon;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.womp.api.animation.AnimUtils;
import org.joml.Vector3f;
import peak.reallypeak.SuperVisuals;
import peak.reallypeak.Utils.EFUtils;
import peak.reallypeak.client.photon.executor.AnimBoundJointEffect;
import reascer.wom.gameasset.animations.weapons.AnimsNapoleon;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.animation.property.AnimationProperty;
import yesman.epicfight.api.client.animation.property.ClientAnimationProperties;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.compat.ICompatModule;
import yesman.epicfight.gameasset.Armatures;


public class WomCompatEvent implements ICompatModule {

    private static String getSubID(String x){
        return SuperVisuals.id(x).toString();
    }

    public static void hookOnToWomAnimations(FMLClientSetupEvent event) {


        int overload_delay = EFUtils.AnimationTimeUtils.getWholeTicksFromAnimTime(0.0f);

        EpicFightEventHooks.Animation.BEGIN.registerEvent(evt -> {
            var patch = evt.getEntityPatch();
            if (!patch.isLogicalClient()) return;
            if (evt.getAnimation().id() == AnimsNapoleon.NAPOLEON_OVERLOAD.id()) {

                FX smoke = FXHelper.getFX(SuperVisuals.id("nepo_smokeburst"));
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


                // First radial instance
                AnimBoundJointEffect first = new AnimBoundJointEffect(
                        smoke, level, entity,
                        joint,
                        new Vec3f(0.6f, 0, -1.5f),
                        EntityEffectExecutor.AutoRotate.NONE,
                        true,
                        evt.getAnimation()
                );

                first.setRotation(0, 0, -10);
                first.setAllowMulti(true);
                first.setForcedDeath(false);
                first.setDelay(overload_delay);
                first.start();


                // Second radial instance
                AnimBoundJointEffect second = new AnimBoundJointEffect(
                        smoke, level, entity,
                        joint,
                        new Vec3f(-0.3f, 0, -1.5f),
                        EntityEffectExecutor.AutoRotate.NONE,
                        true,
                        evt.getAnimation()
                );

                second.setRotation(0, 0, 120);
                second.setAllowMulti(true);
                second.setForcedDeath(false);
                second.setDelay(overload_delay);
                second.start();


                // Third radial instance
                AnimBoundJointEffect third = new AnimBoundJointEffect(
                        smoke, level, entity,
                        joint,
                        new Vec3f(-0.3f, 0, -1.5f),
                        EntityEffectExecutor.AutoRotate.NONE,
                        true,
                        evt.getAnimation()
                );

                third.setRotation(0, 0, 250);
                third.setAllowMulti(true);
                third.setForcedDeath(false);
                third.setDelay(overload_delay);
                third.start();
            }


        }, getSubID("wom_additions") );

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
