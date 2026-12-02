package net.silvertide.pmmo_classes.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.silvertide.pmmo_classes.network.PacketHandler;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.data.PrimaryClassSkill;
import net.silvertide.pmmo_classes.network.server_packets.SB_RemoveClassSkill;
import org.jetbrains.annotations.NotNull;

/**
 * Asks the player to confirm giving up a class. It is layered on top of the manage classes screen.
 */
@OnlyIn(Dist.CLIENT)
public class DeleteConfirmationScreen extends Screen {
    private static final ResourceLocation TEXTURE = PMMOClasses.id("textures/gui/gui_delete_class_confirmation.png");
    private static final float TEXT_SCALE = 0.85F;
    private static final int WHITE = 0xFFFFFF;
    // Lifts this screen above the manage classes screen it is layered over.
    private static final float DEPTH_ABOVE_PARENT_SCREEN = 1000F;

    private static final int SCREEN_WIDTH = 146;
    private static final int SCREEN_HEIGHT = 64;

    private static final int BUTTON_Y = 46;
    private static final int BUTTON_WIDTH = 50;
    private static final int BUTTON_HEIGHT = 12;
    private static final int BUTTON_TEXTURE_X = 147;
    private static final int BUTTON_TEXTURE_Y = 0;
    private static final int BUTTON_HOVERED_TEXTURE_Y = 13;
    private static final int BUTTON_PRESSED_TEXTURE_Y = 26;
    // The two buttons sit side by side with equal gaps around and between them.
    private static final int BUTTON_GAP = (SCREEN_WIDTH - BUTTON_WIDTH * 2) / 3;
    private static final int CONFIRM_BUTTON_X = BUTTON_GAP;
    private static final int CANCEL_BUTTON_X = BUTTON_GAP * 2 + BUTTON_WIDTH;

    private final ManageClassesScreen manageClassesScreen;
    private final PrimaryClassSkill classToDelete;
    private boolean isConfirmButtonPressed = false;
    private boolean isCancelButtonPressed = false;

    protected DeleteConfirmationScreen(ManageClassesScreen manageClassesScreen, PrimaryClassSkill classToDelete) {
        super(Component.empty());
        this.manageClassesScreen = manageClassesScreen;
        this.classToDelete = classToDelete;
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        try {
            renderScreen(guiGraphics, mouseX, mouseY);
            super.render(guiGraphics, mouseX, mouseY, partialTicks);
        } catch (Exception exception) {
            // A broken screen must not take the whole game down with it.
            PMMOClasses.LOGGER.error("Closing the delete class confirmation because it failed to render", exception);
            onClose();
        }
    }

    private void renderScreen(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        renderBackground(guiGraphics);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0F, 0F, DEPTH_ABOVE_PARENT_SCREEN);

        guiGraphics.blit(TEXTURE, getScreenStartX(), getScreenStartY(), 0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        renderQuestion(guiGraphics);
        renderButton(guiGraphics, CONFIRM_BUTTON_X, "screen.button.pmmo_classes.confirmation.confirm", isConfirmButtonPressed, mouseX, mouseY);
        renderButton(guiGraphics, CANCEL_BUTTON_X, "screen.button.pmmo_classes.confirmation.cancel", isCancelButtonPressed, mouseX, mouseY);

        guiGraphics.pose().popPose();
    }

    private void renderQuestion(GuiGraphics guiGraphics) {
        Component question = Component.translatable("screen.text.pmmo_classes.confirmation.delete_text", classToDelete.getDisplayName());
        GUIUtil.drawScaledCenteredWordWrap(guiGraphics, TEXT_SCALE, this.font, question, getScreenStartX() + SCREEN_WIDTH / 2, getScreenStartY() + 18, SCREEN_WIDTH * 8 / 10, WHITE);
    }

    private void renderButton(GuiGraphics guiGraphics, int buttonX, String labelKey, boolean isPressed, int mouseX, int mouseY) {
        int x = getScreenStartX() + buttonX;
        int y = getScreenStartY() + BUTTON_Y;
        int textureY = isPressed ? BUTTON_PRESSED_TEXTURE_Y
                : isHoveringButton(buttonX, mouseX, mouseY) ? BUTTON_HOVERED_TEXTURE_Y
                : BUTTON_TEXTURE_Y;

        guiGraphics.blit(TEXTURE, x, y, BUTTON_TEXTURE_X, textureY, BUTTON_WIDTH, BUTTON_HEIGHT);
        GUIUtil.drawScaledCenteredWordWrap(guiGraphics, TEXT_SCALE, this.font, Component.translatable(labelKey), x + BUTTON_WIDTH / 2, y + BUTTON_HEIGHT / 2, BUTTON_WIDTH, WHITE);
    }

    private boolean isHoveringButton(int buttonX, double mouseX, double mouseY) {
        return GUIUtil.isHovering(getScreenStartX() + buttonX, getScreenStartY() + BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT, mouseX, mouseY);
    }

    private int getScreenStartX() {
        return (this.width - SCREEN_WIDTH) / 2;
    }

    private int getScreenStartY() {
        return (this.height - SCREEN_HEIGHT) / 2;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isHoveringButton(CONFIRM_BUTTON_X, mouseX, mouseY)) {
            isConfirmButtonPressed = true;
            return true;
        }
        if (isHoveringButton(CANCEL_BUTTON_X, mouseX, mouseY)) {
            isCancelButtonPressed = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (isConfirmButtonPressed && isHoveringButton(CONFIRM_BUTTON_X, mouseX, mouseY)) {
            // The server decides what is removed and answers with CB_ClassRemoved, which refreshes the cards again.
            PacketHandler.sendToServer(new SB_RemoveClassSkill(classToDelete.getSkillName()));
            this.onClose();
            return true;
        }
        if (isCancelButtonPressed && isHoveringButton(CANCEL_BUTTON_X, mouseX, mouseY)) {
            this.onClose();
            return true;
        }
        isConfirmButtonPressed = false;
        isCancelButtonPressed = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        super.onClose();
        this.manageClassesScreen.refreshClassCards();
    }
}
