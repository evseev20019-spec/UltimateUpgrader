
package com.example.ultimateupgrader;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;

public class UpgradeScreen extends HandledScreen<UpgradeScreenHandler> {

    private int selectedChance = 50;
    private int selectedMultiplier = 1;

    private static final int BG = 0xFF111522;
    private static final int PANEL = 0xFF202638;
    private static final int GOLD = 0xFF82784F;
    private static final int WHITE = 0xFFE7E7EA;

    public UpgradeScreen(
            UpgradeScreenHandler handler,
            PlayerInventory inventory,
            Text title
    ) {
        super(handler, inventory, title);

        backgroundWidth = 340;
        backgroundHeight = 260;
        playerInventoryTitleY = 150;
        titleX = 0;
        titleY = 0;
    }

    @Override
    protected void init() {
        super.init();

        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        // Multipliers
        addDrawableChild(button(x + 112, y + 126, 30, "x2",
                () -> setMultiplier(2, 0)));

        addDrawableChild(button(x + 144, y + 126, 30, "x4",
                () -> setMultiplier(4, 1)));

        addDrawableChild(button(x + 176, y + 126, 30, "x8",
                () -> setMultiplier(8, 2)));

        // Chances
        addDrawableChild(button(x + 210, y + 126, 38, "30%",
                () -> setChance(30, 3)));

        addDrawableChild(button(x + 250, y + 126, 38, "50%",
                () -> setChance(50, 4)));

        addDrawableChild(button(x + 290, y + 126, 38, "70%",
                () -> setChance(70, 5)));

        // Upgrade
        addDrawableChild(button(x + 8, y + 126, 100, "ПРОКАЧАТЬ",
                () -> client.interactionManager.clickButton(handler.syncId, 6)));
    }

    private ButtonWidget button(
            int x,
            int y,
            int width,
            String text,
            Runnable action
    ) {
        return ButtonWidget.builder(
                Text.literal(text),
                b -> action.run()
        ).dimensions(x, y, width, 22).build();
    }

    private void setMultiplier(int value, int buttonId) {
        selectedMultiplier = value;
        client.interactionManager.clickButton(handler.syncId, buttonId);
    }

    private void setChance(int value, int buttonId) {
        selectedChance = value;
        client.interactionManager.clickButton(handler.syncId, buttonId);
    }

    @Override
    protected void drawBackground(
            DrawContext context,
            float delta,
            int mouseX,
            int mouseY
    ) {
        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        // Main panel
        context.fill(x, y, x + 340, y + 260, BG);

        // Side panels
        context.fill(x + 8, y + 32, x + 96, y + 112, PANEL);
        context.fill(x + 244, y + 32, x + 332, y + 112, PANEL);

        context.drawBorder(x + 8, y + 32, 88, 80, GOLD);
        context.drawBorder(x + 244, y + 32, 88, 80, GOLD);

        // Hexagon decoration - lightweight
        for (int i = 0; i < 3; i++) {
            int hx = x + 18 + i * 29;
            int hy = y + 48;

            drawHex(context, hx, hy, GOLD);
            drawHex(context, hx + 236, hy, GOLD);
        }

        // Gauge
        drawGauge(context, x + 170, y + 76);

        // Title
        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.translatable("screen.ultimate_upgrader.title"),
                x + 170,
                y + 8,
                WHITE
        );

        // Left slot hint
        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("ВЫБЕРИ ПРЕДМЕТ"),
                x + 52,
                y + 89,
                WHITE
        );

        // Right slot hint
        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("ВЫБЕРИ ЦЕЛЬ"),
                x + 288,
                y + 89,
                WHITE
        );

        // Gauge text
        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal(selectedChance + ".00%"),
                x + 170,
                y + 68,
                0xFFFF414D
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("ШАНС"),
                x + 170,
                y + 83,
                0xFFB7B8C5
        );

        // Inventory title
        context.drawText(
                textRenderer,
                Text.translatable("container.inventory"),
                x + 79,
                y + 150,
                WHITE,
                false
        );
    }

    private void drawGauge(
            DrawContext context,
            int cx,
            int cy
    ) {
        // Outer ring
        context.fill(cx - 43, cy - 43, cx + 43, cy + 43, 0xFF30394E);
        context.fill(cx - 37, cy - 37, cx + 37, cy + 37, BG);

        // Inner circle
        context.fill(cx - 30, cy - 30, cx + 30, cy + 30, 0xFF0B101B);

        // Pointer
        context.fill(cx - 1, cy - 48, cx + 2, cy - 34, 0xFFFFD64A);
    }

    private void drawHex(
            DrawContext context,
            int x,
            int y,
            int color
    ) {
        context.fill(x + 5, y, x + 17, y + 1, color);
        context.fill(x + 2, y + 1, x + 5, y + 4, color);
        context.fill(x + 17, y + 1, x + 20, y + 4, color);
        context.fill(x, y + 4, x + 2, y + 12, color);
        context.fill(x + 20, y + 4, x + 22, y + 12, color);
        context.fill(x + 2, y + 12, x + 5, y + 15, color);
        context.fill(x + 17, y + 12, x + 20, y + 15, color);
        context.fill(x + 5, y + 15, x + 17, y + 16, color);
    }

    @Override
    public void render(
            DrawContext context,
            int mouseX,
            int mouseY,
            float delta
    ) {
        renderBackground(context);
        super.render(context, mouseX, mouseY, delta);
        drawMouseoverTooltip(context, mouseX, mouseY);
    }
}
