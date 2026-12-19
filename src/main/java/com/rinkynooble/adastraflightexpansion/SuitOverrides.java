package com.rinkynooble.adastraflightexpansion;

import earth.terrarium.botarium.common.energy.impl.WrappedItemEnergyContainer;
import earth.terrarium.botarium.common.fluid.base.FluidHolder;
import earth.terrarium.botarium.common.fluid.impl.WrappedItemFluidContainer;
import net.minecraft.world.item.Item;

/**
 * The config's numbers for Ad Astra's own suits. Everything else about them stays Ad Astra's: an unlisted suit, and a
 * listed one's oxygen or energy that the entry leaves out, keep Ad Astra's numbers.
 */
public final class SuitOverrides {
    private SuitOverrides() {
    }

    public static long tankSize(Item suit, long original) {
        Chestplates.Spec spec = Chestplates.get(suit);
        return spec != null && spec.oxygen() > 0 ? spec.oxygen() : original;
    }

    public static long energyCapacity(Item suit, long original) {
        Chestplates.Spec spec = Chestplates.get(suit);
        return spec != null && spec.energy() > 0 ? spec.energy() : original;
    }

    public static int hoverUse(Item suit, int original) {
        Chestplates.Spec spec = Chestplates.get(suit);
        return spec != null ? spec.hover() : original;
    }

    public static int fullUse(Item suit, int original) {
        Chestplates.Spec spec = Chestplates.get(suit);
        return spec != null ? spec.full() : original;
    }

    public static WrappedItemFluidContainer fit(Item suit, WrappedItemFluidContainer container) {
        if (Chestplates.get(suit) != null) {
            FluidHolder fluid = container.getFirstFluid();
            if (fluid.getFluidAmount() > container.getTankCapacity(0)) {
                fluid.setAmount(container.getTankCapacity(0));
            }
        }
        return container;
    }

    public static WrappedItemEnergyContainer fit(Item suit, WrappedItemEnergyContainer container) {
        if (Chestplates.get(suit) != null && container.getStoredEnergy() > container.getMaxCapacity()) {
            container.setEnergy(container.getMaxCapacity());
        }
        return container;
    }
}
