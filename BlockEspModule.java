package dev.carmine.localassist.client.module.esp;

import dev.carmine.localassist.client.module.ModuleManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Client-only nearby container and utility-block ESP.
 *
 * <p>Integration: call {@link #register()} once from the client initializer. This registers the
 * feature in {@link ModuleManager}, refreshes the nearby-block snapshot from the client tick event,
 * and submits colored gizmos from Fabric's {@code BEFORE_GIZMOS} level-render event. No edits to
 * the shared module manager or render loop are required.</p>
 *
 * <p>Category enable/color and label/tracer settings are exposed as static methods for a settings
 * screen or config layer. Scanning is limited to loaded chunks within a nearby radius and is
 * throttled to once every ten client ticks.</p>
 */
public final class BlockEspModule {
    public static final String MODULE_ID = "block_esp";
    private static final int SCAN_INTERVAL_TICKS = 10;
    private static final int VERTICAL_SCAN_RADIUS = 16;
    private static final int TARGET_LIMIT = 256;
    private static final int DEFAULT_SCAN_RADIUS = 32;
    private static final int MIN_SCAN_RADIUS = 8;
    private static final int MAX_SCAN_RADIUS = 64;

    public enum Category {
        CHESTS("Chests", 0xFFFFB347),
        HOPPERS("Hoppers", 0xFFB5B5B5),
        SHULKERS("Shulker Boxes", 0xFFB266FF),
        ENDER_CHESTS("Ender Chests", 0xFF42D5FF),
        PISTONS("Pistons", 0xFF66D17A),
        DISPENSERS("Dispensers", 0xFFFF6B6B),
        DROPPERS("Droppers", 0xFFFFA45B),
        FURNACES("Furnaces", 0xFFFF8844),
        BARRELS("Barrels", 0xFFD0A66A);

        private final String displayName;
        private final CategorySettings settings;

        Category(String displayName, int argb) {
            this.displayName = displayName;
            this.settings = new CategorySettings(argb);
        }

        public String displayName() {
            return displayName;
        }
    }

    private static final class CategorySettings {
        private volatile boolean enabled = true;
        private volatile int argb;
        private volatile GizmoStyle style;

        private CategorySettings(int argb) {
            setColor(argb);
        }

        private void setColor(int color) {
            argb = color;
            style = GizmoStyle.strokeAndFill(color, 2.0F, withAlpha(color, 0x38));
        }
    }

    private record Target(BlockPos pos, Category category, String blockName, float distance) { }

    private static volatile List<Target> targets = List.of();
    private static volatile boolean tracersEnabled = true;
    private static volatile boolean namesEnabled = true;
    private static volatile boolean distancesEnabled = true;
    private static volatile int scanRadius = DEFAULT_SCAN_RADIUS;
    private static volatile boolean scanRequested = true;

    private static boolean registered;
    private static int ticksUntilScan;
    private static ClientLevel scannedLevel;

    private BlockEspModule() { }

    /** Registers the module row and the Fabric tick/render callbacks; safe to call more than once. */
    public static synchronized void register() {
        if (registered) return;

        ModuleManager.register(
                MODULE_ID,
                "Block ESP",
                "Shows nearby chests, shulkers, storage and utility blocks with colored boxes and labels.",
                ModuleManager.Category.VISUAL
        );
        ClientTickEvents.END_CLIENT_TICK.register(BlockEspModule::tick);
        LevelRenderEvents.BEFORE_GIZMOS.register(BlockEspModule::render);
        registered = true;
    }

    public static boolean isEnabled() {
        return ModuleManager.isEnabled(MODULE_ID);
    }

    public static void setEnabled(boolean enabled) {
        ModuleManager.setEnabled(MODULE_ID, enabled);
        scanRequested = true;
        if (!enabled) targets = List.of();
    }

    /** Tick hook for optional explicit integration; already registered by {@link #register()}. */
    public static void tick(Minecraft client) {
        if (!isEnabled()) {
            if (!targets.isEmpty()) targets = List.of();
            return;
        }
        if (client == null || client.level == null || client.player == null) {
            targets = List.of();
            scannedLevel = null;
            ticksUntilScan = 0;
            return;
        }

        if (client.level != scannedLevel) {
            scannedLevel = client.level;
            scanRequested = true;
            ticksUntilScan = 0;
        }
        if (!scanRequested && --ticksUntilScan > 0) return;

        scanRequested = false;
        ticksUntilScan = SCAN_INTERVAL_TICKS;
        targets = scan(client.level, client.player);
    }

    private static List<Target> scan(ClientLevel level, LocalPlayer player) {
        int radius = scanRadius;
        int radiusSquared = radius * radius;
        int centerX = player.getBlockX();
        int centerY = player.getBlockY();
        int centerZ = player.getBlockZ();
        int minY = centerY - VERTICAL_SCAN_RADIUS;
        int maxY = centerY + VERTICAL_SCAN_RADIUS;
        Vec3 playerPos = player.position();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        List<Target> found = new ArrayList<>();

        for (int x = centerX - radius; x <= centerX + radius; x++) {
            int dx = x - centerX;
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                int dz = z - centerZ;
                if (dx * dx + dz * dz > radiusSquared) continue;

                // hasChunkAt only tests the chunk cache; it does not request or load a chunk.
                cursor.set(x, centerY, z);
                if (!level.hasChunkAt(cursor)) continue;

                for (int y = minY; y <= maxY; y++) {
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    Category category = categoryFor(state.getBlock());
                    if (category == null || !category.settings.enabled) continue;

                    BlockPos pos = cursor.immutable();
                    double bx = x + 0.5 - playerPos.x;
                    double by = y + 0.5 - playerPos.y;
                    double bz = z + 0.5 - playerPos.z;
                    double distanceSquared = bx * bx + by * by + bz * bz;
                    if (distanceSquared > radiusSquared) continue;

                    found.add(new Target(pos, category, state.getBlock().getName().getString(),
                            (float) Math.sqrt(distanceSquared)));
                }
            }
        }

        found.sort(Comparator.comparingDouble(Target::distance));
        if (found.size() > TARGET_LIMIT) {
            found.subList(TARGET_LIMIT, found.size()).clear();
        }
        return List.copyOf(found);
    }

    private static Category categoryFor(Block block) {
        if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST) return Category.CHESTS;
        if (block == Blocks.HOPPER) return Category.HOPPERS;
        if (block instanceof ShulkerBoxBlock) return Category.SHULKERS;
        if (block == Blocks.ENDER_CHEST) return Category.ENDER_CHESTS;
        if (block == Blocks.PISTON || block == Blocks.STICKY_PISTON) return Category.PISTONS;
        if (block == Blocks.DISPENSER) return Category.DISPENSERS;
        if (block == Blocks.DROPPER) return Category.DROPPERS;
        if (block == Blocks.FURNACE || block == Blocks.BLAST_FURNACE || block == Blocks.SMOKER) {
            return Category.FURNACES;
        }
        if (block == Blocks.BARREL) return Category.BARRELS;
        return null;
    }

    private static void render(net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext context) {
        if (!isEnabled()) return;
        List<Target> snapshot = targets;
        if (snapshot.isEmpty()) return;

        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;
        Vec3 eye = player.getEyePosition();

        for (Target target : snapshot) {
            CategorySettings settings = target.category().settings;
            if (!settings.enabled) continue;

            BlockPos pos = target.pos();
            Gizmos.cuboid(pos, settings.style).setAlwaysOnTop();

            if (tracersEnabled) {
                Vec3 center = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                Gizmos.line(eye, center, settings.argb, 1.5F).setAlwaysOnTop();
            }

            if (namesEnabled || distancesEnabled) {
                String label;
                if (namesEnabled && distancesEnabled) {
                    label = target.blockName() + "  " + String.format(Locale.ROOT, "%.1fm", target.distance());
                } else if (namesEnabled) {
                    label = target.blockName();
                } else {
                    label = String.format(Locale.ROOT, "%.1fm", target.distance());
                }
                Gizmos.billboardTextOverBlock(label, pos, 0, 0xFFFFFFFF, 1.0F);
            }
        }
    }

    public static boolean isCategoryEnabled(Category category) {
        return requireCategory(category).settings.enabled;
    }

    public static void setCategoryEnabled(Category category, boolean enabled) {
        requireCategory(category).settings.enabled = enabled;
        scanRequested = true;
    }

    /** Returns the category's ARGB box/tracer color. */
    public static int getColor(Category category) {
        return requireCategory(category).settings.argb;
    }

    /** Sets a category's ARGB box/tracer color, for example {@code 0xFFFFAA33}. */
    public static void setColor(Category category, int argb) {
        requireCategory(category).settings.setColor(argb);
    }

    public static boolean areTracersEnabled() {
        return tracersEnabled;
    }

    public static void setTracersEnabled(boolean enabled) {
        tracersEnabled = enabled;
    }

    public static boolean areNamesEnabled() {
        return namesEnabled;
    }

    public static void setNamesEnabled(boolean enabled) {
        namesEnabled = enabled;
    }

    public static boolean areDistancesEnabled() {
        return distancesEnabled;
    }

    public static void setDistancesEnabled(boolean enabled) {
        distancesEnabled = enabled;
    }

    public static int getScanRadius() {
        return scanRadius;
    }

    /** Sets the horizontal search radius in blocks; the scan extends 16 blocks above/below the player. */
    public static void setScanRadius(int blocks) {
        scanRadius = Math.max(MIN_SCAN_RADIUS, Math.min(MAX_SCAN_RADIUS, blocks));
        scanRequested = true;
    }

    private static CategorySettings requireCategory(Category category) {
        if (category == null) throw new IllegalArgumentException("category cannot be null");
        return category.settings;
    }

    private static int withAlpha(int argb, int alpha) {
        return (argb & 0x00FFFFFF) | (alpha << 24);
    }
}
