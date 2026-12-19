package com.rinkynooble.adastraflightexpansion;

import earth.terrarium.adastra.api.systems.OxygenApi;
import earth.terrarium.adastra.common.items.armor.JetSuitItem;
import earth.terrarium.adastra.common.items.armor.SpaceSuitItem;
import earth.terrarium.adastra.common.registry.ModFluids;
import earth.terrarium.adastra.common.tags.ModFluidTags;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * The oxygen tank and battery of the chestplates listed in the config. The amounts are in the stack's own NBT, so they
 * reach the client and survive relogs and deaths with the item; the capacities always come from the config.
 *
 * <p>Ad Astra's own suits keep Ad Astra's tanks and energy (see the mixins for their sizes): a {@code SpaceSuitItem}
 * never has this tank, and a {@code JetSuitItem} never has this battery.
 */
public final class SuitTanks {
    private static final String TAG = AdAstraFlightExpansion.MODID;
    private static final String OXYGEN = "Oxygen";
    private static final String ENERGY = "Energy";
    /** FE a tick in or out, like Ad Astra's jet suit. */
    public static final int MAX_ENERGY_TRANSFER = 1000;
    /** Ticks for each mB, like Ad Astra's suits. */
    private static final int TICKS_PER_MB = 12;
    /** Air given back for each mB underwater, like Ad Astra's suits. */
    private static final int AIR_PER_MB = 40;
    @SuppressWarnings("removal") // Its replacement is missing from early Forge 47 builds.
    private static final ResourceLocation CAPABILITY_ID = new ResourceLocation(AdAstraFlightExpansion.MODID, "tanks");

    private SuitTanks() {
    }

    /** Tank size in mB, 0 without a tank of this mod's. */
    public static int oxygenCapacity(ItemStack stack) {
        Chestplates.Spec spec = Chestplates.get(stack.getItem());
        return spec == null || stack.getItem() instanceof SpaceSuitItem ? 0 : spec.oxygen();
    }

    /** Battery size in FE, 0 without a battery of this mod's. */
    public static int energyCapacity(ItemStack stack) {
        Chestplates.Spec spec = Chestplates.get(stack.getItem());
        return spec == null || stack.getItem() instanceof JetSuitItem ? 0 : spec.energy();
    }

    public static int oxygen(ItemStack stack) {
        return amount(stack, OXYGEN, oxygenCapacity(stack));
    }

    /** The oxygen in the chestplate this entity wears, as {@link #oxygen}. */
    public static int wornOxygen(Entity entity) {
        return entity instanceof LivingEntity living ? oxygen(living.getItemBySlot(EquipmentSlot.CHEST)) : 0;
    }

    public static int energy(ItemStack stack) {
        return amount(stack, ENERGY, energyCapacity(stack));
    }

    private static int amount(ItemStack stack, String key, int capacity) {
        CompoundTag tag = capacity > 0 ? stack.getTagElement(TAG) : null;
        // The config may have made the tank smaller since it was filled.
        return tag == null ? 0 : Math.max(0, Math.min(tag.getInt(key), capacity));
    }

    private static void setAmount(ItemStack stack, String key, int amount) {
        stack.getOrCreateTagElement(TAG).putInt(key, amount);
    }

    /** Uses the energy of one tick of full flight or of hovering, or what's left of it. */
    static void useEnergy(ItemStack stack, boolean full) {
        Chestplates.Spec spec = Chestplates.get(stack.getItem());
        int stored = energy(stack);
        if (spec != null && stored > 0) {
            setAmount(stack, ENERGY, Math.max(0, stored - (full ? spec.full() : spec.hover())));
        }
    }

    /**
     * One tick of breathing from a listed chestplate, by the rules of Ad Astra's space suit: every 12 ticks, 1 mB
     * where there's no air and 1 mB underwater, which also refills the air bar. Like the suit, it does this whatever
     * else is worn, and stops with the last mB left in the tank. Whether the player suffocates is Ad Astra's decision
     * (the full set and {@code SpaceSuitItem.hasOxygen}).
     */
    public static void breathe(Player player) {
        if (player.level().isClientSide || player.tickCount % TICKS_PER_MB != 0 || player.isCreative() || player.isSpectator()) {
            return;
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        int stored = oxygen(chest);
        if (stored <= 1) {
            return;
        }
        int used = 0;
        if (!OxygenApi.API.hasOxygen(player)) {
            used++;
        }
        if (player.isEyeInFluid(FluidTags.WATER)) {
            used++;
            player.setAirSupply(Math.min(player.getMaxAirSupply(), player.getAirSupply() + AIR_PER_MB));
        }
        if (used > 0) {
            setAmount(chest, OXYGEN, stored - used);
        }
    }

    /**
     * Stacks can be created before the config has loaded, so every item worn on the chest gets the provider, and the
     * provider answers only while its item is listed.
     */
    static void attach(AttachCapabilitiesEvent<ItemStack> event) {
        if (Chestplates.isWornOnChest(event.getObject().getItem())) {
            event.addCapability(CAPABILITY_ID, new Provider(event.getObject()));
        }
    }

    private static final class Provider implements ICapabilityProvider {
        private final ItemStack stack;
        private final LazyOptional<IFluidHandlerItem> tank;
        private final LazyOptional<IEnergyStorage> battery;

        Provider(ItemStack stack) {
            this.stack = stack;
            this.tank = LazyOptional.of(() -> new OxygenTank(stack));
            this.battery = LazyOptional.of(() -> new Battery(stack));
        }

        @Nonnull
        @Override
        public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> capability, @Nullable Direction side) {
            if (capability == ForgeCapabilities.FLUID_HANDLER_ITEM && oxygenCapacity(this.stack) > 0) {
                return this.tank.cast();
            }
            if (capability == ForgeCapabilities.ENERGY && energyCapacity(this.stack) > 0) {
                return this.battery.cast();
            }
            return LazyOptional.empty();
        }
    }

    /**
     * Takes any fluid in Ad Astra's {@code ad_astra:oxygen} tag, like the suits, and gives back Ad Astra's oxygen (the
     * oxygen loader turns the others into that too).
     */
    record OxygenTank(ItemStack stack) implements IFluidHandlerItem {
        @Nonnull
        @Override
        public ItemStack getContainer() {
            return this.stack;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Nonnull
        @Override
        public FluidStack getFluidInTank(int tank) {
            return oxygenStack(oxygen(this.stack));
        }

        @Override
        public int getTankCapacity(int tank) {
            return oxygenCapacity(this.stack);
        }

        @Override
        @SuppressWarnings("deprecation") // Vanilla's way to ask for a fluid's tag; Ad Astra does the same.
        public boolean isFluidValid(int tank, @Nonnull FluidStack fluid) {
            return fluid.getFluid().is(ModFluidTags.OXYGEN);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (this.stack.getCount() != 1 || resource.isEmpty() || !this.isFluidValid(0, resource)) {
                return 0;
            }
            int stored = oxygen(this.stack);
            int filled = Math.min(resource.getAmount(), oxygenCapacity(this.stack) - stored);
            if (filled > 0 && action.execute()) {
                setAmount(this.stack, OXYGEN, stored + filled);
            }
            return filled;
        }

        @Nonnull
        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return resource.isFluidEqual(oxygenStack(1)) ? this.drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Nonnull
        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            int stored = oxygen(this.stack);
            int drained = this.stack.getCount() == 1 ? Math.min(maxDrain, stored) : 0;
            if (drained <= 0) {
                return FluidStack.EMPTY;
            }
            if (action.execute()) {
                setAmount(this.stack, OXYGEN, stored - drained);
            }
            return oxygenStack(drained);
        }

        private static FluidStack oxygenStack(int amount) {
            return amount > 0 ? new FluidStack(ModFluids.OXYGEN.get(), amount) : FluidStack.EMPTY;
        }
    }

    record Battery(ItemStack stack) implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int stored = energy(this.stack);
            return this.move(stored, Math.min(maxReceive, energyCapacity(this.stack) - stored), 1, simulate);
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int stored = energy(this.stack);
            return this.move(stored, Math.min(maxExtract, stored), -1, simulate);
        }

        private int move(int stored, int amount, int sign, boolean simulate) {
            int moved = Math.min(amount, MAX_ENERGY_TRANSFER);
            if (moved <= 0 || this.stack.getCount() != 1) {
                return 0;
            }
            if (!simulate) {
                setAmount(this.stack, ENERGY, stored + sign * moved);
            }
            return moved;
        }

        @Override
        public int getEnergyStored() {
            return energy(this.stack);
        }

        @Override
        public int getMaxEnergyStored() {
            return energyCapacity(this.stack);
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
