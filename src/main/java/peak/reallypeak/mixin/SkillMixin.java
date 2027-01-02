package peak.reallypeak.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import peak.reallypeak.compat.epicfight_api.CustomEFHooks;
import peak.reallypeak.compat.epicfight_api.event.SkillInitiateEvent;
import peak.reallypeak.compat.epicfight_api.event.SkillRemovedEvent;
import yesman.epicfight.api.event.EntityEventListener;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;

@Mixin(value = Skill.class,remap = false)
public class SkillMixin {

    @Inject(method = "onInitiate", at = @At("TAIL"))
    private void fireSkillInitiateEventHook(SkillContainer container, EntityEventListener eventListener, CallbackInfo ci){

        SkillInitiateEvent skillInitiateEvent = new SkillInitiateEvent(
                container.getExecutor(),
                container.getSkill() ,
                container
        );

        CustomEFHooks.Player.SKILL_ON_INITIATE.postWithListener(skillInitiateEvent, eventListener);

    }

    @Inject(method = "onRemoved", at = @At("TAIL"))
    private void fireSkillRemovedEventHook(SkillContainer container, CallbackInfo ci){

       SkillRemovedEvent skillRemovedEvent = new SkillRemovedEvent(
                container.getExecutor(),
                container.getSkill()
        );

        CustomEFHooks.Player.SKILL_ON_REMOVED.post(skillRemovedEvent);

    }





}
