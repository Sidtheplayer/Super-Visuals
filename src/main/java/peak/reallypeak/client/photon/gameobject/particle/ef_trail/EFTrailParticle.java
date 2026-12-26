package peak.reallypeak.client.photon.gameobject.particle.ef_trail;

import com.lowdragmc.photon.client.gameobject.emitter.IParticleEmitter;
import com.lowdragmc.photon.client.gameobject.particle.TrailSamplingMode;
import com.lowdragmc.photon.client.gameobject.particle.aratrail.AraTrailParticle;
import org.joml.Vector4f;

import peak.reallypeak.client.photon.fx.EFTrailExecutor;
import peak.reallypeak.client.photon.gameobject.emitter.ef_trail.EFTrailConfig;
import peak.reallypeak.mixin.AraTrailParticleAccessor;
import yesman.epicfight.api.client.animation.property.TrailInfo;

public class EFTrailParticle extends AraTrailParticle {
    public EFTrailExecutor efTrailExecutor;
    private boolean shouldRemove = false;
    private int age = 0;
    private int lifeTick;

    // Mixin accessor
    private final AraTrailParticleAccessor THIS = (AraTrailParticleAccessor) this;

    public EFTrailParticle(IParticleEmitter emitter, EFTrailConfig config) {
        super(emitter, config);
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
            if (samplingMode() == TrailSamplingMode.Tick) legacyTick(dt);
            else frameTick(dt);
        } finally {
            removalStep();   //remove trails, always runs so an exception above cannot leave a trail alive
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
            }
        } else if (runtime.physics.isEnable()) {
            THIS.I_physicsStep(timeStep);
        }
        THIS.I_updatePointsLifecycle(timeStep);
    }


    private void frameTick(float dt) {
        if (efTrailExecutor != null && !started(1.0f)) {
            if (getOnUpdate() != null) getOnUpdate().run();
            updateDynamicData(1.0f);
            THIS.I_updatePointsLifecycle(dt / 20f);
            return;
        }
        super.updateTick(dt);
    }

    private void removalStep() {
        if (efTrailExecutor != null) {
            if (shouldRemove) {
                if (age >= lifeTick) {
                    if (!isRemoved()) setRemoved(true);
                    clear();
                }
            } else if (!efTrailExecutor.canContinue()) {
                shouldRemove = true;
                lifeTick = age + efTrailExecutor.trailInfo.trailLifetime();
                if (TrailInfo.isValidTime(efTrailExecutor.trailInfo.fadeTime())) setRemoved(true);
            }
            ++age;
        }
    }

    @Override
    public void sampleFrame(float partialTicks) {
        if (efTrailExecutor != null && !started(partialTicks)) return;
        super.sampleFrame(partialTicks);
    }

    /**
     * Compute the fading alpha based on the EF trail’s “remove” timer.
     */
    private float getFading(float partialTicks) {
        if (efTrailExecutor == null) return 1.0f;
        if (!this.shouldRemove) return 1.0f;

        float fading;
        if (TrailInfo.isValidTime(efTrailExecutor.trailInfo.fadeTime())) {
            fading = (float)(this.lifeTick - this.age) / (float)efTrailExecutor.trailInfo.trailLifetime();
        } else {
            fading = Math.clamp(((float)(this.lifeTick - this.age) + (1.0f - partialTicks))
                    / (float)efTrailExecutor.trailInfo.trailLifetime(), 0.0f, 1.0f);
        }
        return fading;
    }
}