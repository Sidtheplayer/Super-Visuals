package peak.reallypeak.client.compat_events;

import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;
import peak.reallypeak.SuperVisuals;
import peak.reallypeak.client.photon.executor.AnimBoundJointEffect;
import reascer.wom.gameasset.animations.weapons.AnimsNapoleon;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.compat.ICompatModule;
import yesman.epicfight.gameasset.Armatures;


public class WomCompatEvent implements ICompatModule {

    private static String getSubID(String x){
        return SuperVisuals.id(x).toString();
    }

    public static void registerEventHookWom(FMLClientSetupEvent event) {

        EpicFightEventHooks.Animation.BEGIN.registerEvent(evt -> {
            var patch = evt.getEntityPatch();
            if(evt.getAnimation().id() == AnimsNapoleon.NAPOLEON_OVERLOAD.id()){
                FX smoke = FXHelper.getFX(SuperVisuals.id("smoke_burst"));
                if(smoke == null) return;

                AnimBoundJointEffect boundJointEffect = new AnimBoundJointEffect(
                        smoke,
                        patch.getOriginal().level(),
                        patch.getOriginal(),
                        Armatures.BIPED.get().toolR,
                        new Vec3f(0, 0.25, 0.25),
                        EntityEffectExecutor.AutoRotate.NONE,
                        true,
                        evt.getAnimation()
                );
                boundJointEffect.setRotation(0 ,20 , -90);
                boundJointEffect.setForcedDeath(false);
                boundJointEffect.start();

                AnimBoundJointEffect x = new AnimBoundJointEffect(
                        smoke,
                        patch.getOriginal().level(),
                        patch.getOriginal(),
                        Armatures.BIPED.get().toolR,
                        new Vec3f(0 , -0.25, 0.25),
                        EntityEffectExecutor.AutoRotate.NONE,
                        true,
                        evt.getAnimation()
                );
                x.setRotation(0 ,-20 , 90);
                boundJointEffect.setForcedDeath(false);
                x.start();

                AnimBoundJointEffect f = new AnimBoundJointEffect(
                        smoke,
                        patch.getOriginal().level(),
                        patch.getOriginal(),
                        Armatures.BIPED.get().toolR,
                        new Vec3f(-0.05, 0.05 ,-2.55),
                        EntityEffectExecutor.AutoRotate.NONE,
                        true,
                        evt.getAnimation()
                );
                f.setRotation(-90 ,-0 , 0);
                f.setForcedDeath(false);
                f.setScale(new Vector3f(0.5f));
                f.start();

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
       iEventBus.addListener(WomCompatEvent::registerEventHookWom);
    }

    @Override
    public void onGameEventBusClient(IEventBus iEventBus) {

    }
}
