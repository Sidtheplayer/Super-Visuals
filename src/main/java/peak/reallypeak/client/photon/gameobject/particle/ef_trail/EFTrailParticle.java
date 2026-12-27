package peak.reallypeak.client.photon.gameobject.particle.ef_trail;

import com.lowdragmc.photon.client.fx.fxpack.FXPacks;
import com.lowdragmc.photon.client.gameobject.emitter.IParticleEmitter;
import com.lowdragmc.photon.client.gameobject.particle.TrailSamplingMode;
import com.lowdragmc.photon.client.gameobject.particle.aratrail.AraTrailParticle;
import org.joml.Vector4f;

import peak.reallypeak.SuperVisuals;
import peak.reallypeak.client.photon.fx.EFTrailExecutor;
import peak.reallypeak.client.photon.gameobject.emitter.ef_trail.EFTrailConfig;
import peak.reallypeak.mixin.AraTrailParticleAccessor;
import yesman.epicfight.api.client.animation.property.TrailInfo;
import yesman.epicfight.main.EpicFightSharedConstants;

public class EFTrailParticle extends AraTrailParticle {
    public EFTrailExecutor efTrailExecutor;
    private boolean shouldRemove = false;
    private int age = 0;
    private int lifeTick;

    // Mixin accessor
    private final AraTrailParticleAccessor THIS = (AraTrailParticleAccessor) this;


    private EFTrailConfig trailConfig;

    public EFTrailParticle(IParticleEmitter emitter, EFTrailConfig config) {
        super(emitter, config);

        this.trailConfig = config;

        if (emitter.getEffectExecutor() instanceof EFTrailExecutor patchExecutor) {
            this.efTrailExecutor = patchExecutor;
            if (config.useEFLifetime()) {
                this.setLifetimeSupplier(this::getLiftTimeEF);
            }
            this.lifeTick = efTrailExecutor.trailInfo.trailLifetime();
            // Photon draws position +/- bitangent * thickness so the multiplier is half the blade length
            this.setThicknessMultiplierSupplier(pt -> 0.5f * efTrailExecutor.DeriveWorldTrailLength(pt));
        }

        // ---- Setup fading through colour multiplier ----
        this.setColorMultiplierSupplier(partialTicks -> {
            float fade = getFading(partialTicks);
            return new Vector4f(1.0f, 1.0f, 1.0f, fade);
        });

        // IMPORTANT: do NOT set worldPositionSupplier to far-away – it causes jumps.
    }

    private float getLiftTimeEF() {
        if (efTrailExecutor != null) return efTrailExecutor.trailInfo.trailLifetime() / 20f;
        return config.time;
    }

    private boolean started(float partialTicks) {
        if (efTrailExecutor != null) {
            var animPlayer = efTrailExecutor.entityPatch.getAnimator()
                    .getPlayerFor(efTrailExecutor.animation);
            var tInfo = efTrailExecutor.trailInfo;
            float cet = animPlayer.getElapsedTime();
            float pet = animPlayer.getPrevElapsedTime();
            float ret = (cet - pet) * partialTicks + pet;
            return ret > tInfo.startTime() - 0.02f;
        }
        return true;
    }


    @Override
    public void updateDynamicData(float pt) {
        if (efTrailExecutor != null) efTrailExecutor.poseRootAt(pt);
        super.updateDynamicData(pt);
    }


    @Override
    public void updateTick(float dt) {
        if (dt <= 0) return;
        try {

            applyTrailInfoSampleRate();
            if (samplingMode() == TrailSamplingMode.Tick) legacyTick(dt);
            else {
                frameTick(dt);
                checkHeadPoint();
            }
        } finally {
            removalStep();
        }
    }


    private void endTrail() {
        shouldRemove = true;
        lifeTick = age + efTrailExecutor.trailInfo.trailLifetime();
        efTrailExecutor.freezeLength();
        setRemoved(true);
    }


    private void applyTrailInfoSampleRate() {
        if (efTrailExecutor != null && trailConfig.isUse_trail_interpolation()) {
            config.sampleRate = Math.clamp(efTrailExecutor.trailInfo.interpolateCount() * 2f, 8f, 240f);
        }
    }


    //Previous logic from dfdyz edited
    private void legacyTick(float dt) {
        if (getOnUpdate() != null) getOnUpdate().run();
        float timeStep = dt / 20f;
        updateDynamicData(1.0f);   // called directly so the override above always runs

        if (!isRemoved()) {
            THIS.I_updateVelocity(timeStep);
            if (runtime.physics.isEnable()) THIS.I_physicsStep(timeStep);
            if (started(1.0f)) {
                THIS.I_emissionStep(timeStep);
                THIS.I_snapLastPointToTransform();
                checkHeadPoint();
            }
        } else if (runtime.physics.isEnable()) {
            THIS.I_physicsStep(timeStep);
        }
        THIS.I_updatePointsLifecycle(timeStep);
        if (efTrailExecutor != null && efTrailExecutor.wasInterrupted()) endTrail();
    }


    private void frameTick(float dt) {
        if (efTrailExecutor != null && !started(1.0f)) {
            if (getOnUpdate() != null) getOnUpdate().run();
            updateDynamicData(1.0f);
            THIS.I_updatePointsLifecycle(dt / 20f);
            if (efTrailExecutor != null && efTrailExecutor.wasInterrupted()) endTrail();
            return;
        }
        super.updateTick(dt);


    }

    private void removalStep() {
        if (efTrailExecutor != null) {
            if (shouldRemove) {
                if (age >= lifeTick && !isRemoved()) {
                    setRemoved(true);
                    //clear();
                }
            } else if (!efTrailExecutor.canContinue()) {
                shouldRemove = true;
                lifeTick = age + efTrailExecutor.trailInfo.trailLifetime();
                if (TrailInfo.isValidTime(efTrailExecutor.trailInfo.fadeTime())) setRemoved(true);
            }
            ++age;
        }
    }



    private void checkHeadPoint() {
        boolean debug = false;
        if (!debug) return;
        if (!EpicFightSharedConstants.IS_DEV_ENV) return;
        var pts = getFxPoints();
        int n = pts.size();
        if (n == 0) return;
        var p = pts.get(n - 1);
        boolean bad = !p.position.isFinite() || !p.normal.isFinite() || !p.tangent.isFinite()
                || p.normal.lengthSquared() < 1e-8f || p.tangent.lengthSquared() < 1e-8f;
        if (bad) {
            SuperVisuals.LOGGER.warn("EFTrail bad head point dropped: n={} t={}", p.normal, p.tangent);
            pts.removeAt(n - 1);
            return;
        }
        if (n > 1) {
            var q = pts.get(n - 2);
            if (p.normal.dot(q.normal) < 0f || p.tangent.dot(q.tangent) < 0f) {
                SuperVisuals.LOGGER.warn("EFTrail orientation flip between points, mirror={}",
                        efTrailExecutor != null && efTrailExecutor.entityPatch.isMirrorMode());
            }
        }
    }

    @Override
    public void sampleFrame(float partialTicks) {
        if (efTrailExecutor != null && !started(partialTicks)) return;
        super.sampleFrame(partialTicks);
    }

    @Override
    public TrailSamplingMode samplingMode() {
        if (efTrailExecutor != null && getEFTrailConfig().isUse_trail_interpolation()) {
            return TrailSamplingMode.FixedRate;
        }
        return super.samplingMode();
    }

    /**
     * Compute the fading alpha based on the EF trail’s “remove” timer.
     */
    private float getFading(float partialTicks) {
        if (efTrailExecutor == null) return 1.0f;
        if (!this.shouldRemove) return 1.0f;

        float fading;
        if (TrailInfo.isValidTime(efTrailExecutor.trailInfo.fadeTime())) {
            fading = (float) (this.lifeTick - this.age) / (float) efTrailExecutor.trailInfo.trailLifetime();
        } else {
            fading = Math.clamp(((float) (this.lifeTick - this.age) + (1.0f - partialTicks))
                    / (float) efTrailExecutor.trailInfo.trailLifetime(), 0.0f, 1.0f);
        }
        return fading;
    }

    public EFTrailConfig getEFTrailConfig() {
        return trailConfig;
    }

    public void setEFTrailConfig(EFTrailConfig config) {
        this.trailConfig = config;
    }

}