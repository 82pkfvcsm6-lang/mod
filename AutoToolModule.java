package dev.carmine.localassist.client.module.utility;

import dev.carmine.localassist.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Selects the strongest hotbar mining tool while the attack key targets a block. */
public final class AutoToolModule {
    public static final String ID = "auto_tool";
    private static int restoreSlot = -1;
    private static int lastAppliedSlot = -1;

    private AutoToolModule() { }

    public static void register() {
        ModuleManager.register(ID, "Auto Tool", "Selects the fastest hotbar tool while mining a targeted block.",
                ModuleManager.Category.UTILITY);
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

    /** Call once per client tick, preferably after vanilla has updated the crosshair target. */
    public static void tick(Minecraft client) {
        if (client == null || client.player == null || client.level == null) {
            clearTracking();
            return;
        }

        LocalPlayer player = client.player;
        if (!isEnabled() || !client.options.keyAttack.isDown() || !(client.hitResult instanceof BlockHitResult hit)) {
            restoreIfOwned(player);
            return;
        }

        BlockPos pos = hit.getBlockPos();
        BlockState state = client.level.getBlockState(pos);
        if (state.isAir()) {
            restoreIfOwned(player);
            return;
        }

        int selected = player.getInventory().getSelectedSlot();
        if (lastAppliedSlot >= 0 && selected != lastAppliedSlot) {
            // A manual hotbar selection takes precedence; remember it as the new restore slot.
            restoreSlot = selected;
            lastAppliedSlot = -1;
        }
        if (restoreSlot < 0) restoreSlot = selected;

        int bestSlot = selected;
        float bestSpeed = player.getInventory().getItem(selected).getDestroySpeed(state);
        boolean bestCorrectTool = player.getInventory().getItem(selected).isCorrectToolForDrops(state);
        for (int slot = 0; slot < 9; slot++) {
            if (slot == selected) continue;
            ItemStack stack = player.getInventory().getItem(slot);
            float speed = stack.getDestroySpeed(state);
            boolean correctTool = stack.isCorrectToolForDrops(state);
            if (speed > bestSpeed + 0.001f
                    || (Math.abs(speed - bestSpeed) <= 0.001f && correctTool && !bestCorrectTool)) {
                bestSlot = slot;
                bestSpeed = speed;
                bestCorrectTool = correctTool;
            }
        }

        if (bestSlot != selected) {
            player.getInventory().setSelectedSlot(bestSlot);
            lastAppliedSlot = bestSlot;
        }
    }

    /** Restore only if Auto Tool still owns the currently selected slot. */
    private static void restoreIfOwned(LocalPlayer player) {
        if (restoreSlot >= 0 && lastAppliedSlot >= 0
                && player.getInventory().getSelectedSlot() == lastAppliedSlot) {
            player.getInventory().setSelectedSlot(restoreSlot);
        }
        clearTracking();
    }

    private static void clearTracking() {
        restoreSlot = -1;
        lastAppliedSlot = -1;
    }
}
