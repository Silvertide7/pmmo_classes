package net.silvertide.pmmo_classes.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.client.keybindings.Keybindings;
import net.silvertide.pmmo_classes.data.PlayerClassProfile;
import net.silvertide.pmmo_classes.data.PrimaryClassSkill;
import net.silvertide.pmmo_classes.data.SubClassSkill;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows the player's classes as a card each, with a button on the card to give that class up.
 */
@OnlyIn(Dist.CLIENT)
public class ManageClassesScreen extends Screen {
    private static final ResourceLocation TEXTURE = PMMOClasses.id("textures/gui/gui_manage_classes_screen.png");
    private static final int WHITE = 0xFFFFFF;
    private static final int ASCENDED_CLASS_TEXT_COLOR = 0xE6F8FA;

    // The screen background, which grows with the number of cards. Its bottom edge is drawn separately.
    private static final int SCREEN_WIDTH = 146;
    private static final int MAX_SCREEN_HEIGHT = 106;
    private static final int SCREEN_HEIGHT_WITHOUT_CARDS = 30;
    private static final int BOTTOM_EDGE_TEXTURE_Y = 107;
    private static final int BOTTOM_EDGE_HEIGHT = 3;
    // The layout and the rule for ascended classes both assume at most two primary classes.
    private static final int MAX_CARDS_SHOWN = 2;

    // Everything except the background sits in a column of the texture starting here.
    private static final int WIDGET_TEXTURE_X = 147;

    private static final int CLOSE_BUTTON_X = 130;
    private static final int CLOSE_BUTTON_Y = 4;
    private static final int CLOSE_BUTTON_SIZE = 12;
    private static final int CLOSE_BUTTON_TEXTURE_Y = 26;
    private static final int CLOSE_BUTTON_HOVERED_TEXTURE_Y = 39;
    private static final int CLOSE_BUTTON_PRESSED_TEXTURE_Y = 52;

    private static final int ASCENDED_BANNER_WIDTH = 94;
    private static final int ASCENDED_BANNER_HEIGHT = 21;
    private static final int ASCENDED_BANNER_TEXTURE_X = 161;
    private static final int ASCENDED_BANNER_TEXTURE_Y = 27;
    private static final int ASCENDED_BANNER_EXTRA_SCREEN_HEIGHT = 20;

    private final Player player;
    private boolean isCloseButtonPressed = false;
    private PlayerClassProfile classProfile;
    private List<ClassCard> classCards;

    public ManageClassesScreen(Player player) {
        super(Component.empty());
        this.player = player;
        refreshClassCards();
    }

    /** Re-reads the player's classes. Called again once the server confirms a class was removed. */
    public void refreshClassCards() {
        this.classProfile = new PlayerClassProfile(player);
        this.classCards = new ArrayList<>();
        this.classProfile.getPrimaryClasses().forEach((primaryClass, experience) -> {
            SubClassSkill subClass = this.classProfile.findSubClassOf(primaryClass).orElse(null);
            this.classCards.add(new ClassCard(this.classCards.size(), primaryClass, PlayerClassProfile.levelOf(experience), subClass));
        });
    }

    // ---------------------------------------------------------------------------------------------
    // Rendering
    // ---------------------------------------------------------------------------------------------

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        try {
            super.render(guiGraphics, mouseX, mouseY, partialTicks);
        } catch (Exception exception) {
            // A broken screen must not take the whole game down with it.
            PMMOClasses.LOGGER.error("Closing the manage classes screen because it failed to render", exception);
            onClose();
        }
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(guiGraphics);
        renderScreenBackground(guiGraphics);
        renderTitle(guiGraphics);
        renderCloseButton(guiGraphics, mouseX, mouseY);

        if (classCards.isEmpty()) {
            renderNoClassesText(guiGraphics);
        } else {
            classCards.forEach(classCard -> classCard.render(guiGraphics, mouseX, mouseY));
            renderAscendedClassBanner(guiGraphics);
        }
    }

    private void renderScreenBackground(GuiGraphics guiGraphics) {
        int backgroundHeight = getBackgroundHeight();
        guiGraphics.blit(TEXTURE, getScreenStartX(), getScreenStartY(), 0, 0, SCREEN_WIDTH, backgroundHeight);
        guiGraphics.blit(TEXTURE, getScreenStartX(), getScreenStartY() + backgroundHeight, 0, BOTTOM_EDGE_TEXTURE_Y, SCREEN_WIDTH, BOTTOM_EDGE_HEIGHT);
    }

    private void renderTitle(GuiGraphics guiGraphics) {
        Component title = Component.translatable("pmmo_classes.screen.manage_classes.title");
        GUIUtil.drawScaledCenteredWordWrap(guiGraphics, 0.85F, this.font, title, getScreenCenterX(), getScreenStartY() + 8, 100, WHITE);
    }

    private void renderNoClassesText(GuiGraphics guiGraphics) {
        Component noClassesText = Component.translatable("pmmo_classes.screen.manage_classes.no_classes_text");
        GUIUtil.drawScaledCenteredWordWrap(guiGraphics, 0.7F, this.font, noClassesText, getScreenCenterX(), getScreenStartY() + getBackgroundHeight() / 2 + 5, 100, WHITE);
    }

    private void renderCloseButton(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int textureY = isCloseButtonPressed ? CLOSE_BUTTON_PRESSED_TEXTURE_Y
                : isHoveringCloseButton(mouseX, mouseY) ? CLOSE_BUTTON_HOVERED_TEXTURE_Y
                : CLOSE_BUTTON_TEXTURE_Y;
        guiGraphics.blit(TEXTURE, getScreenStartX() + CLOSE_BUTTON_X, getScreenStartY() + CLOSE_BUTTON_Y, WIDGET_TEXTURE_X, textureY, CLOSE_BUTTON_SIZE, CLOSE_BUTTON_SIZE);
    }

    private void renderAscendedClassBanner(GuiGraphics guiGraphics) {
        if (classProfile.getAscendedClass() == null) return;

        int bannerCenterY = getScreenStartY() + getBackgroundHeight() / 2 + 34;
        guiGraphics.blit(TEXTURE, getScreenCenterX() - ASCENDED_BANNER_WIDTH / 2, bannerCenterY - 10, ASCENDED_BANNER_TEXTURE_X, ASCENDED_BANNER_TEXTURE_Y, ASCENDED_BANNER_WIDTH, ASCENDED_BANNER_HEIGHT);
        GUIUtil.drawScaledCenteredWordWrap(guiGraphics, 0.75F, this.font, classProfile.getAscendedClass().getDisplayName(), getScreenCenterX(), bannerCenterY, 100, ASCENDED_CLASS_TEXT_COLOR);
    }

    // ---------------------------------------------------------------------------------------------
    // Layout
    // ---------------------------------------------------------------------------------------------

    private int getBackgroundHeight() {
        int cardsHeight = Math.min(classCards.size(), MAX_CARDS_SHOWN) * ClassCard.HEIGHT_WITH_GAP;
        int bannerHeight = classProfile.getAscendedClass() != null ? ASCENDED_BANNER_EXTRA_SCREEN_HEIGHT : 0;
        return Math.min(SCREEN_HEIGHT_WITHOUT_CARDS + cardsHeight + bannerHeight, MAX_SCREEN_HEIGHT);
    }

    private int getScreenStartX() {
        return (this.width - SCREEN_WIDTH) / 2;
    }

    private int getScreenStartY() {
        return (this.height - getBackgroundHeight()) / 2;
    }

    private int getScreenCenterX() {
        return getScreenStartX() + SCREEN_WIDTH / 2;
    }

    private boolean isHoveringCloseButton(double mouseX, double mouseY) {
        return GUIUtil.isHovering(getScreenStartX() + CLOSE_BUTTON_X, getScreenStartY() + CLOSE_BUTTON_Y, CLOSE_BUTTON_SIZE, CLOSE_BUTTON_SIZE, mouseX, mouseY);
    }

    // ---------------------------------------------------------------------------------------------
    // Input
    // ---------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isHoveringCloseButton(mouseX, mouseY)) {
            isCloseButtonPressed = true;
            return true;
        }
        classCards.forEach(classCard -> classCard.mouseClicked(mouseX, mouseY));
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (isCloseButtonPressed && isHoveringCloseButton(mouseX, mouseY)) {
            this.onClose();
            return true;
        }
        isCloseButtonPressed = false;
        // Copied because releasing over a delete button can open a screen that rebuilds the cards.
        List.copyOf(classCards).forEach(classCard -> classCard.mouseReleased(mouseX, mouseY));
        return super.mouseReleased(mouseX, mouseY, button);
    }

    // The key that opens the screen also closes it.
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == Keybindings.INSTANCE.openManageClassesKey.getKey().getValue()) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    /**
     * One primary class: its icon, name, subclass and level, plus a delete button shown while the
     * mouse is over the card.
     */
    private class ClassCard {
        private static final int FIRST_CARD_X = 17;
        private static final int FIRST_CARD_Y = 19;
        private static final int WIDTH = 108;
        private static final int HEIGHT = 25;
        private static final int HEIGHT_WITH_GAP = HEIGHT + 1;
        private static final int TEXTURE_Y = 0;

        private static final int ICON_OFFSET = 2;
        private static final int ICON_SIZE = 21;
        private static final int NAME_OFFSET_X = 28;
        private static final int NAME_OFFSET_Y = 5;
        private static final int SUBCLASS_NAME_OFFSET_Y = 13;
        private static final int LEVEL_OFFSET_X = 75;

        private static final int DELETE_BUTTON_X = 94;
        private static final int DELETE_BUTTON_Y = 2;
        private static final int DELETE_BUTTON_WIDTH = 12;
        private static final int DELETE_BUTTON_HEIGHT = 9;
        private static final int DELETE_BUTTON_TEXTURE_Y = 65;
        private static final int DELETE_BUTTON_HOVERED_TEXTURE_Y = 75;
        private static final int DELETE_BUTTON_PRESSED_TEXTURE_Y = 85;

        private final int positionInList;
        private final PrimaryClassSkill primaryClass;
        private final long level;
        private final @Nullable SubClassSkill subClass;
        private boolean isDeleteButtonPressed = false;

        ClassCard(int positionInList, PrimaryClassSkill primaryClass, long level, @Nullable SubClassSkill subClass) {
            this.positionInList = positionInList;
            this.primaryClass = primaryClass;
            this.level = level;
            this.subClass = subClass;
        }

        void render(GuiGraphics guiGraphics, int mouseX, int mouseY) {
            guiGraphics.blit(TEXTURE, getX(), getY(), WIDGET_TEXTURE_X, TEXTURE_Y, WIDTH, HEIGHT);
            renderIcon(guiGraphics);
            renderNames(guiGraphics);
            renderLevel(guiGraphics);
            renderDeleteButton(guiGraphics, mouseX, mouseY);
        }

        private void renderIcon(GuiGraphics guiGraphics) {
            // Using 1 for every texture measurement stretches the whole image over the slot, whatever its real size.
            primaryClass.getIcon(level).ifPresent(icon ->
                    guiGraphics.blit(icon, getX() + ICON_OFFSET, getY() + ICON_OFFSET, ICON_SIZE, ICON_SIZE, 0, 0, 1, 1, 1, 1));
        }

        private void renderNames(GuiGraphics guiGraphics) {
            GUIUtil.drawScaledString(guiGraphics, 0.7F, font, primaryClass.getDisplayName().getString(), getX() + NAME_OFFSET_X, getY() + NAME_OFFSET_Y, WHITE);
            if (subClass != null) {
                GUIUtil.drawScaledString(guiGraphics, 0.5F, font, subClass.getDisplayName().getString(), getX() + NAME_OFFSET_X, getY() + SUBCLASS_NAME_OFFSET_Y, WHITE);
            }
        }

        private void renderLevel(GuiGraphics guiGraphics) {
            Component levelText = Component.translatable("screen.text.pmmo_classes.manage.level", level);
            GUIUtil.drawScaledWordWrap(guiGraphics, 0.6F, font, levelText, getX() + LEVEL_OFFSET_X, getY() + NAME_OFFSET_Y, 40, WHITE);
        }

        private void renderDeleteButton(GuiGraphics guiGraphics, double mouseX, double mouseY) {
            boolean isHoveringCard = GUIUtil.isHovering(getX(), getY(), WIDTH, HEIGHT, mouseX, mouseY);
            if (!isHoveringCard) return;

            int textureY = isDeleteButtonPressed ? DELETE_BUTTON_PRESSED_TEXTURE_Y
                    : isHoveringDeleteButton(mouseX, mouseY) ? DELETE_BUTTON_HOVERED_TEXTURE_Y
                    : DELETE_BUTTON_TEXTURE_Y;
            guiGraphics.blit(TEXTURE, getX() + DELETE_BUTTON_X, getY() + DELETE_BUTTON_Y, WIDGET_TEXTURE_X, textureY, DELETE_BUTTON_WIDTH, DELETE_BUTTON_HEIGHT);
        }

        void mouseClicked(double mouseX, double mouseY) {
            if (isHoveringDeleteButton(mouseX, mouseY)) {
                isDeleteButtonPressed = true;
            }
        }

        void mouseReleased(double mouseX, double mouseY) {
            if (isDeleteButtonPressed && isHoveringDeleteButton(mouseX, mouseY)) {
                Minecraft.getInstance().pushGuiLayer(new DeleteConfirmationScreen(ManageClassesScreen.this, primaryClass));
            }
            isDeleteButtonPressed = false;
        }

        private boolean isHoveringDeleteButton(double mouseX, double mouseY) {
            return GUIUtil.isHovering(getX() + DELETE_BUTTON_X, getY() + DELETE_BUTTON_Y, DELETE_BUTTON_WIDTH, DELETE_BUTTON_HEIGHT, mouseX, mouseY);
        }

        private int getX() {
            return getScreenStartX() + FIRST_CARD_X;
        }

        private int getY() {
            return getScreenStartY() + FIRST_CARD_Y + positionInList * HEIGHT_WITH_GAP;
        }
    }
}
