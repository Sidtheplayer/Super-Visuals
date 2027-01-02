package peak.reallypeak.compat.epicfight_api;

import org.jetbrains.annotations.ApiStatus;
import peak.reallypeak.compat.epicfight_api.event.SkillInitiateEvent;
import peak.reallypeak.compat.epicfight_api.event.SkillRemovedEvent;
import yesman.epicfight.api.event.EventHook;


@ApiStatus.Internal
public final class CustomEFHooks {

    CustomEFHooks(){}

    public static final class Player {

        Player() {
        }

        public static final EventHook<SkillInitiateEvent> SKILL_ON_INITIATE = EventHook.createEventHook();
        public static final EventHook<SkillRemovedEvent> SKILL_ON_REMOVED = EventHook.createEventHook();


    }

}
