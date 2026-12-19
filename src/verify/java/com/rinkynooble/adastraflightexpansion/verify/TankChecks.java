package com.rinkynooble.adastraflightexpansion.verify;

import com.rinkynooble.adastraflightexpansion.Chestplates;
import com.rinkynooble.adastraflightexpansion.Config;
import com.rinkynooble.adastraflightexpansion.SuitTanks;
import earth.terrarium.adastra.api.systems.OxygenApi;
import earth.terrarium.adastra.common.blockentities.machines.EnergizerBlockEntity;
import earth.terrarium.adastra.common.blockentities.machines.OxygenLoaderBlockEntity;
import earth.terrarium.adastra.common.items.armor.JetSuitItem;
import earth.terrarium.adastra.common.items.armor.SpaceSuitItem;
import earth.terrarium.adastra.common.registry.ModFluids;
import earth.terrarium.botarium.common.fluid.base.FluidContainer;
import earth.terrarium.botarium.common.fluid.base.FluidHolder;
import earth.terrarium.botarium.common.item.ItemStackHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.List;

import static com.rinkynooble.adastraflightexpansion.verify.FlightChecks.check;
import static com.rinkynooble.adastraflightexpansion.verify.FlightChecks.item;
import static com.rinkynooble.adastraflightexpansion.verify.FlightChecks.keys;
import static com.rinkynooble.adastraflightexpansion.verify.FlightChecks.rig;
import static com.rinkynooble.adastraflightexpansion.verify.FlightChecks.section;

/** Dev-only: the oxygen tanks and energy of chestplates listed in the config. Run by {@link FlightChecks}. */
final class TankChecks {
    private static final Item[] IRON = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
    private static final Item[] BARE = {Items.AIR, Items.GOLDEN_CHESTPLATE, Items.AIR, Items.AIR};

    private TankChecks() {
    }

    static void run(ServerLevel overworld) throws Exception {
        List<? extends String> configured = Config.CHESTPLATES.get();
        try {
            config();
            list("minecraft:iron_chestplate oxygen=3000 energy=10000 hover=50 full=100", "minecraft:golden_chestplate oxygen=500");
            filling(overworld);
            list("minecraft:iron_chestplate oxygen=3000 energy=10000", "minecraft:golden_chestplate oxygen=500");
            breathing(overworld);
            flying(overworld);
            keeping();
            ownSuits(overworld);
        } finally {
            Config.CHESTPLATES.set(configured);
        }
    }

    private static void config() {
        section("Config: the chestplate list");
        ItemStack early = new ItemStack(Items.IRON_CHESTPLATE);
        check("empty by default", Config.CHESTPLATES.getDefault().isEmpty());
        list();
        check("not listed: no tank, no battery", tank(early) == null && battery(early) == null);
        early.getCapability(ForgeCapabilities.ENERGY);
        list("minecraft:iron_chestplate, oxygen=3000, energy=10000", "minecraft:diamond_chestplate energy=5 hover=1 full=2",
                "minecraft:golden_chestplate oxygen=12x", "minecraft:chainmail_chestplate oxygen=-5", "nothere:chestplate oxygen=5",
                "minecraft:iron_helmet oxygen=5", "minecraft:leather_chestplate air=5", "minecraft:iron_chestplate oxygen=1", "", "Not An Id oxygen=1");
        Chestplates.Spec iron = Chestplates.get(Items.IRON_CHESTPLATE);
        check("entry with commas, hover and full left out: " + iron, new Chestplates.Spec(3000, 10000, 50, 100).equals(iron));
        Chestplates.Spec diamond = Chestplates.get(Items.DIAMOND_CHESTPLATE);
        check("entry with spaces, oxygen left out: " + diamond, new Chestplates.Spec(0, 5, 1, 2).equals(diamond));
        check("wrong entries are skipped", Chestplates.get(Items.GOLDEN_CHESTPLATE) == null && Chestplates.get(Items.CHAINMAIL_CHESTPLATE) == null
                && Chestplates.get(Items.IRON_HELMET) == null && Chestplates.get(Items.LEATHER_CHESTPLATE) == null && Chestplates.get(Items.AIR) == null);
        check("a stack made before the list changed has its tank and battery now", tank(early) != null && battery(early) != null
                && tank(early).getTankCapacity(0) == 3000 && battery(early).getMaxEnergyStored() == 10000);
        check("it starts empty, with no data written", SuitTanks.oxygen(early) == 0 && SuitTanks.energy(early) == 0 && !early.getOrCreateTag().contains("adastraflightexpansion"));
        check("no tank for a chestplate with only energy", tank(new ItemStack(Items.DIAMOND_CHESTPLATE)) == null);
    }

    private static void filling(ServerLevel level) {
        section("Filling: oxygen loader, gas tank, energizer, any Forge machine");
        BlockPos pos = level.getSharedSpawnPos().atY(150);
        level.setBlock(pos, block("ad_astra:oxygen_loader").defaultBlockState(), Block.UPDATE_ALL);
        OxygenLoaderBlockEntity loader = (OxygenLoaderBlockEntity) level.getBlockEntity(pos);
        loader.getFluidContainer().internalInsert(FluidHolder.ofMillibuckets(oxygen(), 2000), false);
        loader.setItem(3, new ItemStack(Items.IRON_CHESTPLATE));
        loader.updateSlots();
        ItemStack loaded = loader.getItem(4);
        check("the oxygen loader filled it with its 2000 mB (" + SuitTanks.oxygen(loaded) + ")", loaded.is(Items.IRON_CHESTPLATE) && SuitTanks.oxygen(loaded) == 2000);
        check("and used its own oxygen up", loader.getFluidContainer().getFluids().get(1).isEmpty());
        loader.clearContent();
        loader.setItem(1, loaded.copy());
        loader.updateSlots();
        check("the loader can empty it too (2000 mB back)", loader.getFluidContainer().getFluids().get(0).getFluidAmount() == 2000
                && SuitTanks.oxygen(loader.getItem(2)) == 0);
        loader.clearContent();
        level.removeBlock(pos, false);

        ServerPlayer player = rig(level, IRON);
        ItemStack gasTank = gasTank("ad_astra:large_gas_tank", oxygen());
        long inTank = amount(gasTank);
        use(player, gasTank, 5);
        int got = oxygen(player);
        check("a gas tank filled the worn chestplate (" + got + " mB in 5 ticks)", got > 0 && amount(gasTank) == inTank - got);
        use(player, gasTank, 400);
        check("and stopped when it was full (" + oxygen(player) + ")", oxygen(player) == Math.min(3000, inTank));
        ServerPlayer wet = rig(level, IRON);
        use(wet, gasTank("ad_astra:gas_tank", Fluids.WATER), 5);
        check("a gas tank of water doesn't go in", oxygen(wet) == 0);

        ItemStack stack = new ItemStack(Items.IRON_CHESTPLATE);
        IFluidHandlerItem tank = tank(stack);
        check("only oxygen goes in", tank.fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE) == 0
                && tank.fill(new FluidStack(fluid("ad_astra:hydrogen"), 100), FluidAction.EXECUTE) == 0 && SuitTanks.oxygen(stack) == 0);
        check("trying doesn't fill", tank.fill(new FluidStack(oxygen(), 100), FluidAction.SIMULATE) == 100 && SuitTanks.oxygen(stack) == 0);
        check("no more than the tank holds", tank.fill(new FluidStack(oxygen(), 5000), FluidAction.EXECUTE) == 3000 && SuitTanks.oxygen(stack) == 3000
                && tank.fill(new FluidStack(oxygen(), 1), FluidAction.EXECUTE) == 0);
        check("what comes out is what went in", tank.drain(5000, FluidAction.EXECUTE).getAmount() == 3000 && SuitTanks.oxygen(stack) == 0
                && tank.drain(1, FluidAction.EXECUTE).isEmpty());

        level.setBlock(pos, block("ad_astra:energizer").defaultBlockState(), Block.UPDATE_ALL);
        EnergizerBlockEntity energizer = (EnergizerBlockEntity) level.getBlockEntity(pos);
        energizer.getEnergyStorage().setEnergy(100_000);
        energizer.setItem(0, stack);
        int perTick = (int) Math.min(1000, energizer.getEnergyStorage().maxExtract());
        for (int t = 0; t < 4; t++) {
            energizer.distributeToChargeSlot(level, pos);
        }
        check("the energizer charged it at its own " + perTick + " FE a tick (" + SuitTanks.energy(energizer.getItem(0)) + " in 4)",
                SuitTanks.energy(energizer.getItem(0)) == 4 * perTick);
        for (int t = 0; t < 20; t++) {
            energizer.distributeToChargeSlot(level, pos);
        }
        check("up to its 10000 FE, and the energizer lost only that", SuitTanks.energy(energizer.getItem(0)) == 10000
                && energizer.getEnergyStorage().getStoredEnergy() == 90_000);
        energizer.clearContent();
        level.removeBlock(pos, false);

        IEnergyStorage battery = battery(new ItemStack(Items.IRON_CHESTPLATE));
        check("any Forge Energy charger: 1000 FE a tick at most", battery.canReceive() && battery.receiveEnergy(Integer.MAX_VALUE, true) == 1000
                && battery.getEnergyStored() == 0 && battery.receiveEnergy(400, false) == 400 && battery.getEnergyStored() == 400);
    }

    private static void breathing(ServerLevel overworld) {
        ServerLevel moon = overworld.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation("ad_astra", "moon")));

        section("Oxygen on an airless planet (the Moon)");
        ServerPlayer tagged = rig(moon, IRON);
        ServerPlayer suit = rig(moon, suit("space_helmet"), suit("space_suit"), suit("space_pants"), suit("space_boots"));
        check("no air here", !OxygenApi.API.hasOxygen(tagged));
        setOxygen(tagged, 100);
        fillSuit(suit, 100);
        boolean same = true;
        for (int t = 1; t <= 1300; t++) {
            tagged.tickCount = suit.tickCount = t;
            tagged.getInventory().tick();
            suit.getInventory().tick();
            same &= SpaceSuitItem.getOxygenAmount(tagged) == SpaceSuitItem.getOxygenAmount(suit)
                    && SpaceSuitItem.hasOxygen(tagged) == SpaceSuitItem.hasOxygen(suit);
            if (t == 240) {
                check("20 mB in 240 ticks (left " + oxygen(tagged) + " of 100)", oxygen(tagged) == 80);
                check("breathing: no suffocation", !suffocates(moon, tagged));
            }
        }
        check("the same amount as Ad Astra's space suit, every tick for 1300 ticks (left " + oxygen(tagged) + ")", same);
        check("the tank ran out, and the player suffocates like one in the space suit", suffocates(moon, tagged) && suffocates(moon, suit));
        setOxygen(tagged, 100);
        check("filled again: breathes again", !suffocates(moon, tagged));
        tagged.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        check("without the full set: suffocates", suffocates(moon, tagged));
        ServerPlayer untagged = rig(moon, IRON[0], Items.GOLDEN_CHESTPLATE, IRON[2], IRON[3]);
        setOxygen(untagged, 100);
        check("a listed chestplate that isn't in space_suit_items, with the rest of a set that is: suffocates", suffocates(moon, untagged));

        for (GameType mode : new GameType[]{GameType.CREATIVE, GameType.SPECTATOR}) {
            ServerPlayer free = rig(moon, IRON);
            free.setGameMode(mode);
            setOxygen(free, 100);
            ticks(free, 120);
            check("none used in " + mode.getName(), oxygen(free) == 100);
        }
        ServerPlayer home = rig(overworld, IRON);
        setOxygen(home, 100);
        ticks(home, 120);
        check("none used where there is air", oxygen(home) == 100);

        section("Oxygen underwater");
        ServerPlayer diver = rig(overworld, BARE);
        ServerPlayer suitDiver = rig(overworld, Items.AIR, suit("space_suit"), Items.AIR, Items.AIR);
        underwater(overworld, diver);
        underwater(overworld, suitDiver);
        setOxygen(diver, 100);
        fillSuit(suitDiver, 100);
        diver.setAirSupply(100);
        suitDiver.setAirSupply(100);
        diver.tickCount = suitDiver.tickCount = 12;
        diver.getInventory().tick();
        suitDiver.getInventory().tick();
        check("the chestplate alone: 1 mB for 40 air (left " + oxygen(diver) + " mB, air " + diver.getAirSupply() + ")",
                oxygen(diver) == 99 && diver.getAirSupply() == 140);
        check("the same as Ad Astra's space suit", suitDiver.getAirSupply() == diver.getAirSupply() && SpaceSuitItem.getOxygenAmount(suitDiver) == 99);
        ticks(diver, 120);
        check("the air bar stops at full (" + diver.getAirSupply() + ")", diver.getAirSupply() == diver.getMaxAirSupply());
        setOxygen(diver, 1);
        diver.setAirSupply(50);
        ticks(diver, 120);
        check("empty tank: the air bar isn't refilled, so the player drowns", diver.getAirSupply() == 50 && oxygen(diver) == 1);
        ServerPlayer moonDiver = rig(moon, IRON);
        underwater(moon, moonDiver);
        setOxygen(moonDiver, 100);
        ticks(moonDiver, 120);
        check("underwater on the Moon: 2 mB each 12 ticks, as the space suit (left " + oxygen(moonDiver) + ")", oxygen(moonDiver) == 80);
        dry(overworld, diver);
        dry(overworld, suitDiver);
        dry(moon, moonDiver);
    }

    private static void flying(ServerLevel level) throws Exception {
        Method updateFallFlying = ObfuscationReflectionHelper.findMethod(LivingEntity.class, "m_21323_");

        section("Flight on energy");
        ServerPlayer player = rig(level, IRON);
        ServerPlayer jet = rig(level, suit("jet_suit_helmet"), suit("jet_suit"), suit("jet_suit_pants"), suit("jet_suit_boots"));
        setEnergy(player, 10000);
        jetEnergy(jet).internalInsert(10000, false);
        boolean same = true;
        for (int t = 0; t < 60; t++) {
            if (t == 30) {
                jet.setDeltaMovement(Vec3.ZERO);
                player.setDeltaMovement(Vec3.ZERO);
            }
            keys(jet, true, t >= 30, true);
            keys(player, true, t >= 30, true);
            jet.tickCount = player.tickCount = 1000 + t;
            jet.getInventory().tick();
            player.getInventory().tick();
            same &= jet.getDeltaMovement().equals(player.getDeltaMovement()) && jetEnergy(jet).getStoredEnergy() == energy(player);
        }
        check("the same motion and energy as Ad Astra's jet suit, every tick (30 hovering, 30 flying; left " + energy(player) + ")",
                same && energy(player) == 10000 - 4500);
        check("no durability lost", damage(player) == 0);

        ServerPlayer both = rig(level, IRON);
        setEnergy(both, 10000);
        for (int t = 0; t < 40; t++) {
            keys(both, true, true, true);
            both.tickCount = 2000 + t;
            both.getInventory().tick();
            updateFallFlying.invoke(both);
        }
        check("thrust and glide in the same tick use energy once (left " + energy(both) + ")", both.isFallFlying() && energy(both) == 6000 && damage(both) == 0);

        ServerPlayer glider = rig(level, Items.LEATHER_HELMET, IRON[1], IRON[2], IRON[3]);
        setEnergy(glider, 1000);
        keys(glider, true, true, true);
        check("glide alone starts", glider.tryToStartFallFlying());
        int glided = 0;
        for (int t = 0; t < 20 && glider.isFallFlying(); t++) {
            glider.tickCount = 3000 + t;
            updateFallFlying.invoke(glider);
            glided++;
        }
        check("glide alone uses 100 FE a tick and ends at 0 FE (" + glided + " ticks, left " + energy(glider) + ")",
                energy(glider) == 0 && !glider.isFallFlying() && glided == 11 && damage(glider) == 0);

        ServerPlayer last = rig(level, IRON);
        setEnergy(last, 1020);
        for (int t = 0; t < 21; t++) {
            keys(last, true, false, true);
            last.tickCount = 4000 + t;
            last.getInventory().tick();
        }
        check("the last 20 FE still give a tick of hovering (left " + energy(last) + ")", energy(last) == 0);
        Vec3 before = last.getDeltaMovement();
        for (int t = 21; t < 80; t++) {
            last.tickCount = 4000 + t;
            last.getInventory().tick();
        }
        keys(last, true, true, true);
        check("at 0 FE: no thrust, no glide, no durability used instead", last.getDeltaMovement().equals(before) && !last.tryToStartFallFlying() && damage(last) == 0);

        ServerPlayer worn = rig(level, IRON);
        worn.getItemBySlot(EquipmentSlot.CHEST).setDamageValue(Items.IRON_CHESTPLATE.getMaxDamage() - 1);
        setEnergy(worn, 1000);
        keys(worn, true, false, true);
        worn.getInventory().tick();
        check("at 1 durability it still flies on energy", worn.getDeltaMovement().y > 0);

        ServerPlayer creative = rig(level, IRON);
        creative.setGameMode(GameType.CREATIVE);
        keys(creative, true, false, true);
        creative.getInventory().tick();
        check("creative: flies at 0 FE", creative.getDeltaMovement().y > 0);
        setEnergy(creative, 1000);
        ticks(creative, 40);
        check("creative: uses none", energy(creative) == 1000);

        list("minecraft:iron_chestplate oxygen=3000");
        ServerPlayer noEnergy = rig(level, IRON);
        for (int t = 0; t < 40; t++) {
            keys(noEnergy, true, false, true);
            noEnergy.tickCount = 5000 + t;
            noEnergy.getInventory().tick();
        }
        check("listed without energy: flies on durability as before (damage " + damage(noEnergy) + ")", noEnergy.getDeltaMovement().y > 0 && damage(noEnergy) == 2);
        list("minecraft:iron_chestplate oxygen=3000 energy=10000 hover=7 full=0");
        ServerPlayer custom = rig(level, IRON);
        setEnergy(custom, 1000);
        for (int t = 0; t < 20; t++) {
            keys(custom, true, t >= 10, true);
            custom.tickCount = 6000 + t;
            custom.getInventory().tick();
        }
        check("its own hover and full numbers: 10 x 7 + 10 x 0 FE (left " + energy(custom) + ")", energy(custom) == 930);
    }

    private static void keeping() {
        section("The amounts stay with the item");
        list("minecraft:iron_chestplate oxygen=3000 energy=10000");
        ItemStack stack = new ItemStack(Items.IRON_CHESTPLATE);
        tank(stack).fill(new FluidStack(oxygen(), 1234), FluidAction.EXECUTE);
        battery(stack).receiveEnergy(567, false);
        ItemStack loaded = ItemStack.of(stack.save(new net.minecraft.nbt.CompoundTag()));
        check("saved and loaded", SuitTanks.oxygen(loaded) == 1234 && SuitTanks.energy(loaded) == 567 && ItemStack.matches(stack, loaded));
        ItemStack copy = stack.copy();
        tank(copy).drain(1000, FluidAction.EXECUTE);
        check("a copy has its own tank", SuitTanks.oxygen(copy) == 234 && SuitTanks.oxygen(stack) == 1234);
        list("minecraft:iron_chestplate oxygen=1000 energy=100");
        check("a smaller tank in the config: holds no more than that", SuitTanks.oxygen(stack) == 1000 && SuitTanks.energy(stack) == 100
                && tank(stack).fill(new FluidStack(oxygen(), 10), FluidAction.EXECUTE) == 0 && battery(stack).receiveEnergy(10, false) == 0);
        list();
        check("taken off the list: an ordinary chestplate", tank(stack) == null && battery(stack) == null && SuitTanks.oxygen(stack) == 0);
        list("minecraft:iron_chestplate oxygen=3000 energy=10000");
        check("back on the list: what it had", SuitTanks.oxygen(stack) == 1234 && SuitTanks.energy(stack) == 567);
    }

    private static void ownSuits(ServerLevel level) {
        section("Ad Astra's own suits");
        Item[] names = {suit("space_suit"), suit("netherite_space_suit"), suit("jet_suit")};
        list();
        long[] tanks = new long[names.length];
        for (int i = 0; i < names.length; i++) {
            tanks[i] = capacity(names[i]);
        }
        long battery = jetCapacity();
        list("minecraft:iron_chestplate oxygen=3000 energy=10000");
        check("not listed: Ad Astra's tanks (" + tanks[0] + ", " + tanks[1] + ", " + tanks[2] + " mB) and battery (" + battery + " FE)",
                capacity(names[0]) == tanks[0] && capacity(names[1]) == tanks[1] && capacity(names[2]) == tanks[2] && battery == 1_000_000 && jetCapacity() == battery);
        list("ad_astra:space_suit oxygen=5000", "ad_astra:netherite_space_suit oxygen=6000", "ad_astra:jet_suit oxygen=7000 energy=3000000 hover=10 full=20");
        check("listed: the config's tanks and battery", capacity(names[0]) == 5000 && capacity(names[1]) == 6000 && capacity(names[2]) == 7000 && jetCapacity() == 3_000_000);
        ItemStack suit = new ItemStack(names[0]);
        check("one tank, Ad Astra's, filled to the config's size", FluidContainer.of(new ItemStackHolder(suit)).insertFluid(FluidHolder.ofMillibuckets(oxygen(), 9999), false) == 5000
                && SuitTanks.oxygenCapacity(suit) == 0 && amount(suit) == 5000);
        ServerPlayer jet = rig(level, suit("jet_suit_helmet"), suit("jet_suit"), suit("jet_suit_pants"), suit("jet_suit_boots"));
        jetEnergy(jet).internalInsert(2_000_000, false);
        for (int t = 0; t < 20; t++) {
            keys(jet, true, t >= 10, true);
            jet.tickCount = 7000 + t;
            jet.getInventory().tick();
        }
        check("the jet suit uses the config's 10 and 20 FE a tick (used " + (2_000_000 - jetEnergy(jet).getStoredEnergy()) + ")", jetEnergy(jet).getStoredEnergy() == 2_000_000 - 300);
        list("ad_astra:jet_suit oxygen=7000");
        check("energy left out: Ad Astra's battery, holding no more than fits", jetCapacity() == battery && jetEnergy(jet).getStoredEnergy() == battery);
        list("ad_astra:space_suit oxygen=800");
        check("a smaller tank: holds no more than fits", ((SpaceSuitItem) names[0]).getFluidContainer(suit).getFirstFluid().getFluidAmount() == 800);
        list("ad_astra:space_suit energy=9000");
        check("energy for a suit that has none: this mod's battery, Ad Astra's tank", SuitTanks.energyCapacity(suit) == 9000
                && battery(suit).receiveEnergy(500, false) == 500 && capacity(names[0]) == tanks[0]);
    }

    private static void list(String... entries) {
        Config.CHESTPLATES.set(List.of(entries));
    }

    private static IFluidHandlerItem tank(ItemStack stack) {
        return stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
    }

    private static IEnergyStorage battery(ItemStack stack) {
        return stack.getCapability(ForgeCapabilities.ENERGY).orElse(null);
    }

    private static ItemStack chest(ServerPlayer player) {
        return player.getItemBySlot(EquipmentSlot.CHEST);
    }

    private static int oxygen(ServerPlayer player) {
        return SuitTanks.oxygen(chest(player));
    }

    private static int energy(ServerPlayer player) {
        return SuitTanks.energy(chest(player));
    }

    private static int damage(ServerPlayer player) {
        return chest(player).getDamageValue();
    }

    private static void setOxygen(ServerPlayer player, int amount) {
        IFluidHandlerItem tank = tank(chest(player));
        tank.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
        tank.fill(new FluidStack(oxygen(), amount), FluidAction.EXECUTE);
    }

    private static void setEnergy(ServerPlayer player, int amount) {
        IEnergyStorage battery = battery(chest(player));
        while (battery.extractEnergy(Integer.MAX_VALUE, false) > 0) {
        }
        while (battery.getEnergyStored() < amount) {
            battery.receiveEnergy(amount - battery.getEnergyStored(), false);
        }
    }

    private static void fillSuit(ServerPlayer player, long amount) {
        FluidContainer.of(new ItemStackHolder(chest(player))).insertFluid(FluidHolder.ofMillibuckets(oxygen(), amount), false);
    }

    private static earth.terrarium.botarium.common.energy.impl.WrappedItemEnergyContainer jetEnergy(ServerPlayer player) {
        return ((JetSuitItem) chest(player).getItem()).getEnergyStorage(chest(player));
    }

    private static long jetCapacity() {
        ItemStack stack = new ItemStack(suit("jet_suit"));
        long capacity = ((JetSuitItem) stack.getItem()).getEnergyStorage(stack).getMaxCapacity();
        return battery(stack).getMaxEnergyStored() == capacity ? capacity : -1;
    }

    private static long capacity(Item suit) {
        ItemStack stack = new ItemStack(suit);
        long capacity = ((SpaceSuitItem) suit).getFluidContainer(stack).getTankCapacity(0);
        return tank(stack).getTankCapacity(0) == capacity ? capacity : -1;
    }

    /** Ad Astra's own decision: it sets the air supply to -80 when it hurts an entity without oxygen (fake players take no damage). */
    private static boolean suffocates(ServerLevel level, ServerPlayer player) {
        player.setAirSupply(player.getMaxAirSupply());
        OxygenApi.API.entityTick(level, player);
        return player.getAirSupply() == -80;
    }

    private static void ticks(ServerPlayer player, int count) {
        for (int t = 1; t <= count; t++) {
            player.tickCount = t;
            player.getInventory().tick();
        }
    }

    private static void underwater(ServerLevel level, ServerPlayer player) {
        BlockPos eyes = BlockPos.containing(player.getEyePosition());
        level.setBlock(eyes, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        player.baseTick();
        check("(eyes in water: " + player.isEyeInFluid(FluidTags.WATER) + ")", player.isEyeInFluid(FluidTags.WATER));
    }

    private static void dry(ServerLevel level, ServerPlayer player) {
        level.setBlock(BlockPos.containing(player.getEyePosition()), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static ItemStack gasTank(String id, Fluid fluid) {
        ItemStackHolder holder = new ItemStackHolder(new ItemStack(item(id)));
        FluidContainer container = FluidContainer.of(holder);
        container.insertFluid(FluidHolder.ofMillibuckets(fluid, container.getTankCapacity(0)), false);
        return holder.getStack();
    }

    private static long amount(ItemStack stack) {
        return FluidContainer.of(new ItemStackHolder(stack)).getFirstFluid().getFluidAmount();
    }

    private static void use(ServerPlayer player, ItemStack held, int ticks) {
        player.getInventory().selected = 0;
        player.getInventory().setItem(0, held);
        for (int t = 0; t < ticks; t++) {
            held.getItem().onUseTick(player.level(), player, player.getInventory().getItem(0), 100);
        }
    }

    private static Item suit(String name) {
        return item("ad_astra:" + name);
    }

    private static Fluid oxygen() {
        return ModFluids.OXYGEN.get();
    }

    private static Fluid fluid(String id) {
        return ForgeRegistries.FLUIDS.getValue(new ResourceLocation(id));
    }

    private static Block block(String id) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
    }
}
