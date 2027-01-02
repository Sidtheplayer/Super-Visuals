package peak.reallypeak.client.photon;

import com.google.common.collect.MapMaker;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.EntityForm;
import com.lowdragmc.photon.client.vfx.data.EntityLimbs;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.model.armature.HumanoidArmature;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * <p>Photon's limbs, taken from Epic Fight's joints.</p>
 * <p>Forearms are the hands, shins are the feet; upper arms, thighs and torso count as other parts.</p>
 * <p><b>Limitation:</b> humanoid armatures only.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class EpicFightLimbs {

    private record Segment(Vector3d center, Quaternionf turn, Vector3f extent, Vector3f end, EntityLimbs.Kind kind) {
    }

    private record Sample(double time, List<Segment> segments) {
    }

    private static final class History {
        @Nullable
        Sample last, before;
    }

    // as Photon does: speed is measured over at least half a tick
    private static final double SHORTEST = 0.5, LONGEST = 10;
    private static final Map<Entity, History> HISTORY = new MapMaker().weakKeys().makeMap();

    private EpicFightLimbs() {
    }

    /** Null when Epic Fight is not drawing this entity, so Photon should look at the vanilla model. */
    @Nullable
    public static List<EntityLimbs.Limb> of(Entity entity) {
        if (!(entity instanceof LivingEntity)) return null;
        var patch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);
        if (patch == null || !patch.overrideRender()) return null;
        if (!(patch.getArmature() instanceof HumanoidArmature armature)) return null;

        // takes the model, which also poses the armature for this frame
        var form = EntityForm.of(entity, true);
        var now = new Sample(form.time(), segments(entity, patch, armature, new Vector3d(form.place())));

        var history = HISTORY.computeIfAbsent(entity, any -> new History());
        if (history.last == null || now.time() < history.last.time()) {
            history.last = now;
            history.before = null;
        } else if (now.time() - history.last.time() >= SHORTEST) {
            history.before = history.last;
            history.last = now;
        }
        var from = history.before == null ? history.last : history.before;
        return limbs(from, now);
    }

    private static List<EntityLimbs.Limb> limbs(Sample from, Sample now) {
        double ticks = now.time() - from.time();
        boolean moves = ticks > 0.01 && ticks < LONGEST && from.segments().size() == now.segments().size();
        var limbs = new ArrayList<EntityLimbs.Limb>();
        for (int i = 0; i < now.segments().size(); i++) {
            var segment = now.segments().get(i);
            var velocity = new Vector3f();
            var spin = new Vector3f();
            if (moves) {
                float rate = (float) (20 / ticks);
                var was = from.segments().get(i);
                velocity.set(segment.center().sub(was.center(), new Vector3d())).mul(rate);
                var turned = segment.turn().mul(was.turn().conjugate(new Quaternionf()), new Quaternionf());
                if (turned.w < 0) turned.set(-turned.x, -turned.y, -turned.z, -turned.w);
                spin.set(turned.x, turned.y, turned.z);
                float sine = spin.length();
                if (sine > 1e-6f) spin.mul(2 * (float) Math.atan2(sine, turned.w) / sine * rate);
            }
            limbs.add(new EntityLimbs.Limb(segment.kind(), segment.center(), segment.turn(), segment.extent(),
                    segment.end(), velocity, spin));
        }
        return limbs;
    }

    /** Where the joints are now, in the world. In Photon's order of kinds. */
    private static List<Segment> segments(Entity entity, LivingEntityPatch<?> patch, HumanoidArmature a,
                                          Vector3d place) {
        var minecraft = Minecraft.getInstance();
        boolean frozen = minecraft.level != null && minecraft.level.tickRateManager().isEntityFrozen(entity);
        float partial = minecraft.getTimer().getGameTimeDeltaPartialTick(!frozen);

        // what Epic Fight's renderer does to its pose stack
        var model = new Matrix4f()
                .scaling(((LivingEntity) entity).getScale())
                .rotateY((float) Math.PI)
                .mul(joml(patch.getModelMatrix(partial)));
        var poses = a.getPoseMatrices();

        var segments = new ArrayList<Segment>();
        add(segments, EntityLimbs.Kind.RIGHT_HAND, model, poses, a.handR, bind(a.handR), a.toolR, bind(a.toolR), 0.12f, place);
        add(segments, EntityLimbs.Kind.LEFT_HAND, model, poses, a.handL, bind(a.handL), a.toolL, bind(a.toolL), 0.12f, place);
        add(segments, EntityLimbs.Kind.RIGHT_FOOT, model, poses, a.legR, bind(a.legR), a.legR, floor(a.legR), 0.12f, place);
        add(segments, EntityLimbs.Kind.LEFT_FOOT, model, poses, a.legL, bind(a.legL), a.legL, floor(a.legL), 0.12f, place);
        add(segments, EntityLimbs.Kind.HEAD, model, poses, a.head, bind(a.head), a.head, bind(a.head).add(0, 0.5f, 0), 0.25f, place);
        add(segments, EntityLimbs.Kind.OTHER, model, poses, a.torso, bind(a.torso), a.chest, bind(a.head), 0.2f, place);
        add(segments, EntityLimbs.Kind.OTHER, model, poses, a.armR, bind(a.armR), a.handR, bind(a.handR), 0.12f, place);
        add(segments, EntityLimbs.Kind.OTHER, model, poses, a.armL, bind(a.armL), a.handL, bind(a.handL), 0.12f, place);
        add(segments, EntityLimbs.Kind.OTHER, model, poses, a.thighR, bind(a.thighR), a.legR, bind(a.legR), 0.12f, place);
        add(segments, EntityLimbs.Kind.OTHER, model, poses, a.thighL, bind(a.thighL), a.legL, bind(a.legL), 0.12f, place);
        return segments;
    }

    /** A box from one point to another, each carried by its joint. Points are given as in the bind pose. */
    private static void add(List<Segment> segments, EntityLimbs.Kind kind, Matrix4f model, OpenMatrix4f[] poses,
                            Joint fromJoint, Vector3f fromBind, Joint toJoint, Vector3f toBind,
                            float thickness, Vector3d place) {
        var from = skin(model, poses, fromJoint, fromBind);
        var to = skin(model, poses, toJoint, toBind);
        var along = to.sub(from, new Vector3f());
        float length = along.length();
        var turn = length < 1e-4f ? new Quaternionf() : new Quaternionf().rotationTo(new Vector3f(0, 1, 0), along);
        var middle = from.add(to, new Vector3f()).mul(0.5f);
        var center = new Vector3d(place).add(middle.x, middle.y, middle.z);
        var extent = new Vector3f(thickness, Math.max(length / 2, thickness), thickness);
        segments.add(new Segment(center, turn, extent, along.mul(0.5f), kind));
    }

    private static Vector3f skin(Matrix4f model, OpenMatrix4f[] poses, Joint joint, Vector3f bindPoint) {
        return new Matrix4f(model)
                .mul(joml(poses[joint.getId()]))
                .mul(joml(joint.getToOrigin()))
                .transformPosition(new Vector3f(bindPoint));
    }

    /** Where the joint sits in the bind pose. */
    private static Vector3f bind(Joint joint) {
        return joml(joint.getToOrigin()).invert().getTranslation(new Vector3f());
    }

    /** Straight below the joint in the bind pose: the sole under a knee. */
    private static Vector3f floor(Joint joint) {
        var point = bind(joint);
        point.y = 0;
        return point;
    }

    private static Matrix4f joml(OpenMatrix4f m) {
        return new Matrix4f(
                m.m00, m.m01, m.m02, m.m03,
                m.m10, m.m11, m.m12, m.m13,
                m.m20, m.m21, m.m22, m.m23,
                m.m30, m.m31, m.m32, m.m33);
    }
}
