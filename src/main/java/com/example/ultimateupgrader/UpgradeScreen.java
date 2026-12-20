
package com.example.ultimateupgrader;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;

public class UpgradeScreen extends HandledScreen<UpgradeScreenHandler> {

    private static final int BG = 0xFF111522;
    private static final int PANEL = 0xFF202638;
    private static final int GOLD = 0xFF82784F;
    private static final int WHITE = 0xFFE7E7EA;
    private static final int RED = 0xFFFF414D;

    public UpgradeScreen(
            UpgradeScreenHandler handler,
            PlayerInventory inventory,
            Text title
    ) {
        super(handler, inventory, title);

        backgroundWidth = 512;
        backgroundHeight = 420;
        playerInventoryTitleY = 270;
        titleX = 0;
        titleY = 0;
    }

    @Override
    protected void init() {
        super.init();

        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        // Chance buttons
        addDrawableChild(ButtonWidget.builder(
                Text.literal("30%"),
                b -> client.interactionManager.clickButton(handler.syncId, 0)
        ).dimensions(x + 385, y + 215, 39, 27).build());

        addDrawableChild(ButtonWidget.builder(
                Text.literal("50%"),
                b -> client.interactionManager.clickButton(handler.syncId, 1)
        ).dimensions(x + 426, y + 215, 39, 27).build());

        addDrawableChild(ButtonWidget.builder(
                Text.literal("70%"),
                b -> client.interactionManager.clickButton(handler.syncId, 2)
        ).dimensions(x + 467, y + 215, 39, 27).build());

        // Upgrade button
        addDrawableChild(ButtonWidget.builder(
                Text.literal("⚒ ПРОКАЧАТЬ"),
                b -> client.interactionManager.clickButton(handler.syncId, 3)
        ).dimensions(x + 12, y + 215, 355, 27).build());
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

        // Main background
        context.fill(x, y, x + 512, y + 420, BG);

        // Side panels
        context.fill(x + 12, y + 38, x + 160, y + 188, PANEL);
        context.fill(x + 352, y + 38, x + 500, y + 188, PANEL);

        // Hexagon pattern
        drawHexPattern(context, x + 12, y + 38, 148, 150);
        drawHexPattern(context, x + 352, y + 38, 148, 150);

        context.drawBorder(x + 12, y + 38, 148, 150, GOLD);
        context.drawBorder(x + 352, y + 38, 148, 150, GOLD);

        // Central circular gauge
        drawGauge(context, x + 256, y + 112);

        // Main title
        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.translatable("screen.ultimate_upgrader.title"),
                x + 256,
                y + 7,
                WHITE
        );

        // Left panel text
        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("Выбери"),
                x + 86,
                y + 116,
                WHITE
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("предмет для"),
                x + 86,
                y + 132,
                WHITE
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("апгрейда"),
                x + 86,
                y + 148,
                WHITE
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("Перетащи из"),
                x + 86,
                y + 168,
                0xFFAAAAAA
        );

        // Right panel text
        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("Выбери"),
                x + 426,
                y + 116,
                WHITE
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("желаемый"),
                x + 426,
                y + 132,
                WHITE
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("предмет"),
                x + 426,
                y + 148,
                WHITE
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("Нажми, чтобы"),
                x + 426,
                y + 168,
                0xFFAAAAAA
        );

        // Inventory title
        context.drawText(
                textRenderer,
                Text.translatable("container.inventory"),
                x + 108,
                y + 270,
                WHITE,
                false
        );
    }

    private void drawGauge(DrawContext context, int centerX, int centerY) {

        // Outer ticks
        for (int i = 0; i < 64; i++) {
            double angle = Math.PI * 2 * i / 64.0 - Math.PI / 2;

            int radius = 82;
            int px = centerX + (int) (Math.cos(angle) * radius);
            int py = centerY + (int) (Math.sin(angle) * radius);

            context.fill(px - 1, py - 3, px + 2, py + 4, 0xFF555B78);
        }

        // Ring
        for (int i = 0; i < 120; i++) {
            double angle = Math.PI * 2 * i / 120.0;

            int px = centerX + (int) (Math.cos(angle) * 67);
            int py = centerY + (int) (Math.sin(angle) * 67);

            context.fill(px - 2, py - 2, px + 3, py + 3, 0xFF293246);
        }

        // Inner circle
        context.fill(
                centerX - 57,
                centerY - 57,
                centerX + 57,
                centerY + 57,
                0xFF101522
        );

        // Pointer
        context.fill(
                centerX - 2,
                centerY - 91,
                centerX + 2,
                centerY - 63,
                0xFFFFD64A
        );

        // Percentage
        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("50.00%"),
                centerX,
                centerY - 9,
                RED
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("шанс"),
                centerX,
                centerY + 13,
                0xFFB7B8C5
        );
    }

    private void drawHexPattern(
            DrawContext context,
            int x,
            int y,
            int width,
            int height
    ) {
        for (int row = -1; row < 5; row++) {
            for (int col = -1; col < 6; col++) {

                int hx = x + col * 34 + (row % 2) * 17;
                int hy = y + row * 39;

                int color = 0xFF665E43;

                line(context, hx + 9, hy, hx + 25, hy, color);
                line(context, hx + 25, hy, hx + 34, hy + 15, color);
                line(context, hx + 34, hy + 15, hx + 25, hy + 30, color);
                line(context, hx + 25, hy + 30, hx + 9, hy + 30, color);
                line(context, hx + 9, hy + 30, hx, hy + 15, color);
                line(context, hx, hy + 15, hx + 9, hy, color);
            }
        }
    }

    private void line(
            DrawContext context,
            int x1,
            int y1,
            int x2,
            int y2,
            int color
    ) {
        int steps = Math.max(
                Math.abs(x2 - x1),
                Math.abs(y2 - y1)
        );

        for (int i = 0; i <= steps; i++) {
            int px = x1 + (x2 - x1) * i / Math.max(1, steps);
            int py = y1 + (y2 - y1) * i / Math.max(1, steps);

            context.fill(px, py, px + 1, py + 1, color);
        }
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
