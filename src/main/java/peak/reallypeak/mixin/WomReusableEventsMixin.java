package peak.reallypeak.mixin;

import com.lowdragmc.photon.Photon;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import peak.reallypeak.SuperVisuals;
import peak.reallypeak.Utils.EFUtils;
import peak.reallypeak.client.photon.executor.PointEffectExecutor;
import reascer.wom.gameasset.ReuseableEvents;

import reascer.wom.gameasset.animations.weapons.AnimsEnderblaster;
import reascer.wom.gameasset.animations.weapons.AnimsNapoleon;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.utils.math.Vec2f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

@Mixin(value = ReuseableEvents.class, remap = false)
public class WomReusableEventsMixin {

    @Inject(method = "enderblaster_shoot", at = @At("TAIL"))
    private static void sid$InjectIntoEnderShoot(LivingEntityPatch<?> entitypatch, Joint joint, int amount, float radius, Vec2f angle, CallbackInfo ci){
        FX fx = FXHelper.getFX(SuperVisuals.id("ender_shoot"));
        if(fx == null)return;
        LivingEntity entity = entitypatch.getOriginal();
        Quaternionf quat = EFUtils.JointTrack.getJointRotationInTime(entity,joint,0.05f);
        quat.rotateX((float) Math.toRadians(-90));
        Vector3f spawnPos = EFUtils.JointTrack.getjointpos(entity,joint, new Vec3f(0, -0.65, -0.15)).toVector3f();
        PointEffectExecutor executor = new PointEffectExecutor(fx, entitypatch.getLevel(),spawnPos);
        executor.setRotation(quat);
        executor.setOffset(0,0,0);
        executor.setScale(1,1,1);
        executor.setForcedDeath(false);
        executor.start();

    }



}
