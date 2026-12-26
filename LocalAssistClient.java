package dev.carmine.localassist.client;

import dev.carmine.localassist.client.gui.ClickGuiScreen;
import dev.carmine.localassist.client.module.ModuleManager;
import dev.carmine.localassist.client.module.combat.CombatModules;
import dev.carmine.localassist.client.module.esp.BlockEspModule;
import dev.carmine.localassist.client.module.movement.MovementExtras;
import dev.carmine.localassist.client.module.target.TargetAssist;
import dev.carmine.localassist.client.module.utility.AutoToolModule;
import dev.carmine.localassist.client.module.utility.FreecamModule;
import dev.carmine.localassist.client.module.utility.FullbrightModule;
import dev.carmine.localassist.client.module.utility.XRayModule;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class LocalAssistClient implements ClientModInitializer {
    private KeyMapping guiKey;

    @Override
    public void onInitializeClient() {
        BlockEspModule.register();
        MovementExtras.register();
        TargetAssist.register();
        CombatModules.register();
        FullbrightModule.register();
        FreecamModule.register();
        XRayModule.register();
        AutoToolModule.register();
        ModuleManager.load();
        guiKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.localassist.open_gui", InputConstants.Type.KEYBOARD,
                InputConstants.KEY_RSHIFT, KeyMapping.Category.MISC));
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.withDefaultNamespace("localassist_target_hud"),
                graphics -> TargetAssist.extractHud(Minecraft.getInstance(), graphics));
        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
    }

    private void onClientTick(Minecraft client) {
        while (guiKey.consumeClick()) {
            if (client.gui.screen() == null) client.setScreenAndShow(new ClickGuiScreen());
            else if (client.gui.screen() instanceof ClickGuiScreen) client.setScreenAndShow(null);
        }
        ModuleManager.tick(client);
        TargetAssist.tick(client);
        CombatModules.tick(client);
        FreecamModule.tick(client);
        XRayModule.tick(client);
        AutoToolModule.tick(client);
    }
}
