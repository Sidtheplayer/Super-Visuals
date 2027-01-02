package peak.reallypeak.compat.epicfight_api.event;

import lombok.Getter;
import yesman.epicfight.api.event.LivingEntityPatchEvent;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

public class SkillInitiateEvent extends LivingEntityPatchEvent {

    @Getter
    private final Skill InitiatedSkill;

    @Getter
    private final SkillContainer skillContainer;

    public SkillInitiateEvent(LivingEntityPatch<?> entityPatch, Skill initiatedSkill, SkillContainer skillContainer) {
        super(entityPatch);
        InitiatedSkill = initiatedSkill;
        this.skillContainer = skillContainer;
    }




}
