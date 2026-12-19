package com.rinkynooble.adastraflightexpansion;

import earth.terrarium.adastra.common.items.armor.JetSuitItem;
import earth.terrarium.adastra.common.items.armor.SpaceSuitItem;
import earth.terrarium.adastra.common.tags.ModItemTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The config's chestplate list, parsed. Looked up each time a number is needed, so config changes apply at once. */
public final class Chestplates {
    private static final Logger LOGGER = LogManager.getLogger("Ad Astra Flight Expansion");
    /** Ad Astra's jet suit uses these. */
    private static final int DEFAULT_HOVER = 50;
    private static final int DEFAULT_FULL = 100;
    /** Botarium lets no more than this out of Ad Astra's jet suit at once. */
    private static final int JET_SUIT_MAX_USE = 1024;

    /** One chestplate's numbers: mB, FE, and FE per tick. 0 oxygen or energy means it has none. */
    public record Spec(int oxygen, int energy, int hover, int full) {
    }

    private record Parsed(List<? extends String> source, Map<Item, Spec> specs, List<String> problems) {
    }

    private static volatile Parsed parsed = new Parsed(List.of(), Map.of(), List.of());

    private Chestplates() {
    }

    /** The item's entry in the config, or null if it isn't listed. */
    @Nullable
    public static Spec get(Item item) {
        return current().specs.get(item);
    }

    /** Whether the item is worn in the chest slot, so a listed one can work. Doesn't need the config. */
    static boolean isWornOnChest(Item item) {
        return item instanceof Equipable equipable && equipable.getEquipmentSlot() == EquipmentSlot.CHEST;
    }

    private static Parsed current() {
        List<? extends String> source = Config.chestplates();
        Parsed now = parsed;
        // Forge returns the same list object until the config is loaded, reloaded or received again. It can return null
        // in the instant another thread reloads it; the next look gets the new list.
        if (source != null && now.source != source) {
            parsed = now = parse(source);
        }
        return now;
    }

    private static Parsed parse(List<? extends String> source) {
        Map<Item, Spec> specs = new LinkedHashMap<>();
        List<String> problems = new ArrayList<>();
        for (String entry : source) {
            try {
                parseEntry(entry, specs);
            } catch (IllegalArgumentException e) {
                problems.add("\"" + entry + "\": " + e.getMessage());
            }
        }
        return new Parsed(source, Collections.unmodifiableMap(specs), List.copyOf(problems));
    }

    private static void parseEntry(String entry, Map<Item, Spec> specs) {
        String[] parts = entry.trim().split("[,\\s]+");
        ResourceLocation id = ResourceLocation.tryParse(parts[0]);
        if (id == null || !ForgeRegistries.ITEMS.containsKey(id)) {
            throw new IllegalArgumentException("there is no item " + parts[0]);
        }
        Item item = ForgeRegistries.ITEMS.getValue(id);
        if (!isWornOnChest(item)) {
            throw new IllegalArgumentException(id + " isn't a chestplate");
        }
        int oxygen = 0;
        int energy = 0;
        int hover = DEFAULT_HOVER;
        int full = DEFAULT_FULL;
        for (int i = 1; i < parts.length; i++) {
            String[] pair = parts[i].split("=", 2);
            int value = number(parts[i], pair);
            switch (pair[0]) {
                case "oxygen" -> oxygen = value;
                case "energy" -> energy = value;
                case "hover" -> hover = value;
                case "full" -> full = value;
                default -> throw new IllegalArgumentException("\"" + pair[0] + "\" isn't oxygen, energy, hover or full");
            }
        }
        if (specs.putIfAbsent(item, new Spec(oxygen, energy, hover, full)) != null) {
            throw new IllegalArgumentException(id + " is listed twice; the first entry is used");
        }
    }

    private static int number(String part, String[] pair) {
        try {
            int value = Integer.parseInt(pair.length == 2 ? pair[1] : "");
            if (value >= 0) {
                return value;
            }
        } catch (NumberFormatException ignored) {
            // Reported below, like a negative number.
        }
        throw new IllegalArgumentException("\"" + part + "\" should look like oxygen=3000, a whole number from 0 to " + Integer.MAX_VALUE);
    }

    /** Logs what each listed chestplate got, and what would keep it from working. Server side, once tags are loaded. */
    static void report() {
        Parsed now = current();
        for (String problem : now.problems) {
            LOGGER.warn("Config: skipped {}.", problem);
        }
        now.specs.forEach((item, spec) -> {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
            // What an entry for one of Ad Astra's own suits leaves out stays Ad Astra's.
            String oxygen = spec.oxygen > 0 ? spec.oxygen + " mB" : item instanceof SpaceSuitItem ? "Ad Astra's" : "none";
            String energy = spec.energy > 0 ? spec.energy + " FE" : item instanceof JetSuitItem ? "Ad Astra's" : "none";
            String use = energy.equals("none") ? "" : " (" + spec.hover + " FE a tick hovering, " + spec.full + " flying)";
            LOGGER.info("Config: {}: oxygen {}, energy {}{}.", id, oxygen, energy, use);
            ItemStack stack = new ItemStack(item);
            if (spec.oxygen > 0 && !(item instanceof SpaceSuitItem)) {
                if (stack.is(ModItemTags.OXYGEN_SUPPLYING_ARMOR) || stack.is(ModItemTags.SPACE_RESISTANT_ARMOR)) {
                    LOGGER.warn("Config: {} is also in ad_astra:oxygen_supplying_armor or ad_astra:space_resistant_armor. "
                            + "A full set in either never runs out of air on planets, even with an empty tank.", id);
                } else if (!stack.is(ModItemTags.SPACE_SUITS)) {
                    LOGGER.warn("Config: {} isn't in ad_astra:space_suit_items, so its oxygen only works underwater.", id);
                }
                if (!(stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null) instanceof SuitTanks.OxygenTank)) {
                    LOGGER.warn("Config: {} already has a tank of its own, so machines fill that one and not this mod's.", id);
                }
            }
            if (spec.energy > 0 && !(item instanceof JetSuitItem)) {
                if (!stack.is(ModItemTags.JET_SUITS)) {
                    LOGGER.warn("Config: {} isn't in ad_astra:jet_suit_items, so it can't fly and its energy does nothing.", id);
                }
                if (!(stack.getCapability(ForgeCapabilities.ENERGY).orElse(null) instanceof SuitTanks.Battery)) {
                    LOGGER.warn("Config: {} already has energy of its own, so chargers fill that and not this mod's.", id);
                }
            }
            if (item instanceof JetSuitItem && Math.max(spec.hover, spec.full) > JET_SUIT_MAX_USE) {
                LOGGER.warn("Config: {} can't use more than {} FE a tick (Ad Astra's own limit).", id, JET_SUIT_MAX_USE);
            }
        });
    }
}
