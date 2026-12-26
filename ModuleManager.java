package dev.carmine.localassist.client.module;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.carmine.localassist.LocalAssist;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Modular client-side feature registry. */
public final class ModuleManager {
    public enum Category { MOVEMENT, VISUAL, COMBAT, UTILITY }

    public static final class Module {
        public final String id;
        public final String name;
        public final String description;
        public final Category category;
        public boolean enabled;

        private Module(String id, String name, String description, Category category) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.category = category;
        }
    }

    private static final Map<String, Module> MODULES = new LinkedHashMap<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("localassist.json");
    private static boolean prevFlight;
    private static boolean prevMayFly;
    private static boolean flightStateCaptured;
    private static Double prevGamma;
    private static boolean jumpWasDown;

    static {
        add("flight", "Flight", "Sets local flight ability flags; multiplayer servers may reject the change.", Category.MOVEMENT);
        add("speed", "Speed", "Increases horizontal movement while moving.", Category.MOVEMENT);
        add("high_jump", "High Jump", "Boosts a grounded jump.", Category.MOVEMENT);
        add("sprint", "Sprint", "Keeps sprint enabled while moving forward.", Category.MOVEMENT);
        add("fullbright", "Fullbright", "Raises local gamma while enabled.", Category.VISUAL);
    }

    private ModuleManager() { }

    private static void add(String id, String name, String description, Category category) {
        MODULES.put(id, new Module(id, name, description, category));
    }

    public static Module register(String id, String name, String description, Category category) {
        Module existing = MODULES.get(id);
        if (existing != null) return existing;
        Module module = new Module(id, name, description, category);
        MODULES.put(id, module);
        return module;
    }

    public static Iterable<Module> all() { return MODULES.values(); }

    public static boolean isEnabled(String id) {
        Module module = MODULES.get(id);
        return module != null && module.enabled;
    }

    public static void setEnabled(String id, boolean enabled) {
        Module module = MODULES.get(id);
        if (module != null && module.enabled != enabled) {
            module.enabled = enabled;
            save();
        }
    }

    public static void toggle(String id) {
        Module module = MODULES.get(id);
        if (module != null) {
            module.enabled = !module.enabled;
            save();
        }
    }

    public static void tick(Minecraft client) {
        if (client == null || client.player == null) return;

        LocalPlayer player = client.player;
        Module flight = MODULES.get("flight");
        Abilities abilities = player.getAbilities();
        if (flight.enabled) {
            if (!flightStateCaptured) {
                prevMayFly = abilities.mayfly;
                prevFlight = abilities.flying;
                flightStateCaptured = true;
            }
            abilities.mayfly = true;
            abilities.flying = true;
        } else if (flightStateCaptured) {
            restoreFlight(abilities);
        }

        if (MODULES.get("sprint").enabled && player.input != null && player.input.hasForwardImpulse()) {
            player.setSprinting(true);
        }

        if (MODULES.get("speed").enabled && player.input != null) {
            Vec2 move = player.input.getMoveVector();
            float strafe = move.x;
            float forward = move.y;
            if (forward != 0.0f || strafe != 0.0f) {
                double yaw = Math.toRadians(player.getYRot());
                double x = (-Math.sin(yaw) * forward + Math.cos(yaw) * strafe);
                double z = (Math.cos(yaw) * forward + Math.sin(yaw) * strafe);
                double length = Math.sqrt(x * x + z * z);
                if (length > 0.0) {
                    Vec3 velocity = player.getDeltaMovement();
                    double boost = player.onGround() ? 0.23 : 0.19;
                    player.setDeltaMovement(x / length * boost, velocity.y, z / length * boost);
                }
            }
        }

        boolean jumpDown = client.options.keyJump.isDown();
        if (MODULES.get("high_jump").enabled && jumpDown && !jumpWasDown && player.onGround()) {
            Vec3 velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x, 0.62, velocity.z);
        }
        jumpWasDown = jumpDown;

        Module fullbright = MODULES.get("fullbright");
        if (fullbright.enabled) {
            if (prevGamma == null) prevGamma = client.options.gamma().get();
            client.options.gamma().set(1.0);
        } else if (prevGamma != null) {
            client.options.gamma().set(prevGamma);
            prevGamma = null;
        }
    }

    private static void restoreTemporaryState(Minecraft client) {
        if (client.player != null) {
            Abilities abilities = client.player.getAbilities();
            if (flightStateCaptured) restoreFlight(abilities);
        }
        if (prevGamma != null && client.options != null) {
            client.options.gamma().set(prevGamma);
            prevGamma = null;
        }
    }

    private static void restoreFlight(Abilities abilities) {
        abilities.mayfly = prevMayFly;
        abilities.flying = prevFlight;
        flightStateCaptured = false;
    }

    public static void save() {
        JsonObject root = new JsonObject();
        JsonObject modules = new JsonObject();
        MODULES.values().forEach(module -> modules.addProperty(module.id, module.enabled));
        root.add("modules", modules);
        try {
            Files.createDirectories(CONFIG.getParent());
            Files.writeString(CONFIG, GSON.toJson(root));
        } catch (IOException e) {
            LocalAssist.LOGGER.error("Could not save LocalAssist config", e);
        }
    }

    public static void load() {
        if (!Files.exists(CONFIG)) return;
        try {
            JsonObject root = GSON.fromJson(Files.readString(CONFIG), JsonObject.class);
            if (root == null || !root.has("modules")) return;
            JsonObject modules = root.getAsJsonObject("modules");
            MODULES.values().forEach(module -> {
                if (modules.has(module.id)) module.enabled = modules.get(module.id).getAsBoolean();
            });
        } catch (Exception e) {
            LocalAssist.LOGGER.warn("Ignoring invalid LocalAssist config", e);
        }
    }
}
