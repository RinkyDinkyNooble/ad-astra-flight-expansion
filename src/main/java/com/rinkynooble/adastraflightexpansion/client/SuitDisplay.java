package com.rinkynooble.adastraflightexpansion.client;

import com.rinkynooble.adastraflightexpansion.SuitTanks;
import earth.terrarium.adastra.api.systems.PlanetData;
import earth.terrarium.adastra.client.config.AdAstraConfigClient;
import earth.terrarium.adastra.client.screens.player.OverlayScreen;
import earth.terrarium.adastra.client.utils.ClientData;
import earth.terrarium.adastra.common.items.armor.SpaceSuitItem;
import earth.terrarium.adastra.common.registry.ModFluids;
import earth.terrarium.adastra.common.utils.TooltipUtils;
import earth.terrarium.botarium.common.fluid.base.FluidHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows a listed chestplate's oxygen and energy as Ad Astra shows its suits': the same pictures, at the places set in
 * Ad Astra's client config, and the same tooltip lines. Ad Astra draws its own only for its own suit items.
 */
public final class SuitDisplay {
    private static final int EMPTY_COLOR = 0xDC143C;
    private static final int AIR_COLOR = 0x55FF55;
    private static final int NO_AIR_COLOR = 0xFFFFFF;
    private static final int ENERGY_COLOR = 0x55FFFF;

    private SuitDisplay() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(SuitDisplay::onRenderGui);
        MinecraftForge.EVENT_BUS.addListener(SuitDisplay::onTooltip);
    }

    private static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || minecraft.options.renderDebug) {
            return;
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        int oxygenCapacity = SuitTanks.oxygenCapacity(chest);
        int energyCapacity = SuitTanks.energyCapacity(chest);
        if (oxygenCapacity <= 0 && energyCapacity <= 0) {
            return;
        }
        // Ad Astra shows its bars with the full set on. The tank also works without it underwater, so it shows there.
        boolean fullSet = SpaceSuitItem.hasFullSet(player);
        if (oxygenCapacity > 0 && (fullSet || player.isEyeInFluid(FluidTags.WATER))) {
            PlanetData here = ClientData.getLocalData();
            int oxygen = SuitTanks.oxygen(chest);
            int color = here != null && here.oxygen() ? AIR_COLOR : oxygen > 0 ? NO_AIR_COLOR : EMPTY_COLOR;
            drawGauge(event.getGuiGraphics(), OverlayScreen.OXYGEN_TANK_EMPTY, OverlayScreen.OXYGEN_TANK, 62, 52, true,
                    AdAstraConfigClient.oxygenBarX, AdAstraConfigClient.oxygenBarY, AdAstraConfigClient.oxygenBarScale,
                    (double) oxygen / oxygenCapacity, color);
        }
        if (energyCapacity > 0 && fullSet) {
            int energy = SuitTanks.energy(chest);
            drawGauge(event.getGuiGraphics(), OverlayScreen.BATTERY_EMPTY, OverlayScreen.BATTERY, 49, 27, false,
                    AdAstraConfigClient.energyBarX, AdAstraConfigClient.energyBarY, AdAstraConfigClient.energyBarScale,
                    (double) energy / energyCapacity, energy > 0 ? ENERGY_COLOR : EMPTY_COLOR);
        }
    }

    /** The empty picture, the full one over it as far as it's filled (upwards or to the right), and the percentage below. */
    private static void drawGauge(GuiGraphics graphics, ResourceLocation empty, ResourceLocation full, int width, int height,
                                  boolean upwards, int x, int y, float scale, double filled, int color) {
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, scale);
        graphics.blit(empty, x, y, 0.0F, 0.0F, width, height, width, height);
        if (upwards) {
            int rows = (int) (height * filled);
            graphics.blit(full, x, y + height - rows, 0.0F, height - rows, width, rows, width, height);
        } else {
            graphics.blit(full, x, y, 0.0F, 0.0F, (int) (width * filled), height, width, height);
        }
        Minecraft minecraft = Minecraft.getInstance();
        String percent = String.format("%.1f%%", filled * 100.0);
        graphics.drawString(minecraft.font, percent, x + (width - minecraft.font.width(percent)) / 2, y + height + 3, color);
        graphics.pose().popPose();
    }

    private static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        int oxygenCapacity = SuitTanks.oxygenCapacity(stack);
        int energyCapacity = SuitTanks.energyCapacity(stack);
        if (oxygenCapacity <= 0 && energyCapacity <= 0) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        if (oxygenCapacity > 0) {
            Fluid oxygen = ModFluids.OXYGEN.get();
            lines.add(TooltipUtils.getFluidComponent(FluidHolder.ofMillibuckets(oxygen, SuitTanks.oxygen(stack)), oxygenCapacity, oxygen));
        }
        if (energyCapacity > 0) {
            lines.add(TooltipUtils.getEnergyComponent(SuitTanks.energy(stack), energyCapacity));
            lines.add(TooltipUtils.getMaxEnergyInComponent(SuitTanks.MAX_ENERGY_TRANSFER));
        }
        // Right under the name, where the jet suit has them (under Ad Astra's own oxygen line on its space suits).
        int at = stack.getItem() instanceof SpaceSuitItem ? 2 : 1;
        event.getToolTip().addAll(Math.min(at, event.getToolTip().size()), lines);
    }
}
