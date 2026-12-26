package dev.carmine.localassist.client.module.utility;

import dev.carmine.localassist.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Detached local camera. Call {@link #tick(Minecraft)} from END_CLIENT_TICK and register
 * {@link FreecamPositionMixin} in the client mixin list to suppress player position packets.
 */
public final class FreecamModule {
    public static final String ID = "freecam";
    private static Marker camera;
    private static double anchorX;
    private static double anchorY;
    private static double anchorZ;
    private static float anchorYaw;
    private static float anchorPitch;

    private FreecamModule() { }

    public static void register() {
        ModuleManager.register(ID, "Freecam", "Moves a detached local camera without moving the player on the server.",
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

    /** Call once at END_CLIENT_TICK. Register FreecamPositionMixin or server sync is not suppressed. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void tick(Minecraft client) {
        if (client == null) return;
        LocalPlayer player = client.player;
        // Keep the marker until a player exists again so the camera can be restored safely after
        // disconnect/world-loading transitions; do not leave Minecraft pointing at a stale camera.
        if (player == null) return;
        if (!isEnabled() || client.level == null) {
            stop(client, player);
            return;
        }

        if (camera == null || camera.level() != client.level) {
            stop(client, player);
            anchorX = player.getX();
            anchorY = player.getY();
            anchorZ = player.getZ();
            anchorYaw = player.getYRot();
            anchorPitch = player.getXRot();
            EntityType markerType = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("marker"));
            if (markerType == null) return;
            camera = new Marker(markerType, client.level);
            camera.setPos(anchorX, anchorY, anchorZ);
            camera.setYRot(anchorYaw);
            camera.setXRot(anchorPitch);
            camera.setYHeadRot(anchorYaw);
            client.setCameraEntity(camera);
        }

        Vec2 input = player.input == null ? Vec2.ZERO : player.input.getMoveVector();
        double forward = input.y;
        double strafe = input.x;
        double yaw = Math.toRadians(camera.getYRot());
        double moveX = -Math.sin(yaw) * forward + Math.cos(yaw) * strafe;
        double moveZ = Math.cos(yaw) * forward + Math.sin(yaw) * strafe;
        double length = Math.sqrt(moveX * moveX + moveZ * moveZ);
        double speed = client.options.keySprint.isDown() ? 1.15 : 0.32;
        if (length > 1.0) {
            moveX /= length;
            moveZ /= length;
        }
        double moveY = (client.options.keyJump.isDown() ? 1.0 : 0.0)
                - (client.options.keyShift.isDown() ? 1.0 : 0.0);
        Vec3 next = camera.position().add(moveX * speed, moveY * speed, moveZ * speed);
        camera.setPos(next);

        // Vanilla input still ticks the player locally. Pin it to the launch point and orientation;
        // FreecamPositionMixin prevents those transient local changes from being sent to the server.
        player.setPos(anchorX, anchorY, anchorZ);
        player.setDeltaMovement(0.0, 0.0, 0.0);
        player.setYRot(anchorYaw);
        player.setXRot(anchorPitch);
        player.setYHeadRot(anchorYaw);
        player.setYBodyRot(anchorYaw);
    }

    /** Used by FreecamPositionMixin; false until the detached camera has been installed. */
    public static boolean suppressPlayerPositionSync() {
        return isEnabled() && camera != null;
    }

    private static void stop(Minecraft client, LocalPlayer player) {
        if (camera == null) return;
        // Only restore the saved position if it belongs to the player's current world.
        if (camera.level() == player.level()) {
            player.setPos(anchorX, anchorY, anchorZ);
            player.setDeltaMovement(0.0, 0.0, 0.0);
            player.setYRot(anchorYaw);
            player.setXRot(anchorPitch);
            player.setYHeadRot(anchorYaw);
            player.setYBodyRot(anchorYaw);
        }
        if (client.getCameraEntity() == camera) client.setCameraEntity(player);
        camera = null;
    }
}
