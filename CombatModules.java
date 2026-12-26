package dev.carmine.localassist.client.module.combat;

import dev.carmine.localassist.client.module.ModuleManager;
import net.minecraft.client.Minecraft;

/** Registration and client-tick entry point for standalone combat modules. */
public final class CombatModules {
    private CombatModules() { }

    /** Register module rows before {@code ModuleManager.load()} reads saved toggles. */
    public static void register() {
        ModuleManager.register(AutoClicker.ID, "Auto Clicker",
                "Repeats attacks at the aimed entity while the attack key is held.",
                ModuleManager.Category.COMBAT);
        ModuleManager.register(Reach.ID, "Reach",
                "Adjusts the local entity-interaction range attribute; servers still enforce their own range.",
                ModuleManager.Category.COMBAT);
    }

    /** Call from the client tick alongside the existing module tick. */
    public static void tick(Minecraft client) {
        AutoClicker.tick(client);
        Reach.tick(client);
    }
}
