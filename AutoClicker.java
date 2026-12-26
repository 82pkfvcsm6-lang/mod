package dev.carmine.localassist.client.module.combat;

import dev.carmine.localassist.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;

/** A bounded, user-held auto clicker for the current crosshair entity target. */
public final class AutoClicker {
    public static final String ID = "auto_clicker";
    public static final int MIN_CPS = 1;
    public static final int MAX_CPS = 20;
    private static final int DEFAULT_CPS = 8;

    private static int cps = DEFAULT_CPS;
    private static long nextAttackAtNanos;

    private AutoClicker() { }

    public static int getCps() {
        return cps;
    }

    /** Sets a fixed repeat rate; values outside the supported range are clamped. */
    public static void setCps(int value) {
        cps = Math.max(MIN_CPS, Math.min(MAX_CPS, value));
    }

    public static void tick(Minecraft client) {
        if (client == null || !ModuleManager.isEnabled(ID) || client.player == null
                || client.gameMode == null || client.gui.screen() != null
                || !client.options.keyAttack.isDown()) {
            nextAttackAtNanos = 0L;
            return;
        }

        if (!(client.hitResult instanceof EntityHitResult entityHit)) {
            nextAttackAtNanos = 0L;
            return;
        }

        Entity target = entityHit.getEntity();
        if (target == client.player || target.isSpectator() || !target.isAttackable()) {
            nextAttackAtNanos = 0L;
            return;
        }

        long now = System.nanoTime();
        if (nextAttackAtNanos == 0L || now >= nextAttackAtNanos) {
            client.gameMode.attack(client.player, target);
            nextAttackAtNanos = now + 1_000_000_000L / cps;
        }
    }
}
