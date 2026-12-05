package com.rinkynooble.adastraflightexpansion;

import com.alrex.parcool.api.unstable.action.ParCoolActionEvent;
import com.alrex.parcool.common.action.impl.Dive;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * ParCool compatibility, loaded only when ParCool is installed (this class names ParCool's classes).
 *
 * <p>ParCool's in-air dive starts when the player is falling with jump held for 10 ticks, but stops whenever the
 * player is gliding. Jet flight glides with jump held, so flying downward the dive started and stopped every other
 * tick, and the player's pose and body angle flickered between the dive and the glide. The dive can never last while
 * gliding, so it isn't started then. This goes through ParCool's own event for stopping an action from starting.
 */
public final class ParCoolCompat {
    private static final Logger LOGGER = LogManager.getLogger("Ad Astra Flight Expansion");

    private ParCoolCompat() {
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ParCoolActionEvent.TryToStart.class,
                ParCoolCompat::onTryToStart);
        LOGGER.info("ParCool found: its dive no longer starts while gliding (no pose flicker flying downward).");
    }

    /** ParCool asks this on the client before it starts an action for the player. Public for the dev checks. */
    public static void onTryToStart(ParCoolActionEvent.TryToStart event) {
        if (event.getAction() instanceof Dive && event.getPlayer().isFallFlying()) {
            event.setCanceled(true);
        }
    }
}
