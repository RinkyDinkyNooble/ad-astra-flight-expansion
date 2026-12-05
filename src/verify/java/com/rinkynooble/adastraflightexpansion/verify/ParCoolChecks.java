package com.rinkynooble.adastraflightexpansion.verify;

import com.alrex.parcool.api.unstable.action.ParCoolActionEvent;
import com.alrex.parcool.common.action.Action;
import com.alrex.parcool.common.action.impl.Dive;
import com.alrex.parcool.common.action.impl.FastRun;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;

/** Dev-only, run only when ParCool is loaded ({@code -Pparcool}): its dive doesn't start while gliding. */
final class ParCoolChecks {
    private ParCoolChecks() {
    }

    /** Whether ParCool would be stopped from starting the action, asked through ParCool's real event. */
    static boolean blocked(ServerPlayer player, Action action) {
        return MinecraftForge.EVENT_BUS.post(new ParCoolActionEvent.TryToStart(player, action));
    }

    static void run(ServerPlayer gliding, ServerPlayer falling) {
        gliding.startFallFlying();
        falling.stopFallFlying();
        FlightChecks.check("gliding: the dive doesn't start", blocked(gliding, new Dive()));
        FlightChecks.check("not gliding: the dive starts as before", !blocked(falling, new Dive()));
        FlightChecks.check("gliding: other ParCool actions start as before", !blocked(gliding, new FastRun()));
    }
}
