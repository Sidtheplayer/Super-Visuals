package peak.reallypeak;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.slf4j.Logger;
import peak.reallypeak.client.RenderEngine;
import peak.reallypeak.client.compat_events.WomCompatEvent;
import peak.reallypeak.registries.PeakParticleRegistry;
import reascer.wom.main.WeaponsOfMinecraft;
import yesman.epicfight.compat.ICompatModule;
import yesman.epicfight.main.EpicFightSharedConstants;

import java.nio.file.Path;
import java.util.Optional;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(SuperVisuals.MODID)
public class SuperVisuals {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "super_visuals";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }


    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public SuperVisuals(IEventBus modEventBus, ModContainer modContainer) {
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        PeakParticleRegistry.PARTICLES.register(modEventBus);

        modEventBus.addListener(this::addPackFindersEvent);

        if(ModList.get().isLoaded(WeaponsOfMinecraft.MODID) && EpicFightSharedConstants.isPhysicalClient()){
            ICompatModule.loadCompatModule(modEventBus, WomCompatEvent.class);
        }

        // Register ourselves for server and other game events we are interested in.
        // Note that this is necessary if and only if we want *this* class (SuperVisuals) to respond directly to events.
        // Do not add this line if there are no @SubscribeEvent-annotated functions in this class, like onServerStarting() below.
        //NeoForge.EVENT_BUS.register(this);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        // Some common setup code
//        LOGGER.info("HELLO FROM COMMON SETUP");
//
//        if (Config.logDirtBlock) LOGGER.info("DIRT BLOCK >> {}", BuiltInRegistries.BLOCK.getKey(Blocks.DIRT));
//
//        LOGGER.info(Config.magicNumberIntroduction + Config.magicNumber);
//
//        Config.items.forEach((item) -> LOGGER.info("ITEM >> {}", item.toString()));
    }


   //big thanks yonchi
    public void addPackFindersEvent(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.CLIENT_RESOURCES) {
            Path resourcePath = ModList.get().getModFileById(MODID).getFile().findResource("packs/wom_trail_compat");

            PackLocationInfo packLocation = new PackLocationInfo("wom_trail_compat", Component.translatable("pack.wom_trail_compat.title"), PackSource.BUILT_IN, Optional.empty());
            addPack(event, resourcePath, packLocation);


        }
    }

    private void addPack(AddPackFindersEvent event, Path packResourcePath, PackLocationInfo packLocationInfo) {
        Pack.ResourcesSupplier resourcesSupplier = new PathPackResources.PathResourcesSupplier(packResourcePath);
        Pack pack = Pack.readMetaAndCreate(packLocationInfo, resourcesSupplier, PackType.CLIENT_RESOURCES, new PackSelectionConfig(false, Pack.Position.TOP, false));

        if (pack != null) {
            event.addRepositorySource(source -> source.accept(pack));
        }
    }






}
