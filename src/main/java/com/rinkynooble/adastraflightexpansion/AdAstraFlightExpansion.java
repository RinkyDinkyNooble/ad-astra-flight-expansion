package com.rinkynooble.adastraflightexpansion;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(AdAstraFlightExpansion.MODID)
public class AdAstraFlightExpansion {
    public static final String MODID = "adastraflightexpansion";
    private static final Logger LOGGER = LogManager.getLogger("Ad Astra Flight Expansion");

    // The older calls, deprecated in late Forge 47 builds, keep the mod working on every Forge 47 build.
    @SuppressWarnings("removal")
    public AdAstraFlightExpansion() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::onCommonSetup);
        if (ModList.get().isLoaded("parcool")) {
            try {
                ParCoolCompat.register();
            } catch (LinkageError e) {
                // A ParCool version without this event: nothing else depends on it.
                LOGGER.warn("ParCool found, but its action event couldn't be used ({}). Its dive may flicker on while gliding.", e.toString());
            }
        }
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        // Items are registered by now; look up Ad Astra's jet suit once.
        event.enqueueWork(JetFlight::init);
    }
}
