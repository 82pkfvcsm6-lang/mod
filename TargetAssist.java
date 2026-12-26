package dev.carmine.localassist.client.module.target;

import com.mojang.blaze3d.platform.InputConstants;
import dev.carmine.localassist.client.module.ModuleManager;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Client-side target selection, optional hold-to-aim assistance, outline, and HUD information.
 * Call {@link #register()} once during client initialization, {@link #tick(Minecraft)} once per
 * client tick, and {@link #extractHud(Minecraft, GuiGraphicsExtractor)} from a HUD extraction hook.
 */
public final class TargetAssist {
    public enum Mode { PLAYER, VILLAGER }

    public enum Priority { NEAREST, LOWEST_HEALTH, LOOKING_AT }

    public static final String MODULE_ID = "target_assist";
    public static final double MIN_RANGE = 1.0;
    public static final double MAX_RANGE = 32.0;
    public static final double DEFAULT_RANGE = 8.0;

    private static final float MAX_AIM_STEP_DEGREES = 3.0F;
    private static final double LOOKING_DOT_THRESHOLD = Math.cos(Math.toRadians(12.0));

    private static Mode mode = Mode.PLAYER;
    private static Priority priority = Priority.NEAREST;
    private static double range = DEFAULT_RANGE;
    private static KeyMapping activationKey;
    private static LivingEntity selectedTarget;
    private static LivingEntity outlinedTarget;
    private static boolean outlinedTargetWasGlowing;
    private static boolean registered;

    private TargetAssist() { }

    /** Register the feature row and configurable hold-to-activate key. Safe to call once. */
    public static void register() {
        if (registered) return;
        ModuleManager.register(MODULE_ID, "Target Assist",
                "Selects and highlights a nearby player or villager; hold the activation key to gently aim.",
                ModuleManager.Category.COMBAT);
        activationKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.localassist.target_assist_hold",
                InputConstants.Type.KEYBOARD,
                GLFW.GLFW_KEY_LEFT_ALT,
                KeyMapping.Category.MISC));
        registered = true;
    }

    /** Refresh target selection and highlight; aim only while the registered hold key is down. */
    public static void tick(Minecraft client) {
        if (client == null || !isEnabled() || client.player == null || client.level == null) {
            clearTargetAndOutline();
            return;
        }

        Player player = client.player;
        selectedTarget = findTarget(client, player);
        setOutlinedTarget(selectedTarget);

        if (selectedTarget != null && activationKey != null && activationKey.isDown()) {
            applyAimAssist(player, selectedTarget);
        }
    }

    /** Draw the selected target's name, health, distance, and current mode. */
    public static void extractHud(Minecraft client, GuiGraphicsExtractor graphics) {
        if (client == null || graphics == null || !isEnabled() || selectedTarget == null
                || client.player == null || !selectedTarget.isAlive()) {
            return;
        }

        String name = selectedTarget.getName().getString();
        if (name.length() > 24) name = name.substring(0, 23) + "…";
        double distance = client.player.distanceTo(selectedTarget);
        String health = String.format(java.util.Locale.ROOT, "%.1f / %.1f HP",
                selectedTarget.getHealth(), selectedTarget.getMaxHealth());
        String detail = String.format(java.util.Locale.ROOT, "%.1f blocks  |  %s",
                distance, mode.name());

        int left = 8;
        int top = 8;
        graphics.fill(left, top, left + 190, top + 52, 0xD8101722);
        graphics.fill(left, top, left + 3, top + 52, 0xFF47D7A0);
        graphics.text(client.font, "TARGET  |  " + name, left + 10, top + 7, 0xFFF3F7FB);
        graphics.text(client.font, health, left + 10, top + 21, 0xFFB9C9D9);
        graphics.text(client.font, detail, left + 10, top + 36, 0xFF93A5B8);
    }

    public static boolean isEnabled() {
        return ModuleManager.isEnabled(MODULE_ID);
    }

    public static void setEnabled(boolean enabled) {
        ModuleManager.setEnabled(MODULE_ID, enabled);
        if (!enabled) clearTargetAndOutline();
    }

    public static Mode getMode() {
        return mode;
    }

    public static void setMode(Mode value) {
        if (value != null) mode = value;
    }

    public static double getRange() {
        return range;
    }

    public static void setRange(double value) {
        if (Double.isFinite(value)) range = Math.max(MIN_RANGE, Math.min(MAX_RANGE, value));
    }

    public static Priority getPriority() {
        return priority;
    }

    public static void setPriority(Priority value) {
        if (value != null) priority = value;
    }

    public static LivingEntity getSelectedTarget() {
        return selectedTarget;
    }

    /** The game Controls screen can rebind this key like any other registered key mapping. */
    public static KeyMapping getActivationKeyMapping() {
        return activationKey;
    }

    private static LivingEntity findTarget(Minecraft client, Player player) {
        AABB searchArea = player.getBoundingBox().inflate(range);
        List<Entity> nearby = client.level.getEntities(player, searchArea,
                entity -> entity instanceof LivingEntity living && living.isAlive());

        LivingEntity best = null;
        double bestValue = switch (priority) {
            case NEAREST -> Double.POSITIVE_INFINITY;
            case LOWEST_HEALTH -> Double.POSITIVE_INFINITY;
            case LOOKING_AT -> -1.0;
        };
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();

        for (Entity entity : nearby) {
            if (!(entity instanceof LivingEntity candidate) || !isModeMatch(candidate)) continue;
            double distance = player.distanceTo(candidate);
            if (distance > range) continue;

            double value;
            switch (priority) {
                case NEAREST -> value = distance;
                case LOWEST_HEALTH -> value = candidate.getHealth();
                case LOOKING_AT -> {
                    Vec3 toTarget = candidate.getBoundingBox().getCenter().subtract(eye);
                    double length = toTarget.length();
                    if (length <= 0.0) continue;
                    value = look.dot(toTarget.scale(1.0 / length));
                    if (value < LOOKING_DOT_THRESHOLD) continue;
                }
                default -> throw new IllegalStateException("Unhandled target priority: " + priority);
            }

            boolean isBetter = switch (priority) {
                case NEAREST, LOWEST_HEALTH -> value < bestValue;
                case LOOKING_AT -> value > bestValue;
            };
            if (isBetter) {
                best = candidate;
                bestValue = value;
            }
        }
        return best;
    }

    private static boolean isModeMatch(LivingEntity candidate) {
        return switch (mode) {
            case PLAYER -> candidate instanceof Player;
            case VILLAGER -> candidate instanceof Villager;
        };
    }

    private static void applyAimAssist(Player player, LivingEntity target) {
        Vec3 eye = player.getEyePosition();
        Vec3 point = target.getBoundingBox().getCenter();
        double dx = point.x - eye.x;
        double dy = point.y - eye.y;
        double dz = point.z - eye.z;
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);

        float wantedYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float wantedPitch = (float) -Math.toDegrees(Math.atan2(dy, horizontalDistance));
        float yawStep = clamp(wrapDegrees(wantedYaw - player.getYRot()),
                -MAX_AIM_STEP_DEGREES, MAX_AIM_STEP_DEGREES);
        float pitchStep = clamp(wantedPitch - player.getXRot(),
                -MAX_AIM_STEP_DEGREES, MAX_AIM_STEP_DEGREES);
        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(clamp(player.getXRot() + pitchStep, -89.9F, 89.9F));
    }

    private static void setOutlinedTarget(LivingEntity target) {
        if (outlinedTarget == target) return;
        restoreOutline();
        if (target != null) {
            outlinedTarget = target;
            outlinedTargetWasGlowing = target.hasGlowingTag();
            target.setGlowingTag(true);
        }
    }

    private static void clearTargetAndOutline() {
        selectedTarget = null;
        restoreOutline();
    }

    private static void restoreOutline() {
        if (outlinedTarget != null && !outlinedTarget.isRemoved()) {
            outlinedTarget.setGlowingTag(outlinedTargetWasGlowing);
        }
        outlinedTarget = null;
        outlinedTargetWasGlowing = false;
    }

    private static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0F;
        if (wrapped >= 180.0F) wrapped -= 360.0F;
        if (wrapped < -180.0F) wrapped += 360.0F;
        return wrapped;
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
