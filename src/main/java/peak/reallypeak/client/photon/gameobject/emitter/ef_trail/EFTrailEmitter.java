package peak.reallypeak.client.photon.gameobject.emitter.ef_trail;


import com.lowdragmc.lowdraglib2.configurator.ui.ConfiguratorGroup;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.photon.Photon;
import com.lowdragmc.photon.client.fx.PreloadContext;
import com.lowdragmc.photon.client.fx.timeline.AnimatedPropertyType;
import com.lowdragmc.photon.client.fx.timeline.property.ConfigValueType;
import com.lowdragmc.photon.client.gameobject.FXObject;
import com.lowdragmc.photon.client.gameobject.FXObjectType;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.RuntimeBinding;
import com.lowdragmc.photon.client.gameobject.emitter.Emitter;
import com.lowdragmc.photon.client.gameobject.emitter.aratrail.AraTrailRuntime;
import com.lowdragmc.photon.client.gameobject.emitter.data.CustomDataBindings;
import com.lowdragmc.photon.client.gameobject.emitter.data.RendererSetting;
import com.lowdragmc.photon.client.gameobject.emitter.renderpipeline.RenderPassPipeline;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import peak.reallypeak.client.photon.gameobject.particle.ef_trail.EFTrailParticle;
import peak.reallypeak.client.photon.fx.EFPatchExecutor;
import peak.reallypeak.client.photon.fx.EFTrailExecutor;


import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collections;
import java.util.List;


@ParametersAreNonnullByDefault
public class EFTrailEmitter extends Emitter {
    public static final IGuiTexture ICON = Icons.icon(Photon.MOD_ID, "trail");

    public static int VERSION = 2;

    @Persisted(subPersisted = true)
    public final EFTrailConfig config;

    @LDLRegisterClient(
            name = "ef_trail_emitter",
            registry = "photon:fx_object",
            priority = 2
    )
    public static final FXObjectType TYPE = new FXObjectType() {
        @Override
        public IFXObject create() {
            return new EFTrailEmitter();
        }

        @Override
        public IGuiTexture icon() {
            return ICON;
        }

        @Override
        public int version() {
            return VERSION;
        }

        @Override
        public List<RuntimeBinding> runtimeBindings() {
            return RUNTIME_BINDINGS;
        }

        @Override
        public List<AnimatedPropertyType> animatableProperties(FXObject target) {
            if (!(target instanceof EFTrailEmitter emitter)) {
                return animatableProperties();
            }
            return CustomDataBindings.appendAnimatable(animatableProperties(),
                    emitter.config.additionalGPUDataSetting.customDataStreams(),
                    o -> ((EFTrailEmitter) o).runtime().customData);
        }

        @Override
        public RuntimeBinding resolveRuntimeBinding(FXObject target, String path) {
            var b = super.resolveRuntimeBinding(target, path);
            return b != null ? b : CustomDataBindings.resolve(path, o -> ((EFTrailEmitter) o).runtime().customData);
        }
    };

    private AraTrailRuntime runtime;

    public AraTrailRuntime runtime() {
        if (runtime == null) {
            runtime = new AraTrailRuntime(config);
        }
        return runtime;
    }




    public static final List<RuntimeBinding> RUNTIME_BINDINGS = List.of(
            new RuntimeBinding("duration", "ParticleConfig.duration", ConfigValueType.INT,
                    o -> ((EFTrailEmitter) o).runtime().duration),
            new RuntimeBinding("looping", "ParticleConfig.looping", ConfigValueType.BOOL,
                    o -> ((EFTrailEmitter) o).runtime().looping),
            new RuntimeBinding("thickness", "AraTrails.thickness", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().thickness),
            new RuntimeBinding("maxLength", "AraTrails.maxLength", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().maxLength),
            new RuntimeBinding("lengthFade", "AraTrails.lengthFade", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().lengthFade),
            new RuntimeBinding("thicknessOverLength", "AraTrails.thicknessOverLength", ConfigValueType.NUMBER_FUNCTION,
                    o -> ((EFTrailEmitter) o).runtime().thicknessOverLength),
            new RuntimeBinding("colorOverLength", "AraTrails.colorOverLength", ConfigValueType.COLOR,
                    o -> ((EFTrailEmitter) o).runtime().colorOverLength),
            new RuntimeBinding("thicknessOverTime", "AraTrails.thicknessOverTime", ConfigValueType.NUMBER_FUNCTION,
                    o -> ((EFTrailEmitter) o).runtime().thicknessOverTime),
            new RuntimeBinding("thicknessOverSegmentTime", "AraTrails.thicknessOverSegmentTime", ConfigValueType.NUMBER_FUNCTION,
                    o -> ((EFTrailEmitter) o).runtime().thicknessOverSegmentTime),
            new RuntimeBinding("colorOverTime", "AraTrails.colorOverTime", ConfigValueType.COLOR,
                    o -> ((EFTrailEmitter) o).runtime().colorOverTime),
            new RuntimeBinding("colorOverSegmentTime", "AraTrails.colorOverSegmentTime", ConfigValueType.COLOR,
                    o -> ((EFTrailEmitter) o).runtime().colorOverSegmentTime),
            new RuntimeBinding("initialThickness", "AraTrails.initialThickness", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().initialThickness),
            new RuntimeBinding("time", "AraTrails.time", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().time),
            new RuntimeBinding("minDistance", "AraTrails.minDistance", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().minDistance),
            new RuntimeBinding("timeInterval", "AraTrails.minSpawnTime", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().timeInterval),
            new RuntimeBinding("physicsSetting.enable", "enable", ConfigValueType.BOOL,
                    o -> ((EFTrailEmitter) o).runtime().physics.enable),
            new RuntimeBinding("physicsSetting.warmup", "AraTrails.warmup", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().physics.warmup),
            new RuntimeBinding("physicsSetting.inertia", "AraTrails.inertia", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().physics.inertia),
            new RuntimeBinding("physicsSetting.velocitySmoothing", "AraTrails.velocitySmoothing", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().physics.velocitySmoothing),
            new RuntimeBinding("physicsSetting.damping", "AraTrails.damping", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().physics.damping),
            new RuntimeBinding("renderer.writeCustomMask", "photon.emitter.config.renderer.writeCustomMask", ConfigValueType.BOOL,
                    o -> ((EFTrailEmitter) o).runtime().renderer.writeCustomMask),
            new RuntimeBinding("renderer.maskAlphaCutoff", "photon.emitter.config.renderer.maskAlphaCutoff", ConfigValueType.FLOAT,
                    o -> ((EFTrailEmitter) o).runtime().renderer.maskAlphaCutoff));



    // runtime
    protected EFTrailParticle trailParticle;

    public EFTrailEmitter() {
        this(new EFTrailConfig());
    }

    public EFTrailEmitter(EFTrailConfig config) {
        this.config = config;
    }

    @Override
    public IGuiTexture getIcon() {
        return ICON;
    }

    @Override
    public FXObjectType getFXObjectType() {
        return TYPE;

    }

    @Override
    public void preload(PreloadContext context) {
        config.particleRenderType.preload(context, false, context.isAnimated(this, "renderer.writeCustomMask"));
    }


    @Override
    public EFTrailEmitter shallowCopy() {
        return new EFTrailEmitter(config);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        var tag = super.serializeNBT(provider);
        tag.putInt("_version", VERSION);
        return tag;
    }

    @Override
    public void buildConfigurator(ConfiguratorGroup father) {
        super.buildConfigurator(father);
        config.buildConfigurator(father);
    }

    //////////////////////////////////////
    //*****     particle logic     *****//

    /// ///////////////////////////////////

    @Override
    public int getLifetime() {
        return config.getDuration();
    }

    @Override
    public int getDelay() {
        return super.getDelay();
    }

    @Override
    protected void updateOrigin() {
        super.updateOrigin();
        setLifetime(config.getDuration());
    }

    @Override
    public boolean isLooping() {
        if (effectExecutor instanceof EFPatchExecutor) return false;
        return config.isLooping();
    }

    @Override
    public int getParticleAmount() {
        return trailParticle != null && trailParticle.isAlive() ? 1 : 0;
    }

    @Override
    protected void update(float dt) {
        if (effectExecutor instanceof EFTrailExecutor efTrailExecutor) {
            if (trailParticle.isAlive()) {
                trailParticle.updateTick();
            } else {
                remove();
            }

            var animPlayer = efTrailExecutor.entityPatch.getAnimator()
                    .getPlayerFor(efTrailExecutor.animation);
            var tInfo = efTrailExecutor.trailInfo;

            // guarded: endTime == startTime would divide by zero and give NaN
            this.t = Math.clamp((animPlayer.getElapsedTime() - tInfo.startTime())
                    / Math.max(tInfo.endTime() - tInfo.startTime(), 1e-4f), 0, 1);
        } else {
            if (trailParticle.isAlive()) {
                trailParticle.updateTick();
            } else {
                remove();
            }
            super.update(dt);
        }
    }

    @Override
    public void reset() {
        super.reset();
        if (runtime != null) {
            runtime.clear(); // drop timeline overrides; fall back to authored config
        }
        trailParticle = new EFTrailParticle(this, config);
    }

    @Override
    public boolean useTranslucentPipeline() {
        return config.renderer.getLayer() == RendererSetting.Layer.Translucent;
    }

    public void prepareRenderPass(RenderPassPipeline buffer) {
        if (isVisible()) {
            buffer.pipeQueue(trailParticle.getRenderType(), Collections.singleton(trailParticle));
        }
    }

    //////////////////////////////////////
    //********      Emitter    *********//
    /// ///////////////////////////////////

    @Override
    @Nullable
    public AABB getCullBox(float partialTicks) {
        return config.renderer.getCull().isEnable() ? config.renderer.getCull().getCullAABB(this, partialTicks) : null;
    }

    @Override
    public void remove(boolean force) { //TODO-Changed things here check in game if anything goes awry
        if (trailParticle != null) {
            trailParticle.setRemoved(true);
            super.remove(force);
            if (force) {
                trailParticle.clear();
                if (runtime != null) {
                    runtime.clearRenderOverride(); // free the per-instance override pass's GL on force removal
                }
            }
            if (config.isDestroyRootOnDeath() && effectExecutor instanceof EFPatchExecutor efPatchExecutor) {
                efPatchExecutor.destroy();
            }
        }

    }


}