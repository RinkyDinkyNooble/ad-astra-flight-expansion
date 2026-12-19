package com.rinkynooble.adastraflightexpansion.verify;

import com.rinkynooble.adastraflightexpansion.AdAstraFlightExpansion;
import com.rinkynooble.adastraflightexpansion.Config;
import com.rinkynooble.adastraflightexpansion.SuitTanks;
import earth.terrarium.adastra.common.registry.ModFluids;
import earth.terrarium.botarium.common.fluid.base.FluidContainer;
import earth.terrarium.botarium.common.fluid.base.FluidHolder;
import earth.terrarium.botarium.common.item.ItemStackHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Dev-only, {@code gradlew runServer -Plive} with {@code gradlew runClient -Plive}: a real client on a real dedicated
 * server plays through the oxygen and energy features. This side sets things up, measures, and tells the client what to
 * press ({@link LiveClient}) with chat lines. Results: {@code run/server/live-results.txt}, and the client's own in
 * {@code run/live-client/live-results.txt}. Never shipped.
 */
@Mod.EventBusSubscriber(modid = AdAstraFlightExpansion.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LiveServer {
    static final boolean ON = Boolean.getBoolean(AdAstraFlightExpansion.MODID + ".live");
    static final String PREFIX = "AAFE ";
    private static final Logger LOGGER = LogManager.getLogger("Ad Astra Flight Expansion live");
    private static final int STEP_LIMIT = 1200;
    private static final int JOIN_LIMIT = 6000;

    private record Step(int ticks, BooleanSupplier until, Runnable then) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static final List<String> LINES = new ArrayList<>();
    private static MinecraftServer server;
    private static int waited;
    private static int failed;
    private static int mark;
    private static int mark2;
    private static float health;

    private LiveServer() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!ON) {
            return;
        }
        server = event.getServer();
        Config.CHESTPLATES.set(List.of("minecraft:iron_chestplate oxygen=3000 energy=1000000"));
        Config.SPEC.save();
        GameRules rules = server.getGameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        rules.getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
        rules.getRule(GameRules.RULE_KEEPINVENTORY).set(false, server);
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        server.overworld().setDayTime(6000);
        script();
        LOGGER.info("Live test: waiting for the client.");
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (!ON || event.phase != TickEvent.Phase.END || STEPS.isEmpty()) {
            return;
        }
        Step step = STEPS.peek();
        waited++;
        try {
            boolean ready = step.until == null ? waited >= step.ticks : step.until.getAsBoolean();
            if (!ready && waited < (step.ticks == 0 ? STEP_LIMIT : step.ticks + JOIN_LIMIT)) {
                return;
            }
            if (!ready) {
                throw new IllegalStateException("timed out waiting (step " + STEPS.size() + " from the end)");
            }
            STEPS.poll();
            waited = 0;
            step.then.run();
        } catch (Throwable t) {
            check("ran without an exception: " + t, false);
            LOGGER.error("Live test crashed", t);
            STEPS.clear();
            finish();
        }
    }

    private static void script() {
        BlockPos spawn = server.overworld().getSharedSpawnPos();
        // Joined.
        STEPS.add(new Step(1, () -> player() != null, () -> { }));
        after(60, () -> {
            ServerPlayer player = player();
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.setHealth(20);
            stand(server.overworld(), spawn.atY(120));
            player.teleportTo(server.overworld(), spawn.getX() + 0.5, 121, spawn.getZ() + 0.5, 0, -10);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            set(2000, 600_000);
        });
        after(40, () -> expect("joined"));
        after(5, () -> tell("tooltip"));

        // The Moon.
        after(5, () -> {
            ServerLevel moon = server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation("ad_astra", "moon")));
            stand(moon, spawn.atY(200));
            player().teleportTo(moon, spawn.getX() + 0.5, 201, spawn.getZ() + 0.5, 0, -10);
        });
        after(100, () -> {
            mark = SuitTanks.oxygen(chest());
            health = player().getHealth();
        });
        after(240, () -> {
            int used = mark - SuitTanks.oxygen(chest());
            check("the Moon: 20 mB in 240 ticks (used " + used + ")", used == 20);
            check("the Moon: no damage (health " + player().getHealth() + ")", player().getHealth() == health);
            tell("shot moon");
        });
        after(10, () -> set(0, 600_000));
        after(70, () -> {
            check("the Moon, empty tank: suffocates (health " + player().getHealth() + " from " + health + ")", player().getHealth() < health);
            tell("shot moon-empty");
        });
        after(5, () -> {
            player().setHealth(20);
            ItemStackHolder holder = new ItemStackHolder(new ItemStack(FlightChecks.item("ad_astra:large_gas_tank")));
            FluidContainer container = FluidContainer.of(holder);
            container.insertFluid(FluidHolder.ofMillibuckets(ModFluids.OXYGEN.get(), container.getTankCapacity(0)), false);
            player().getInventory().selected = 0;
            player().getInventory().setItem(0, holder.getStack());
            tell("slot 0");
        });
        after(10, () -> tell("keys use"));
        after(40, () -> {
            tell("keys");
            check("using a gas tank fills the worn chestplate (" + SuitTanks.oxygen(chest()) + " mB)", SuitTanks.oxygen(chest()) > 500);
            player().setHealth(20);
            health = 20;
        });
        after(80, () -> {
            check("and the player breathes again (health " + player().getHealth() + ")", player().getHealth() == health);
            expect("after the gas tank");
        });

        // Flight in the overworld.
        after(5, () -> {
            player().getInventory().setItem(0, ItemStack.EMPTY);
            player().teleportTo(server.overworld(), spawn.getX() + 0.5, 121, spawn.getZ() + 0.5, 0, -25);
        });
        after(60, () -> {
            mark = SuitTanks.energy(chest());
            mark2 = player().blockPosition().getY();
            tell("keys jump");
        });
        after(100, () -> {
            int used = mark - SuitTanks.energy(chest());
            check("hovering: up " + (player().blockPosition().getY() - mark2) + " blocks, " + used + " FE in 100 ticks",
                    player().blockPosition().getY() > mark2 + 5 && used > 4000 && used <= 5000 && used % 50 == 0);
            mark = SuitTanks.energy(chest());
            tell("keys jump sprint");
        });
        after(60, () -> {
            check("full flight: gliding, " + (mark - SuitTanks.energy(chest())) + " FE in 60 ticks", player().isFallFlying()
                    && mark - SuitTanks.energy(chest()) > 5000);
            tell("shot flying");
        });
        after(100, () -> {
            check("260 ticks in the air without a flying kick or durability lost (damage " + chest().getDamageValue() + ")",
                    player() != null && chest().getDamageValue() == 0);
            set(500, 800);
        });
        after(30, () -> {
            check("at 0 FE flight stops (left " + SuitTanks.energy(chest()) + ", gliding " + player().isFallFlying() + ")",
                    SuitTanks.energy(chest()) == 0 && !player().isFallFlying());
            mark = player().blockPosition().getY();
            tell("shot no-energy");
        });
        after(15, () -> {
            check("and the player falls (" + (player().blockPosition().getY() - mark) + " blocks)", player().blockPosition().getY() < mark);
            check("no durability used instead", chest().getDamageValue() == 0);
            tell("keys");
            // A pool, for the chestplate alone.
            BlockPos pool = spawn.offset(0, 60, 40);
            for (BlockPos pos : BlockPos.betweenClosed(pool.offset(-3, -1, -3), pool.offset(3, 5, 3))) {
                boolean wall = Math.abs(pos.getX() - pool.getX()) == 3 || Math.abs(pos.getZ() - pool.getZ()) == 3 || pos.getY() == pool.getY() - 1;
                server.overworld().setBlock(pos, (wall ? Blocks.GLASS : Blocks.WATER).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            player().fallDistance = 0;
            player().setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player().setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            player().setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            player().teleportTo(server.overworld(), pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5, 0, 0);
            player().setHealth(20);
            player().setAirSupply(100);
        });
        after(20, () -> mark = SuitTanks.oxygen(chest()));
        after(240, () -> {
            check("underwater in the chestplate alone: air " + player().getAirSupply() + ", " + (mark - SuitTanks.oxygen(chest())) + " mB in 240 ticks",
                    player().getAirSupply() > 200 && mark - SuitTanks.oxygen(chest()) == 20 && player().getHealth() == 20);
            tell("shot underwater");
        });
        after(5, () -> {
            set(0, 0);
            player().setAirSupply(30);
        });
        after(80, () -> {
            check("empty tank underwater: drowns (health " + player().getHealth() + ")", player().getHealth() < 20);
            player().setHealth(20);
            player().teleportTo(server.overworld(), spawn.getX() + 0.5, 121, spawn.getZ() + 0.5, 0, 0);
            set(1234, 56_789);
        });

        // Relog.
        after(20, () -> {
            expect("before relogging");
            tell("relog");
        });
        STEPS.add(new Step(0, () -> player() == null, () -> { }));
        STEPS.add(new Step(0, () -> player() != null, () -> { }));
        after(60, () -> {
            check("kept through relogging (" + SuitTanks.oxygen(chest()) + " mB, " + SuitTanks.energy(chest()) + " FE)",
                    SuitTanks.oxygen(chest()) == 1234 && SuitTanks.energy(chest()) == 56_789);
            expect("after relogging");
        });

        // The config file edited while the player is online.
        after(5, () -> {
            Path file = configFile().toPath();
            try {
                Files.writeString(file, Files.readString(file).replace("oxygen=3000 energy=1000000", "oxygen=5000 energy=2000000"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        // Forge's file watcher misses a save that Windows reports as more than one change, so save again until it sees one.
        STEPS.add(new Step(0, () -> {
            if (waited % 40 == 0) {
                try (java.io.FileWriter writer = new java.io.FileWriter(configFile(), true)) {
                    writer.write("\n");
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }
            return SuitTanks.oxygenCapacity(chest()) == 5000;
        }, () -> LOGGER.info("Live test: the server saw the edit.")));
        after(20, () -> expect("after the config file was edited"));

        // Death: the chestplate drops with what it holds.
        after(5, () -> {
            server.overworld().getEntitiesOfClass(ItemEntity.class, around(), e -> true).forEach(ItemEntity::discard);
            player().kill();
        });
        after(10, () -> {
            List<ItemEntity> drops = server.overworld().getEntitiesOfClass(ItemEntity.class, around(), e -> e.getItem().is(Items.IRON_CHESTPLATE));
            check("kept through death (dropped " + drops.size() + ")", drops.size() == 1
                    && SuitTanks.oxygen(drops.get(0).getItem()) == 1234 && SuitTanks.energy(drops.get(0).getItem()) == 56_789);
            tell("respawn");
        });
        after(40, () -> tell("quit"));
        after(40, LiveServer::finish);
    }

    private static File configFile() {
        return server.getWorldPath(new LevelResource("serverconfig")).resolve(AdAstraFlightExpansion.MODID + "-server.toml").toFile();
    }

    private static void finish() {
        String summary = failed == 0 ? "ALL PASSED" : "FAILED: " + failed;
        LINES.add(summary);
        LOGGER.info(summary);
        try {
            Files.write(new File(server.getServerDirectory(), "live-results.txt").toPath(), LINES, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("Couldn't write live-results.txt", e);
        }
        Config.CHESTPLATES.set(Config.CHESTPLATES.getDefault());
        Config.SPEC.save();
        server.halt(false);
    }

    private static void after(int ticks, Runnable then) {
        STEPS.add(new Step(ticks, null, then));
    }

    private static ServerPlayer player() {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        return players.isEmpty() ? null : players.get(0);
    }

    private static ItemStack chest() {
        return player().getItemBySlot(EquipmentSlot.CHEST);
    }

    private static AABB around() {
        BlockPos spawn = server.overworld().getSharedSpawnPos();
        return new AABB(spawn.atY(120)).inflate(40);
    }

    private static void stand(ServerLevel level, BlockPos center) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, 0, -2), center.offset(2, 0, 2))) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static void set(int oxygen, int energy) {
        IFluidHandlerItem tank = chest().getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(IllegalStateException::new);
        tank.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
        if (oxygen > 0) {
            tank.fill(new FluidStack(ModFluids.OXYGEN.get(), oxygen), FluidAction.EXECUTE);
        }
        IEnergyStorage battery = chest().getCapability(ForgeCapabilities.ENERGY).orElseThrow(IllegalStateException::new);
        while (battery.extractEnergy(Integer.MAX_VALUE, false) > 0) {
        }
        while (battery.getEnergyStored() < energy) {
            battery.receiveEnergy(energy - battery.getEnergyStored(), false);
        }
    }

    /** The client checks that it sees the same amounts and capacities. */
    private static void expect(String when) {
        tell("expect " + SuitTanks.oxygen(chest()) + " " + SuitTanks.oxygenCapacity(chest()) + " " + SuitTanks.energy(chest()) + " "
                + SuitTanks.energyCapacity(chest()) + " " + when);
    }

    private static void tell(String command) {
        player().sendSystemMessage(Component.literal(PREFIX + command));
    }

    private static void check(String what, boolean ok) {
        failed += ok ? 0 : 1;
        String line = (ok ? "PASS " : "FAIL ") + what;
        LINES.add(line);
        LOGGER.info(line);
    }
}
