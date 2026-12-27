package peak.reallypeak.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import peak.reallypeak.SuperVisuals;
import peak.reallypeak.registries.PeakParticleRegistry;

import java.lang.reflect.Method;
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



        @SubscribeEvent
        public static void renderEvent(RenderFrameEvent.Pre renderFrameEvent) {

            RenderTasks.forEach((s, r) -> {
                r.run();
            });

        }

        @SubscribeEvent
        public static void onShutDown(GameShuttingDownEvent event) {
            RenderTasks.clear();
            service.shutdownNow();
        }





    private static final ConcurrentHashMap<Integer, Runnable> RenderTasks = new ConcurrentHashMap<>();


    private static final ScheduledExecutorService service = Executors.newScheduledThreadPool(2);


    public static void addRenderTask(Runnable runnable, long duration, TimeUnit timeUnit) {

        int id = nextId();

        RenderTasks.put(id, runnable);

        service.schedule(() -> {
            RenderTasks.remove(id);
        }, duration, timeUnit);

    }



    private static final AtomicInteger NEXT_ID = new AtomicInteger();

    public static int nextId() {
        return NEXT_ID.incrementAndGet();
    }


}
