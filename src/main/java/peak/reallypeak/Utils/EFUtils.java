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

    private EFUtils(){}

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


    public static final class AnimationTimeUtils {

        private AnimationTimeUtils() {}

        // Minecraft default tick rate
        public static final float TICKS_PER_SECOND = 20.0f;

        // Default animation FPS
        public static final float DEFAULT_FPS = 60.0f;


        // =========================================
        // FRAMES -> TIME
        // =========================================

        // Frame to seconds
        public static float getAnimTimeFromFrame(int frame) {
            return getAnimTimeFromFrame(frame, DEFAULT_FPS);
        }

        public static float getAnimTimeFromFrame(int frame, float fps) {
            return frame / fps;
        }


        // Frame to Minecraft ticks (fractional)
        public static float getTickTimeFromFrame(int frame) {
            return getTickTimeFromFrame(frame, DEFAULT_FPS);
        }

        public static float getTickTimeFromFrame(int frame, float fps) {
            return frame * TICKS_PER_SECOND / fps;
        }


        // Frame to integer ticks
        public static int getWholeTicksFromFrame(int frame, float fps) {
            return (int) Math.floor(getTickTimeFromFrame(frame, fps));
        }

        public static int getRoundedTicksFromFrame(int frame, float fps) {
            return Math.round(getTickTimeFromFrame(frame, fps));
        }

        public static int getCeilTicksFromFrame(int frame, float fps) {
            return (int) Math.ceil(getTickTimeFromFrame(frame, fps));
        }


        // =========================================
        // TIME -> FRAMES / TICKS
        // =========================================

        // Seconds to frame
        public static float getFrameFromAnimTime(float animTime) {
            return getFrameFromAnimTime(animTime, DEFAULT_FPS);
        }

        public static float getFrameFromAnimTime(float animTime, float fps) {
            return animTime * fps;
        }


        // Seconds to integer frame
        public static int getWholeFrameFromAnimTime(float animTime, float fps) {
            return (int) Math.floor(getFrameFromAnimTime(animTime, fps));
        }

        public static int getRoundedFrameFromAnimTime(float animTime, float fps) {
            return Math.round(getFrameFromAnimTime(animTime, fps));
        }


        // Seconds to Minecraft ticks
        public static float getTickTimeFromAnimTime(float animTime) {
            return animTime * TICKS_PER_SECOND;
        }

        // Seconds to integer ticks
        public static int getWholeTicksFromAnimTime(float animTime) {
            return (int) Math.floor(getTickTimeFromAnimTime(animTime));
        }


        // =========================================
        // TICKS -> TIME / FRAMES
        // =========================================

        // Ticks to seconds
        public static float getAnimTimeFromTickTime(int ticks) {
            return (float) ticks / TICKS_PER_SECOND;
        }


        // Ticks to frame
        public static float getFrameFromTickTime(int ticks, float fps) {
            return ticks * fps / TICKS_PER_SECOND;
        }

        public static float getFrameFromTickTime(int ticks) {
            return getFrameFromTickTime(ticks, DEFAULT_FPS);
        }


        // =========================================
        // PARTIAL TICK
        // =========================================

        // Fractional position inside the current Minecraft tick
        public static float getPartialTickFromFrame(int frame, float fps) {
            float tickPosition = getTickTimeFromFrame(frame, fps);

            return tickPosition - (float) Math.floor(tickPosition);
        }

        public static float getPartialTickFromAnimTime(float animTime) {
            float tickPosition = getTickTimeFromAnimTime(animTime);

            return tickPosition - (float) Math.floor(tickPosition);
        }


        // =========================================
        // FRAME / TICK RATES
        // =========================================

        // How many animation frames fit in one Minecraft tick
        public static float getFramesPerTick(float fps) {
            return fps / TICKS_PER_SECOND;
        }

        // Duration of one animation frame in seconds
        public static float getSecondsPerFrame(float fps) {
            return 1.0f / fps;
        }

        // Duration of one Minecraft tick in seconds
        public static float getSecondsPerTick() {
            return 1.0f / TICKS_PER_SECOND;
        }


        // =========================================
        // DURATION CONVERSIONS
        // =========================================

        // Number of frames in a duration
        public static float getFramesFromDuration(float seconds, float fps) {
            return seconds * fps;
        }

        // Number of ticks in a duration
        public static float getTicksFromDuration(float seconds) {
            return seconds * TICKS_PER_SECOND;
        }

        // Duration represented by a frame count
        public static float getDurationFromFrameCount(int frameCount, float fps) {
            return frameCount / fps;
        }

        // Duration represented by a tick count
        public static float getDurationFromTickCount(int tickCount) {
            return tickCount / TICKS_PER_SECOND;
        }
    }


}
