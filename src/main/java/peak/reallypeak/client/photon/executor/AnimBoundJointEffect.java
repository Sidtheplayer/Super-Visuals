package peak.reallypeak.client.photon.executor;

import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AnimBoundJointEffect extends JointTrackedEntityEffect{

    public static Map<Entity, List<AnimBoundJointEffect>> CACHE = new HashMap<>();


    private final AnimationManager.AnimationAccessor<? extends DynamicAnimation> bound_Animation;

    /**
     * @param fx             photon fx — FXHelper.getFX(ResourceLocation.parse("photon:trail"))
     * @param level          the world level
     * @param entity         the entity to track
     * @param joint          the joint for rotation and position updates
     * @param translation    bone-space offset
     * @param autoRotate     AutoRotate.NONE works for most cases
     * @param updateRotation if true, syncs rotation from the joint matrix each frame
     */
    public AnimBoundJointEffect(FX fx, Level level, Entity entity, Joint joint, Vec3f translation, AutoRotate autoRotate, boolean updateRotation, AnimationManager.AnimationAccessor<? extends DynamicAnimation> boundAnimation) {
        super(fx, level, entity, joint, translation, autoRotate, updateRotation);
        this.bound_Animation = boundAnimation;
    }

    @Override //Directly taken from EntityEffectExecutor
    public void start() {
        if (!entity.isAlive()) return;

        var effects = CACHE.computeIfAbsent(entity, p -> new ArrayList<>());
        if (shouldSkipStart(effects)) {
            return;
        }
        resetFinishedNotification();
        this.runtime = fx.createRuntime();
        var root = this.runtime.getRoot();
        root.updatePos(entity.getEyePosition().toVector3f().add(offset.x, offset.y, offset.z));
        root.updateRotation(rotation);
        root.updateScale(scale);
        this.runtime.emit(this, delay);
        effects.add(this);
    }

    @Override
    public void updateFXObjectTick(IFXObject fxObject) {
        super.updateFXObjectTick(fxObject);
        var cachedPatch = this.getCachedPatch();
        detectInterruptions(runtime, cachedPatch, this.bound_Animation, this.forcedDeath);

    }

    /** Detect interruptions in Animation when playing back an FX and destroy the FX if the animation is interrupted **/
    public static void detectInterruptions(FXRuntime runtime, LivingEntityPatch<?> entityPatch, AnimationManager.AnimationAccessor<? extends DynamicAnimation> bound_Animation, boolean forcedDeath){
        if(runtime != null && runtime.isValid() && runtime.isAlive()){
           var AnimPlayer = entityPatch.getAnimator().getPlayerFor(bound_Animation);
           if(AnimPlayer != null){
               var cur_anim = AnimPlayer.getAnimation();
               if(cur_anim != bound_Animation){
                   runtime.destroy(forcedDeath);
               }
           }
        }
    }

}
