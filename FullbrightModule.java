package dev.carmine.localassist.client.module.utility;

import dev.carmine.localassist.client.module.ModuleManager;
import net.minecraft.client.Minecraft;

/** Client-side gamma override. Call {@link #tick(Minecraft)} from a client tick callback. */
public final class FullbrightModule {
    public static final String ID = "fullbright";
    private static Double previousGamma;

    private FullbrightModule() { }

    public static void register() {
        ModuleManager.register(ID, "Fullbright", "Raises local gamma while enabled.", ModuleManager.Category.VISUAL);
    }

    public static void toggle() {
        ModuleManager.toggle(ID);
    }

    public static void setEnabled(boolean enabled) {
        ModuleManager.setEnabled(ID, enabled);
    }

    public static boolean isEnabled() {
        return ModuleManager.isEnabled(ID);
    }

    public static void tick(Minecraft client) {
        if (client == null || client.options == null) return;

        if (isEnabled()) {
            if (previousGamma == null) previousGamma = client.options.gamma().get();
            client.options.gamma().set(1.0);
        } else {
            restore(client);
        }
    }

    /** Restores the captured option if the client is shutting down or changing worlds. */
    public static void restore(Minecraft client) {
        if (previousGamma != null && client != null && client.options != null) {
            client.options.gamma().set(previousGamma);
            previousGamma = null;
        }
    }
}
