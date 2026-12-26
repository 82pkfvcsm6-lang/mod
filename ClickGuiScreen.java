package dev.carmine.localassist.client.gui;

import dev.carmine.localassist.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class ClickGuiScreen extends Screen {
    private ModuleManager.Category selected = ModuleManager.Category.MOVEMENT;
    private String search = "";
    private static final int PANEL_W = 520;
    private static final int PANEL_H = 350;
    private int panelX;
    private int panelY;

    public ClickGuiScreen() {
        super(Component.literal("LocalAssist"));
    }

    @Override
    protected void init() {
        panelX = (width - PANEL_W) / 2;
        panelY = (height - PANEL_H) / 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.fill(panelX, panelY, panelX + PANEL_W, panelY + PANEL_H, 0xF0121722);
        g.fill(panelX, panelY, panelX + PANEL_W, panelY + 42, 0xFF202A38);
        g.fill(panelX, panelY + 42, panelX + 136, panelY + PANEL_H - 36, 0xFF171E29);
        g.text(font, "LOCALASSIST", panelX + 18, panelY + 14, 0xFFF1F5F9);
        g.text(font, "Right Shift: close", panelX + PANEL_W - 136, panelY + 16, 0xFF9AA7B8);

        String query = search.toLowerCase(Locale.ROOT);
        g.fill(panelX + 156, panelY + 54, panelX + PANEL_W - 16, panelY + 79, 0xFF0F141C);
        g.text(font, query.isEmpty() ? "Search modules…" : "Search: " + search,
                panelX + 166, panelY + 63, 0xFFB7C4D3);

        int cy = panelY + 60;
        for (ModuleManager.Category category : ModuleManager.Category.values()) {
            boolean active = category == selected;
            g.fill(panelX + 10, cy - 5, panelX + 126, cy + 19,
                    active ? 0xFF29384A : 0xFF171E29);
            g.text(font, label(category), panelX + 20, cy + 2,
                    active ? 0xFFE5EEF8 : 0xFF9AA7B8);
            cy += 34;
        }

        int y = panelY + 92;
        for (ModuleManager.Module module : ModuleManager.all()) {
            if (module.category != selected) continue;
            if (!query.isEmpty() && !module.name.toLowerCase(Locale.ROOT).contains(query)
                    && !module.description.toLowerCase(Locale.ROOT).contains(query)) continue;
            if (y > panelY + PANEL_H - 82) break;
            g.fill(panelX + 156, y, panelX + PANEL_W - 16, y + 48,
                    module.enabled ? 0xFF20352E : 0xFF1B2430);
            g.text(font, module.name, panelX + 168, y + 8, 0xFFF1F5F9);
            g.text(font, clip(module.description, 46), panelX + 168, y + 25, 0xFF9AA7B8);
            int sx = panelX + PANEL_W - 66;
            g.fill(sx, y + 13, sx + 34, y + 31, module.enabled ? 0xFF36B37E : 0xFF536173);
            g.fill(module.enabled ? sx + 18 : sx + 2, y + 15,
                    module.enabled ? sx + 32 : sx + 16, y + 29, 0xFFFFFFFF);
            y += 56;
        }

        g.fill(panelX, panelY + PANEL_H - 36, panelX + PANEL_W, panelY + PANEL_H, 0xFF202A38);
        g.text(font, "Use only with friends on servers where everyone agrees.",
                panelX + 14, panelY + PANEL_H - 23, 0xFFE2B86B);
        g.text(font, "SAVE", panelX + PANEL_W - 103, panelY + PANEL_H - 23, 0xFFB8C7D8);
        g.text(font, "LOAD", panelX + PANEL_W - 53, panelY + PANEL_H - 23, 0xFFB8C7D8);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
        int x = (int) event.x();
        int y = (int) event.y();
        if (x >= panelX + 10 && x <= panelX + 126) {
            int index = (y - (panelY + 55)) / 34;
            if (index >= 0 && index < ModuleManager.Category.values().length) {
                selected = ModuleManager.Category.values()[index];
                search = "";
                return true;
            }
        }
        if (y >= panelY + PANEL_H - 36) {
            if (x >= panelX + PANEL_W - 112 && x < panelX + PANEL_W - 58) ModuleManager.save();
            else if (x >= panelX + PANEL_W - 60) ModuleManager.load();
            return true;
        }
        int rowY = panelY + 92;
        String query = search.toLowerCase(Locale.ROOT);
        for (ModuleManager.Module module : ModuleManager.all()) {
            if (module.category != selected) continue;
            if (!query.isEmpty() && !module.name.toLowerCase(Locale.ROOT).contains(query)
                    && !module.description.toLowerCase(Locale.ROOT).contains(query)) continue;
            if (y >= rowY && y < rowY + 48) {
                ModuleManager.toggle(module.id);
                return true;
            }
            rowY += 56;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        String input = event.codepointAsString();
        if (input != null && !input.isEmpty() && !Character.isISOControl(input.charAt(0)) && search.length() < 28) {
            search += input;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreenAndShow(null);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private static String label(ModuleManager.Category category) {
        return switch (category) {
            case MOVEMENT -> "Movement";
            case VISUAL -> "Visual";
            case COMBAT -> "Combat";
            case UTILITY -> "Utility";
        };
    }

    private static String clip(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}
