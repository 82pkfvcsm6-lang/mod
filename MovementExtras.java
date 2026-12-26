package dev.carmine.localassist.client.module.movement;

import dev.carmine.localassist.client.module.ModuleManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client-side movement features whose state is stored in ModuleManager. */
public final class MovementExtras {
    public static final String NO_FALL_ID = "no_fall";
    public static final String STEP_ID = "step";
    public static final String SAFE_WALK_ID = "safe_walk";

    private static final double SAFE_WALK_NUDGE = 0.05;
    private static final double SUPPORT_TOLERANCE = 0.075;
    private static boolean registered;

    private MovementExtras() { }

    /** Registers the GUI rows and the client tick callback; call once after ModuleManager.load(). */
    public static void register() {
        if (registered) return;
        ModuleManager.register(NO_FALL_ID, "No Fall", "Suppresses local-player fall damage and clears local fall distance.", ModuleManager.Category.MOVEMENT);
        ModuleManager.register(STEP_ID, "Step", "Raises the local player's automatic step height to one block.", ModuleManager.Category.MOVEMENT);
        ModuleManager.register(SAFE_WALK_ID, "Safe Walk", "Clips horizontal movement to keep the local player over block support.", ModuleManager.Category.MOVEMENT);
        ClientTickEvents.END_CLIENT_TICK.register(MovementExtras::tick);
        registered = true;
    }

    /** Tick hook; also registered automatically by {@link #register()}. */
    public static void tick(Minecraft client) {
        if (client == null) return;
        LocalPlayer player = client.player;
        if (player != null && isNoFallEnabled()) {
            // Keeps the client-side fall accumulator clear between damage-hook invocations.
            player.fallDistance = 0.0;
        }
    }

    public static boolean isNoFallEnabled() { return ModuleManager.isEnabled(NO_FALL_ID); }
    public static boolean isStepEnabled() { return ModuleManager.isEnabled(STEP_ID); }
    public static boolean isSafeWalkEnabled() { return ModuleManager.isEnabled(SAFE_WALK_ID); }

    public static void setNoFallEnabled(boolean enabled) { ModuleManager.setEnabled(NO_FALL_ID, enabled); }
    public static void setStepEnabled(boolean enabled) { ModuleManager.setEnabled(STEP_ID, enabled); }
    public static void setSafeWalkEnabled(boolean enabled) { ModuleManager.setEnabled(SAFE_WALK_ID, enabled); }

    /** Sets any of the three feature toggles by its public module id. */
    public static void setEnabled(String id, boolean enabled) {
        if (NO_FALL_ID.equals(id) || STEP_ID.equals(id) || SAFE_WALK_ID.equals(id)) {
            ModuleManager.setEnabled(id, enabled);
        }
    }

    private static Vec3 clipAtUnsupportedEdges(LocalPlayer player, Vec3 requested) {
        if (!isSafeWalkEnabled() || !player.onGround() || player.isPassenger()
                || (requested.x == 0.0 && requested.z == 0.0)) {
            return requested;
        }

        double x = requested.x;
        double z = requested.z;
        int guard = 0;
        while ((x != 0.0 || z != 0.0) && !hasSupport(player, x, z) && guard++ < 64) {
            if (x != 0.0) x = approachZero(x, SAFE_WALK_NUDGE);
            if (z != 0.0) z = approachZero(z, SAFE_WALK_NUDGE);
        }
        if (x == requested.x && z == requested.z) return requested;
        return new Vec3(x, requested.y, z);
    }

    private static double approachZero(double value, double amount) {
        if (Math.abs(value) <= amount) return 0.0;
        return value - Math.copySign(amount, value);
    }

    private static boolean hasSupport(LocalPlayer player, double dx, double dz) {
        AABB box = player.getBoundingBox();
        double feetY = box.minY;
        // A thin probe just beneath the feet avoids treating a wall beside the player as support.
        AABB probe = new AABB(
                box.minX + dx, feetY - SUPPORT_TOLERANCE,
                box.minZ + dz, box.maxX + dx, feetY + 1.0E-4,
                box.maxZ + dz);
        for (VoxelShape shape : player.level().getBlockCollisions(player, probe)) {
            AABB bounds = shape.bounds();
            if (bounds.maxY >= feetY - SUPPORT_TOLERANCE && bounds.maxY <= feetY + 0.01) {
                return true;
            }
        }
        return false;
    }

    /** Cancels local-player fall damage before the client applies it. */
    @Mixin(LivingEntity.class)
    public abstract static class FallDamageMixin {
        @Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
        private void localassist$cancelFallDamage(double fallDistance, float multiplier,
                                                   DamageSource source,
                                                   CallbackInfoReturnable<Boolean> cir) {
            if ((Object) this instanceof LocalPlayer && MovementExtras.isNoFallEnabled()) {
                cir.setReturnValue(Boolean.TRUE);
            }
        }
    }

    /** Replaces the normal 0.6-block step limit with a one-block local-player limit. */
    @Mixin(LivingEntity.class)
    public abstract static class StepMixin {
        @Inject(method = "maxUpStep", at = @At("RETURN"), cancellable = true)
        private void localassist$increaseStepHeight(CallbackInfoReturnable<Float> cir) {
            if ((Object) this instanceof LocalPlayer && MovementExtras.isStepEnabled()) {
                cir.setReturnValue(Math.max(cir.getReturnValue(), 1.0f));
            }
        }
    }

    /** Reports grounded movement while No Fall is active, where the server accepts client flags. */
    @Mixin(ServerboundMovePlayerPacket.class)
    public abstract static class GroundPacketMixin {
        @Shadow @Final @Mutable private boolean onGround;

        @Inject(method = "<init>", at = @At("TAIL"))
        private void localassist$reportGrounded(CallbackInfo ci) {
            Minecraft client = Minecraft.getInstance();
            if (MovementExtras.isNoFallEnabled() && client.player != null) {
                onGround = true;
            }
        }
    }

    /** Clips the actual movement vector before the local player performs collision resolution. */
    @Mixin(LocalPlayer.class)
    public abstract static class SafeWalkMixin {
        @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true, ordinal = 0)
        private Vec3 localassist$clipMovementAtEdges(Vec3 requested) {
            return MovementExtras.clipAtUnsupportedEdges((LocalPlayer) (Object) this, requested);
        }
    }
}
