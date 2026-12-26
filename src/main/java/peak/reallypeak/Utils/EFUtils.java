package peak.reallypeak.Utils;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

public class EFUtils {

    /**
     * thanks to yonchi for this code  😉
     */
    public static class JointTrack {
        public static Vec3 getJointWithTranslation(LocalPlayer renderer, Entity ent, Vec3f translation, Joint joint) {
            if (renderer != null && ent != null && translation != null) {
                if (renderer.level().isClientSide) {
                    LivingEntityPatch<?> entitypatch = EpicFightCapabilities.getEntityPatch(ent, LivingEntityPatch.class);
                    if (entitypatch != null) {
                        float interpolation = 0.0F;
                        OpenMatrix4f transformMatrix;
                        transformMatrix = entitypatch.getArmature().getBoundTransformFor(entitypatch.getAnimator().getPose(interpolation), joint);
                        transformMatrix.translate(translation);
                        OpenMatrix4f.mul((new OpenMatrix4f()).rotate(-((float) Math.toRadians(entitypatch.getOriginal().yBodyRotO + 180.0F)), new Vec3f(0.0F, 1.0F, 0.0F)), transformMatrix, transformMatrix);
                        return new Vec3(
                                (double) transformMatrix.m30 + (entitypatch.getOriginal()).getX(),
                                (double) transformMatrix.m31 + ((entitypatch.getOriginal()).getY() + (ent.getBbHeight() / 1.8) - 1),
                                (double) transformMatrix.m32 + (entitypatch.getOriginal()).getZ()
                        );
                    }
                }
            }
            return null;
        }

        public static Quaternionf getJointRotationInTime(LivingEntity entity, Joint joint, float partialTicks) {

            LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);

            Pose pose = patch.getAnimator().getPose(partialTicks);
            Vec3 pos = patch.getOriginal().getPosition(partialTicks);

            OpenMatrix4f worldModelTf = OpenMatrix4f
                    .createTranslation((float) pos.x, (float) pos.y, (float) pos.z)
                    .rotateDeg(180.0F, Vec3f.Y_AXIS)
                    .mulBack(patch.getModelMatrix(partialTicks));

            OpenMatrix4f jointTf = patch.getArmature()
                    .getBoundTransformFor(pose, joint).mulFront(worldModelTf);

            Matrix4f jomlMatrix = new Matrix4f(
                    jointTf.m00, jointTf.m01, jointTf.m02, jointTf.m03,
                    jointTf.m10, jointTf.m11, jointTf.m12, jointTf.m13,
                    jointTf.m20, jointTf.m21, jointTf.m22, jointTf.m23,
                    jointTf.m30, jointTf.m31, jointTf.m32, jointTf.m33
            );
            return new Quaternionf().setFromUnnormalized(jomlMatrix);
        }


        public static Vec3 getjointpos(LivingEntity entity, Joint joint, Vec3f translation) {
            LivingEntityPatch<?> entitypatch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);
            if (entitypatch != null) {
                OpenMatrix4f transformMatrix = entitypatch.getArmature().getBoundTransformFor(entitypatch.getAnimator().getPose(0.0F), joint);
                transformMatrix.translate(translation);
                OpenMatrix4f.mul((new OpenMatrix4f()).rotate(-((float) Math.toRadians(entitypatch.getOriginal().yBodyRotO + 180.0F)), new Vec3f(0.0F, 1.0F, 0.0F)), transformMatrix, transformMatrix);
                return new Vec3(
                        (double) transformMatrix.m30 + (entitypatch.getOriginal()).getX(),
                        (double) transformMatrix.m31 + ((entitypatch.getOriginal()).getY() + (entity.getBbHeight() / 1.8) - 1),
                        (double) transformMatrix.m32 + (entitypatch.getOriginal()).getZ()
                );
            }
            return null;
        }
    }

    /// made for converting photon fx time gotten from delay-testing fx in minecraft to anim time
    public static float getAnimTimeFromTickTime(int ticks) {
        return (float) ticks / 20;
    }

    /// assumes animation to be at 60 frames per second
    public static float getAnimTimeFromFrame(int frame) {
        return (float) frame / 60;
    }

}
