package peak.reallypeak.client.photon.fx;

import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.animation.property.TrailInfo;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

//MIT CODE FROM: https://github.com/dfdyz/EpicVFX

public class EFTrailExecutor extends EFPatchExecutor {

    public final AssetAccessor<? extends StaticAnimation> animation;
    public final TrailInfo trailInfo;

    public EFTrailExecutor(FX fx, LivingEntityPatch<?> entityPatch, Joint joint, AssetAccessor<? extends StaticAnimation> animation, TrailInfo info) {
        super(fx, entityPatch.getLevel(), entityPatch, GetAdjustedJointHandler(joint, info));
        this.animation = animation;
        this.trailInfo = info;
        this.setAllowMulti(true);
    }

    public EFTrailExecutor(FX fx, ClientLevel level, LivingEntityPatch<?> entityPatch, Joint joint, AssetAccessor<? extends StaticAnimation> animation, TrailInfo info) {
        super(fx, level, entityPatch, GetAdjustedJointHandler(joint, info));
        this.animation = animation;
        this.trailInfo = info;
        this.setAllowMulti(true);
        this.setRotation(0, 90, 0);
    }

    private boolean lengthFrozen = false;


    public boolean wasInterrupted() {
        AnimationPlayer animPlayer = entityPatch.getAnimator().getPlayerFor(this.animation);
        return !entityPatch.getOriginal().isAlive() || this.animation != animPlayer.getRealAnimation();
    }

    // the ribbon width stays what it was when the trail ended
    public void freezeLength() { lengthFrozen = true; }

    @Override
    public void updateFXObjectTick(IFXObject fxObject) {
        super.updateFXObjectTick(fxObject);

    }

    public boolean canContinue() {
        AnimationPlayer animPlayer = entityPatch.getAnimator().getPlayerFor(this.animation);
        return entityPatch.getOriginal().isAlive()
                && this.animation == animPlayer.getRealAnimation()
                && animPlayer.getElapsedTime() <= this.trailInfo.endTime() + 0.02f;
    }

    public boolean canContinue(float pt) {
        AnimationPlayer animPlayer = entityPatch.getAnimator().getPlayerFor(this.animation);

        float cet = animPlayer.getElapsedTime();
        float pet = animPlayer.getPrevElapsedTime();
        float ret = (cet - pet) * pt + pet;

        return entityPatch.getOriginal().isAlive()
                && this.animation == animPlayer.getRealAnimation()
                && ret <= this.trailInfo.endTime() + 0.02f;
    }

    private float lastGoodLength = -1f;

    //Blade length in world meters
    public float DeriveWorldTrailLength(float partialTicks) {
        if (lengthFrozen && lastGoodLength > 0f) return lastGoodLength;
        OpenMatrix4f tf = getFinalTransform(partialTicks);
        Vec3 a = OpenMatrix4f.transform(tf, trailInfo.start());
        Vec3 b = OpenMatrix4f.transform(tf, trailInfo.end());
        float len = (float) a.distanceTo(b);
        if (!Float.isFinite(len) || len < 1e-4f) {
            if (lastGoodLength < 0f) lastGoodLength = (float) trailInfo.start().distanceTo(trailInfo.end());
            return lastGoodLength;
        }
        return lastGoodLength = len;
    }

}