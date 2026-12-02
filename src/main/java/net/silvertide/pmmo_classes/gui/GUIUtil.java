package net.silvertide.pmmo_classes.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Drawing and hit-testing helpers shared by the mod's screens.
 */
public final class GUIUtil {
    private GUIUtil() {}

    // Clickable areas are one pixel more forgiving than what is drawn.
    private static final int HOVER_MARGIN = 1;

    public static boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        return mouseX >= x - HOVER_MARGIN && mouseX < x + width + HOVER_MARGIN
                && mouseY >= y - HOVER_MARGIN && mouseY < y + height + HOVER_MARGIN;
    }

    /** Draws text with its top left corner at the position. */
    public static void drawScaledString(GuiGraphics guiGraphics, float textScale, Font font, String text, int x, int y, int color) {
        if (text == null || text.isEmpty() || textScale == 0.0F) return;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(textScale, textScale, textScale);
        guiGraphics.drawString(font, text, (int) (x / textScale), (int) (y / textScale), color);
        guiGraphics.pose().popPose();
    }

    /** Draws wrapped text with its top left corner at the position. */
    public static void drawScaledWordWrap(GuiGraphics guiGraphics, float textScale, Font font, Component text, int x, int y, int lineWidth, int color) {
        if (text.getString().isEmpty()) return;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(textScale, textScale, textScale);
        guiGraphics.drawWordWrap(font, text, (int) (x / textScale), (int) (y / textScale), (int) (lineWidth / textScale), color);
        guiGraphics.pose().popPose();
    }

    /** Draws wrapped text with its first line centered on the position. */
    public static void drawScaledCenteredWordWrap(GuiGraphics guiGraphics, float textScale, Font font, Component text, int centerX, int centerY, int lineWidth, int color) {
        float firstLineWidth = Math.min(font.width(text) * textScale, lineWidth);
        float lineHeight = font.lineHeight * textScale;

        // A third of the line height, not half, is what looks centered with Minecraft's font.
        drawScaledWordWrap(guiGraphics, textScale, font, text, (int) (centerX - firstLineWidth / 2), (int) (centerY - lineHeight / 3), lineWidth, color);
    }
}
