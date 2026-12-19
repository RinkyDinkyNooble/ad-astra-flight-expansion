package com.rinkynooble.adastraflightexpansion.verify;

import com.rinkynooble.adastraflightexpansion.AdAstraFlightExpansion;
import com.rinkynooble.adastraflightexpansion.SuitTanks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Dev-only, the client half of {@link LiveServer}: does what its chat lines say. Results: {@code live-results.txt}. */
@Mod.EventBusSubscriber(modid = AdAstraFlightExpansion.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LiveClient {
    private static final Logger LOGGER = LogManager.getLogger("Ad Astra Flight Expansion live");
    private static final String ADDRESS = "localhost:25565";
    private static final List<String> LINES = new ArrayList<>();
    private static List<String> keys = List.of();
    private static String shot;
    private static int connectIn = 20;
    private static boolean joined;

    private LiveClient() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (!LiveServer.ON || event.phase != TickEvent.Phase.START) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.mouseHandler.releaseMouse(); // Leaves the mouse to whoever is at the computer.
        if (joined && minecraft.screen instanceof DisconnectedScreen) {
            finish(); // The server ended early.
            return;
        }
        if ((minecraft.screen instanceof TitleScreen || minecraft.screen instanceof DisconnectedScreen) && connectIn-- == 0) {
            connectIn = 100;
            ConnectScreen.startConnecting(minecraft.screen, minecraft, ServerAddress.parseString(ADDRESS), new ServerData("live", ADDRESS, false), false);
        }
        if (minecraft.player != null) {
            joined = true;
            Options options = minecraft.options;
            options.keyJump.setDown(keys.contains("jump"));
            options.keySprint.setDown(keys.contains("sprint"));
            options.keyUse.setDown(keys.contains("use"));
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (shot != null && event.phase == TickEvent.Phase.END) {
            Minecraft minecraft = Minecraft.getInstance();
            Screenshot.grab(minecraft.gameDirectory, shot + ".png", minecraft.getMainRenderTarget(), message -> { });
            shot = null;
        }
    }

    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent.System event) {
        String text = event.getMessage().getString();
        if (!LiveServer.ON || !text.startsWith(LiveServer.PREFIX)) {
            return;
        }
        event.setCanceled(true);
        Minecraft minecraft = Minecraft.getInstance();
        String[] command = text.substring(LiveServer.PREFIX.length()).split(" ", 6);
        LOGGER.info("Live test: {}", text);
        switch (command[0]) {
            case "keys" -> keys = List.of(command);
            case "slot" -> minecraft.player.getInventory().selected = Integer.parseInt(command[1]);
            case "shot" -> shot = command[1];
            case "expect" -> {
                ItemStack chest = minecraft.player.getItemBySlot(EquipmentSlot.CHEST);
                String seen = SuitTanks.oxygen(chest) + " " + SuitTanks.oxygenCapacity(chest) + " " + SuitTanks.energy(chest) + " " + SuitTanks.energyCapacity(chest);
                String wanted = command[1] + " " + command[2] + " " + command[3] + " " + command[4];
                check("client and server agree " + command[5] + " (" + seen + ")", seen.equals(wanted));
            }
            case "tooltip" -> {
                List<String> lines = minecraft.player.getItemBySlot(EquipmentSlot.CHEST).getTooltipLines(minecraft.player, TooltipFlag.NORMAL)
                        .stream().map(Component::getString).collect(Collectors.toList());
                check("tooltip: " + lines, lines.size() > 4 && lines.get(1).matches("2K .*/ 3K .*Oxygen")
                        && lines.get(2).matches("600K .*/ 1M .*") && lines.get(3).contains("1K"));
            }
            case "relog" -> minecraft.tell(() -> {
                connectIn = 20;
                minecraft.level.disconnect();
                minecraft.clearLevel();
                minecraft.setScreen(new TitleScreen());
            });
            case "respawn" -> minecraft.player.respawn();
            case "quit" -> minecraft.tell(LiveClient::finish);
            default -> check("unknown command " + text, false);
        }
    }

    private static void finish() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isRunning()) {
            return;
        }
        // 5 comparisons with the server and the tooltip.
        check("every client check ran (" + LINES.size() + " of 6)", LINES.size() == 6);
        LINES.add(LINES.stream().noneMatch(line -> line.startsWith("FAIL")) ? "ALL PASSED" : "FAILED");
        try {
            Files.write(new File(minecraft.gameDirectory, "live-results.txt").toPath(), LINES, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("Couldn't write live-results.txt", e);
        }
        minecraft.stop();
    }

    private static void check(String what, boolean ok) {
        String line = (ok ? "PASS " : "FAIL ") + what;
        LINES.add(line);
        LOGGER.info(line);
    }
}
