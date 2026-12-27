package peak.reallypeak.client.compat_events;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import reascer.wom.gameasset.animations.weapons.AnimsEnderblaster;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.compat.ICompatModule;


public class WomCompatEvent implements ICompatModule {

    public static void onAttackPhases(FMLClientSetupEvent event){
        EpicFightEventHooks.Animation.ATTACK_PHASE_END.registerEvent(attackPhaseEndEvent -> {
            if(attackPhaseEndEvent.getAnimation().equals(AnimsEnderblaster.ENDERBLASTER_TWOHAND_SHOOT_3)){
                if(attackPhaseEndEvent.isAnimationTerminated())return;

            }
        });
    }


    @Override
    public void onModEventBus(IEventBus iEventBus) {

    }

    @Override
    public void onGameEventBus(IEventBus iEventBus) {

    }

    @Override
    public void onModEventBusClient(IEventBus iEventBus) {

    }

    @Override
    public void onGameEventBusClient(IEventBus iEventBus) {

    }
}
