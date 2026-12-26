package dev.carmine.localassist.client.module.combat;

import dev.carmine.localassist.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Configurable client-side entity interaction range adjustment. */
public final class Reach {
    public static final String ID = "reach";
    public static final double MIN_REACH = 1.0;
    public static final double MAX_REACH = 6.0;
    private static final double DEFAULT_REACH = 4.5;

    private static double reach = DEFAULT_REACH;
    private static LocalPlayer adjustedPlayer;
    private static AttributeInstance adjustedAttribute;
    private static double previousBaseValue;

    private Reach() { }

    public static double getReach() {
        return reach;
    }

    /** Sets the desired local interaction range in blocks; finite values are clamped. */
    public static void setReach(double value) {
        if (!Double.isFinite(value)) return;
        reach = Math.max(MIN_REACH, Math.min(MAX_REACH, value));
    }

    public static void tick(Minecraft client) {
        if (client == null || !ModuleManager.isEnabled(ID) || client.player == null) {
            restorePreviousValue();
            return;
        }

        LocalPlayer player = client.player;
        AttributeInstance attribute = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (attribute == null) {
            restorePreviousValue();
            return;
        }

        if (adjustedPlayer != player || adjustedAttribute != attribute) {
            restorePreviousValue();
            adjustedPlayer = player;
            adjustedAttribute = attribute;
            previousBaseValue = attribute.getBaseValue();
        }

        if (Double.compare(attribute.getBaseValue(), reach) != 0) {
            attribute.setBaseValue(reach);
        }
    }

    private static void restorePreviousValue() {
        if (adjustedAttribute != null) {
            adjustedAttribute.setBaseValue(previousBaseValue);
        }
        adjustedPlayer = null;
        adjustedAttribute = null;
    }
}
