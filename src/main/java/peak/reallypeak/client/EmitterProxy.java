package peak.reallypeak.client;

import com.lowdragmc.lowdraglib2.math.HDRColor;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import peak.reallypeak.SuperVisuals;
import peak.reallypeak.client.photon.fx.EFTrailExecutor;
import peak.reallypeak.client.photon.gameobject.emitter.ef_trail.EFTrailEmitter;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.animation.PoseMirror;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.client.animation.property.ClientAnimationProperties;
import yesman.epicfight.api.client.animation.property.TrailInfo;
import yesman.epicfight.client.events.engine.RenderEngine;
import yesman.epicfight.client.renderer.patched.item.RenderItemBase;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.List;
import java.util.Optional;

//MIT CODE FROM: https://github.com/dfdyz/EpicVFX

public class EmitterProxy {

    @OnlyIn(Dist.CLIENT)
    public static class Provider implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(@NotNull SimpleParticleType typeIn, ClientLevel level,
                                       double x, double y, double z,
                                       double xSpeed, double ySpeed, double zSpeed) {
            int eid = (int)Double.doubleToRawLongBits(x);
            int animid = (int)Double.doubleToRawLongBits(z);
            int jointId = (int)Double.doubleToRawLongBits(xSpeed);
            int idx = (int)Double.doubleToRawLongBits(ySpeed);
            Entity entity = level.getEntity(eid);

            if (entity == null) {
                return null;
            }

            LivingEntityPatch<?> entitypatch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);

            if (entitypatch == null) {
                return null;
            }

            AnimationManager.AnimationAccessor<? extends StaticAnimation> animation =
                    AnimationManager.byId(animid);

            if (animation == null) {
                return null;
            }

            Optional<List<TrailInfo>> trailInfo = animation.get().getProperty(ClientAnimationProperties.TRAIL_EFFECT);

            if (trailInfo.isEmpty()) {
                return null;
            }

            TrailInfo result = trailInfo.get().get(idx);

            if (result.hand() != null) {
                ItemStack stack = entitypatch.getOriginal().getItemInHand(result.hand());
                RenderItemBase renderItemBase = RenderEngine.getInstance().getItemRenderer(stack);

                if (renderItemBase != null && renderItemBase.trailInfo() != null) {
                    result = renderItemBase.trailInfo().overwrite(result);
                }

            }

            //result = entitypatch.getEntityDecorations().getModifiedTrailInfo(result, result.hand() == null ? CapabilityItem.EMPTY : entitypatch.getAdvancedHoldingItemCapability(result.hand()));

            if (result.playable()) {
                var jt = entitypatch.getArmature().searchJointById(jointId);

                if (entitypatch.isMirrorMode()) {
                    Joint mirroredJoint = entitypatch.getArmature().searchJointByName(PoseMirror.mirrorJointName(jt.getName()));
                    if (mirroredJoint != null) jt = mirroredJoint;
                }

                var fx = FXHelper.getFX(result.texturePath());
                var backUpFx = FXHelper.getFX(SuperVisuals.id("backup_trail"));
                if(fx == null){
                    SuperVisuals.LOGGER.error("No FX named: {}", result.texturePath() + "Trying Reverting to fallback Default");
                    if(backUpFx != null){

                        var exe = new EFTrailExecutor(backUpFx, level,
                                entitypatch, jt, animation, result
                        );
                        exe.start();

                        if (exe.getRuntime() != null) {
                            try {
                                IFXObject object = exe.getRuntime().findObject("trail");
                                if(object instanceof EFTrailEmitter emitter){

                                    InteractionHand hand = result.hand() == null ? InteractionHand.MAIN_HAND : result.hand();

                                    ItemStack stack = entitypatch.getOriginal().getItemInHand(hand);


                                    derivedTrailData data = makeTrailDataFromTrailInfo(result, stack);

                                    setupEmitterForTrail(emitter, data);

                                }
                            } catch (Throwable e) {
                                SuperVisuals.LOGGER.error("Error using backup trail: {}", e.getMessage());
                            }
                        }
                    } else {
                        SuperVisuals.LOGGER.error("Failed making Backup trail too");
                        return null;
                    }
                    return null;
                }

                var exe = new EFTrailExecutor(fx, level,
                        entitypatch, jt, animation, result
                );
                exe.start();

            }
            return null;
        }
    }

    private static void setupEmitterForTrail(EFTrailEmitter emitter, derivedTrailData data) {
        emitter.config.renderer.getMaterials().getFirst().setMaterial(
                data.material
        ).setCull(false).setDepthTest(true).setDepthMask(false);
        emitter.config.setUse_trail_interpolation(data.disableRibbonGuard);
        emitter.config.setDisable_ribbon_guard(data.disableRibbonGuard);
    }

    public static @NotNull derivedTrailData makeTrailDataFromTrailInfo(TrailInfo result, ItemStack stack) {
        String path = String.valueOf(result.texturePath());

        TextureMaterial.HDRMode hdrMode = TextureMaterial.HDRMode.MULTIPLICATIVE;
        float intensity = 1.0f;
        boolean dr = false;

        if (path.contains(".png_")) {
            String[] parts = path.split("\\.png_", 2);
            path = parts[0] + ".png";

            String[] metadata = parts[1].split("_");


            hdrMode = metadata[0].equals("a") ? TextureMaterial.HDRMode.ADDITIVE : TextureMaterial.HDRMode.MULTIPLICATIVE;

            for (int i = 1; i < metadata.length; i++) {
                if (metadata[i].equals("dr")) {
                    dr = true;
                    continue;
                }

                try {
                    intensity = Float.parseFloat(metadata[i]);
                } catch (NumberFormatException ignored) {
                }
            }
        }

        TextureMaterial material = new TextureMaterial(ResourceLocation.parse(path));

        material.setHdr(new HDRColor(
                result.rCol(),
                result.gCol(),
                result.bCol(),
                1.0f,
                intensity
        ));


        material.setHdrMode(hdrMode);
        material.setDiscardThreshold(0.0001f);


        return new derivedTrailData(material, dr);
    }

    public record derivedTrailData(TextureMaterial material, boolean disableRibbonGuard) {
    }


}