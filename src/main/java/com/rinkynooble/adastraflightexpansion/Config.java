package com.rinkynooble.adastraflightexpansion;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/**
 * Server config: {@code serverconfig/adastraflightexpansion-server.toml} in each world. Clients get the server's
 * ({@link ConfigSync}).
 */
public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue DURABILITY_PER_SECOND;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> CHESTPLATES;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        DURABILITY_PER_SECOND = builder
                .comment("Durability the chestplate loses for each second of jet flight (hovering, flying or gliding).",
                        "Flight stops when 1 durability is left, so flying never breaks it. 0 makes flight free.",
                        "Chestplates with energy (Ad Astra's own jet suit, and those given energy below) aren't affected.")
                .defineInRange("durabilityPerSecond", 1, 0, 1000);
        CHESTPLATES = builder
                .comment("Chestplates that get an oxygen tank, energy, or both. One entry per chestplate:",
                        "  \"mod:chestplate oxygen=6000 energy=2000000 hover=50 full=100\"",
                        "oxygen: tank size in mB. 1 mB lasts 12 ticks, so 1000 mB is 10 minutes.",
                        "energy: battery size in FE. With energy, flying uses energy instead of durability.",
                        "hover, full: FE used each tick while hovering and while flying. 50 and 100 (the jet suit's) if left out.",
                        "Leave out what a chestplate shouldn't have. Example:",
                        "  chestplates = [\"trol_armor:mk_1_chestplate oxygen=3000\", \"trol_armor:exo_chestplate oxygen=9000 energy=4000000\"]",
                        "To breathe on planets the full set must be in Ad Astra's item tag ad_astra:space_suit_items, and not in",
                        "ad_astra:oxygen_supplying_armor (that one never runs out). To fly it must be in ad_astra:jet_suit_items.",
                        "Ad Astra's own space_suit, netherite_space_suit and jet_suit can be listed too, to change their numbers.",
                        "Restart the world or server after editing. Mistakes in this list are reported in its log.")
                // Any text is accepted here, so Forge never deletes a mistyped entry from the file. See Chestplates.
                .defineList("chestplates", List.of(), entry -> entry instanceof String);
        SPEC = builder.build();
    }

    private Config() {
    }

    static int durabilityPerSecond() {
        // Read on the server only. Before a world loads the config there's nothing to read.
        return SPEC.isLoaded() ? DURABILITY_PER_SECOND.get() : 1;
    }

    /** The raw entries; empty before a world (or a server's config) has loaded. */
    static List<? extends String> chestplates() {
        return SPEC.isLoaded() ? CHESTPLATES.get() : List.of();
    }
}
