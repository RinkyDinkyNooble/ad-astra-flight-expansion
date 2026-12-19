package com.rinkynooble.adastraflightexpansion;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.List;
import java.util.Optional;

/**
 * Sends clients the chestplate list the server is using, when they join and when the config file is read again, so
 * their HUD, tooltips and flight match the server. Forge's own sync isn't enough: it sends the file, once, at login,
 * and Forge can miss an edit to the file, so the server may still be using the list from before it.
 */
final class ConfigSync {
    private static final String PROTOCOL = "1";
    @SuppressWarnings("removal") // Its replacement is missing from early Forge 47 builds.
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AdAstraFlightExpansion.MODID, "main"), () -> PROTOCOL,
            // A client or server without this channel (no add-on, or 1.x) can still connect, as before 2.0.0.
            NetworkRegistry.acceptMissingOr(PROTOCOL), NetworkRegistry.acceptMissingOr(PROTOCOL));

    private record ChestplatesMessage(List<String> entries) {
        void encode(FriendlyByteBuf buffer) {
            buffer.writeCollection(this.entries, FriendlyByteBuf::writeUtf);
        }

        static ChestplatesMessage decode(FriendlyByteBuf buffer) {
            return new ChestplatesMessage(buffer.readList(FriendlyByteBuf::readUtf));
        }
    }

    private ConfigSync() {
    }

    static void register() {
        CHANNEL.registerMessage(0, ChestplatesMessage.class, ChestplatesMessage::encode, ChestplatesMessage::decode,
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        if (Config.SPEC.isLoaded()) {
                            // In memory only: a client's copy of a server's config has no file.
                            Config.CHESTPLATES.set(message.entries);
                        }
                    });
                    context.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    /** The config file was read again, on Forge's file watcher thread. Does nothing on a client of another server. */
    static void onReload() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            Chestplates.report();
            server.getPlayerList().getPlayers().forEach(ConfigSync::send);
        });
    }

    static void send(ServerPlayer player) {
        // The host of a single player or LAN world reads the same config object already.
        if (!player.server.isSingleplayerOwner(player.getGameProfile()) && CHANNEL.isRemotePresent(player.connection.connection)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ChestplatesMessage(List.copyOf(Config.chestplates())));
        }
    }
}
