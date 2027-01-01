package peak.reallypeak.client.photon.executor;

import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.main.EpicFightSharedConstants;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AnimBoundJointEffect extends JointTrackedEntityEffect{

    public static Map<Entity, List<AnimBoundJointEffect>> CACHE = new HashMap<>();


    private final AnimationManager.AnimationAccessor<? extends DynamicAnimation> bound_Animation;


    /// Makes boundAnimation's PlaySpeedModifier affect FX Speed timeline
    @Setter @Getter
    private boolean useEFPlaySpeed = false;

    @Setter @Getter
    private float rateModifier = 0.0f;

    /**
     * @param fx             photon fx — FXHelper.getFX(ResourceLocation.parse("photon:trail"))
     * @param level          the world level
     * @param entity         the entity to track
     * @param joint          the joint for rotation and position updates
     * @param translation    bone-space offset
     * @param autoRotate     AutoRotate.NONE works for most cases
     * @param updateRotation if true, syncs rotation from the joint matrix each frame
     * @param boundAnimation the animation that this executor is bound to, if current animation of player != boundAnimation >> FX is destroyed
     */
    public AnimBoundJointEffect(FX fx, Level level, Entity entity, Joint joint, Vec3f translation, AutoRotate autoRotate, boolean updateRotation, AnimationManager.AnimationAccessor<? extends DynamicAnimation> boundAnimation) {
        super(fx, level, entity, joint, translation, autoRotate, updateRotation);
        this.bound_Animation = boundAnimation;
    }

    @Override //Directly taken from EntityEffectExecutor
    public void start() {
       super.start();
        if(EpicFightSharedConstants.IS_DEV_ENV) entity.sendSystemMessage(Component.literal("AnimBoundEffek fired"));
    }



    private boolean armed = false;
    private int waited = 0;

    @Override
    public void updateFXObjectTick(IFXObject fxObject) {
        super.updateFXObjectTick(fxObject);
        if (runtime == null || fxObject != runtime.root) return;
        var patch = getCachedPatch();
        if (patch == null || !runtime.isValid() || !runtime.isAlive()) return;
        var player = patch.getAnimator().getPlayerFor(bound_Animation);
        if (player == null) return;

        if (player.getRealAnimation() == bound_Animation) {
            armed = true;
        } else if (armed || ++waited > 10) {
            runtime.destroy(forcedDeath);
        }

    }

    @Override
    public void updateFXObjectFrame(IFXObject fxObject, float partialTicks) {
        super.updateFXObjectFrame(fxObject, partialTicks);
        if(runtime != null){

            if (useEFPlaySpeed) {
                var PlaySpeedModifier = bound_Animation.get().getPlaySpeed(getCachedPatch(), bound_Animation.get());

                float playBackModifier = Math.max( 0, PlaySpeedModifier);
                runtime.setRate(playBackModifier + rateModifier);
            }

        }
    }




}
