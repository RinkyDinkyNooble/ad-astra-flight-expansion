package com.rinkynooble.adastraflightexpansion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.rinkynooble.adastraflightexpansion.SuitOverrides;
import earth.terrarium.adastra.common.items.armor.NetheriteSpaceSuitItem;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The netherite suit's tooltip names its tank size again (the tank itself is {@code SpaceSuitItem}'s). */
@Mixin(value = NetheriteSpaceSuitItem.class, remap = false)
public abstract class NetheriteSpaceSuitItemMixin {
    @ModifyExpressionValue(method = {"appendHoverText", "m_7373_"}, at = @At(value = "FIELD",
            target = "Learth/terrarium/adastra/common/items/armor/NetheriteSpaceSuitItem;tankSize:J"))
    private long adastraflightexpansion$tankSize(long original) {
        return SuitOverrides.tankSize((Item) (Object) this, original);
    }
}
