package peak.reallypeak.compat.epicfight_api.event;

import lombok.Getter;
import yesman.epicfight.api.event.LivingEntityPatchEvent;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

public class SkillRemovedEvent  extends LivingEntityPatchEvent {

    @Getter
    private final Skill removedSkill;


    public SkillRemovedEvent(LivingEntityPatch<?> entityPatch, Skill removedSkill) {
        super(entityPatch);
        this.removedSkill = removedSkill;
    }


}
