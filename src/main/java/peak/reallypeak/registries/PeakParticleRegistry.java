package peak.reallypeak.registries;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import peak.reallypeak.SuperVisuals;

public class PeakParticleRegistry {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, SuperVisuals.MODID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> VFX_PROXY =
            PARTICLES.register("trail_proxy", () -> new SimpleParticleType(true));

}
