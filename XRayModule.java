package dev.carmine.localassist.client.module.utility;

import dev.carmine.localassist.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

/** X-Ray feature controller. Requires {@link XRayBlockStateMixin} in a client mixin config. */
public final class XRayModule {
    public static final String ID = "xray";
    private static Boolean lastAppliedState;

    private XRayModule() { }

    public static void register() {
        ModuleManager.register(ID, "X-Ray", "Shows ore blocks through other block geometry.",
                ModuleManager.Category.VISUAL);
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

    /** Call from a client tick callback to rebuild chunk geometry when the toggle changes. */
    public static void tick(Minecraft client) {
        if (client == null || client.level == null || client.levelRenderer == null) {
            lastAppliedState = null;
            return;
        }
        boolean enabled = isEnabled();
        if (lastAppliedState == null || lastAppliedState != enabled) {
            client.levelRenderer.invalidateCompiledGeometry(
                    client.level, client.options, client.gameRenderer.mainCamera(), client.getBlockColors());
            lastAppliedState = enabled;
        }
    }

    /** True for blocks deliberately retained in the X-Ray view (vanilla/modded ore paths). */
    public static boolean shouldRenderOre(Block block) {
        if (!isEnabled() || block == null) return true;
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        if (id == null) return false;
        String path = id.getPath();
        return path.contains("ore") || path.equals("ancient_debris");
    }
}
