package peak.reallypeak.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import peak.reallypeak.SuperVisuals;
import peak.reallypeak.registries.PeakParticleRegistry;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@EventBusSubscriber(modid = SuperVisuals.MODID, value = Dist.CLIENT)
public class RenderEngine {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerParticle(final RegisterParticleProvidersEvent event){
        event.registerSpecial(PeakParticleRegistry.VFX_PROXY.get(), new EmitterProxy.Provider());
    }


    public static void renderEvent(RenderFrameEvent renderFrameEvent) {

        RenderTasks.forEach((s, r) -> {
            r.run();
        });

    }


    public static void onShutDown(GameShuttingDownEvent event) {
        service.shutdown();
    }

    private static ConcurrentHashMap<Integer, Runnable> RenderTasks;

    public static void addRenderTask(Runnable runnable, long duration, TimeUnit timeUnit) {

        int id = nextId();

        RenderTasks.put(id, runnable);

        service.schedule(() -> {
            RenderTasks.remove(id);
        }, duration, timeUnit);

    }

    private static final ScheduledExecutorService service = Executors.newScheduledThreadPool(2);


    private static final AtomicInteger NEXT_ID = new AtomicInteger();

    public static int nextId() {
        return NEXT_ID.incrementAndGet();
    }


}
