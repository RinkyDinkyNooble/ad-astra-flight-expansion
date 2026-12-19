package com.rinkynooble.adastraflightexpansion;

import com.rinkynooble.adastraflightexpansion.client.SuitDisplay;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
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
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onConfigReload);
        ConfigSync.register();
        MinecraftForge.EVENT_BUS.addGenericListener(ItemStack.class, SuitTanks::attach);
        MinecraftForge.EVENT_BUS.addListener(this::onServerStarted);
        MinecraftForge.EVENT_BUS.addListener(this::onLogin);
        if (FMLEnvironment.dist.isClient()) {
            SuitDisplay.register();
        }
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

    private void onServerStarted(ServerStartedEvent event) {
        Chestplates.report();
    }

    private void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ConfigSync.send(player);
        }
    }

    private void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == Config.SPEC) {
            ConfigSync.onReload();
        }
    }
}
