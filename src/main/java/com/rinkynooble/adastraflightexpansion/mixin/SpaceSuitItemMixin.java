package com.rinkynooble.adastraflightexpansion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.rinkynooble.adastraflightexpansion.SuitTanks;
import com.rinkynooble.adastraflightexpansion.SuitOverrides;
import earth.terrarium.adastra.common.items.armor.SpaceSuitItem;
import earth.terrarium.botarium.common.fluid.impl.WrappedItemFluidContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SpaceSuitItem.class, remap = false)
public abstract class SpaceSuitItemMixin {
    /**
     * Where Ad Astra asks how much oxygen an entity wears (suffocation goes through this too): counts the tank of a
     * listed chestplate. Ad Astra's own suits never have one, so their answer stays as it is.
     */
    @ModifyReturnValue(method = "getOxygenAmount", at = @At("RETURN"))
    private static long adastraflightexpansion$oxygenAmount(long original, Entity entity) {
        return original + SuitTanks.wornOxygen(entity);
    }

    /** Ad Astra's own suits: the config's tank size, if the suit is listed. */
    @ModifyExpressionValue(method = {"getFluidContainer", "appendHoverText", "m_7373_"}, at = @At(value = "FIELD",
            target = "Learth/terrarium/adastra/common/items/armor/SpaceSuitItem;tankSize:J"))
    private long adastraflightexpansion$tankSize(long original) {
        return SuitOverrides.tankSize((Item) (Object) this, original);
    }

    /** A suit filled before the config made its tank smaller holds no more than fits now. */
    @ModifyReturnValue(method = "getFluidContainer", at = @At("RETURN"))
    private WrappedItemFluidContainer adastraflightexpansion$fitTank(WrappedItemFluidContainer container) {
        return SuitOverrides.fit((Item) (Object) this, container);
    }
}
