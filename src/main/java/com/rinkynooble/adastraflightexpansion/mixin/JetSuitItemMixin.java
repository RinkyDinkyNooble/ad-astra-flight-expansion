package com.rinkynooble.adastraflightexpansion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.rinkynooble.adastraflightexpansion.SuitOverrides;
import earth.terrarium.adastra.common.items.armor.JetSuitItem;
import earth.terrarium.botarium.common.energy.impl.WrappedItemEnergyContainer;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Ad Astra's own jet suit: the config's numbers, if it is listed. */
@Mixin(value = JetSuitItem.class, remap = false)
public abstract class JetSuitItemMixin {
    @ModifyExpressionValue(method = {"appendHoverText", "m_7373_"}, at = @At(value = "FIELD",
            target = "Learth/terrarium/adastra/common/items/armor/JetSuitItem;tankSize:J"))
    private long adastraflightexpansion$tankSize(long original) {
        return SuitOverrides.tankSize((Item) (Object) this, original);
    }

    @ModifyExpressionValue(method = {"getEnergyStorage", "appendHoverText", "m_7373_"}, at = @At(value = "FIELD",
            target = "Learth/terrarium/adastra/common/items/armor/JetSuitItem;energyCapacity:J"))
    private long adastraflightexpansion$energyCapacity(long original) {
        return SuitOverrides.energyCapacity((Item) (Object) this, original);
    }

    /** A suit charged before the config made its battery smaller holds no more than fits now. */
    @ModifyReturnValue(method = "getEnergyStorage", at = @At("RETURN"))
    private WrappedItemEnergyContainer adastraflightexpansion$fitBattery(WrappedItemEnergyContainer container) {
        return SuitOverrides.fit((Item) (Object) this, container);
    }

    @ModifyExpressionValue(method = {"inventoryTick", "m_6883_"}, at = @At(value = "CONSTANT", args = "intValue=50"))
    private int adastraflightexpansion$hoverUse(int original) {
        return SuitOverrides.hoverUse((Item) (Object) this, original);
    }

    @ModifyExpressionValue(method = {"inventoryTick", "m_6883_"}, at = @At(value = "CONSTANT", args = "intValue=100"))
    private int adastraflightexpansion$fullUse(int original) {
        return SuitOverrides.fullUse((Item) (Object) this, original);
    }
}
