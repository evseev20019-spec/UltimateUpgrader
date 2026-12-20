
package com.example.ultimateupgrader;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;

public class UpgradeScreen extends HandledScreen<UpgradeScreenHandler> {

    public UpgradeScreen(
            UpgradeScreenHandler handler,
            PlayerInventory inventory,
            Text title
    ) {
        super(handler, inventory, title);

        backgroundWidth = 360;
        backgroundHeight = 224;
        playerInventoryTitleY = 112;
    }

    @Override
    protected void init() {
        super.init();

        int left = (width - backgroundWidth) / 2;
        int top = (height - backgroundHeight) / 2;

        addDrawableChild(
                ButtonWidget.builder(
                        Text.literal("30%"),
                        button -> client.interactionManager.clickButton(handler.syncId, 0)
                ).dimensions(left + 205, top + 88, 42, 20).build()
        );

        addDrawableChild(
                ButtonWidget.builder(
                        Text.literal("50%"),
                        button -> client.interactionManager.clickButton(handler.syncId, 1)
                ).dimensions(left + 250, top + 88, 42, 20).build()
        );

        addDrawableChild(
                ButtonWidget.builder(
                        Text.literal("70%"),
                        button -> client.interactionManager.clickButton(handler.syncId, 2)
                ).dimensions(left + 295, top + 88, 42, 20).build()
        );

        addDrawableChild(
                ButtonWidget.builder(
                        Text.translatable("screen.ultimate_upgrader.upgrade"),
                        button -> client.interactionManager.clickButton(handler.syncId, 3)
                ).dimensions(left + 105, top + 88, 96, 20).build()
        );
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

        context.fill(x, y, x + backgroundWidth, y + backgroundHeight, 0xF0181B29);

        context.fill(x + 8, y + 26, x + 160, y + 82, 0xFF22283A);
        context.fill(x + 200, y + 26, x + 352, y + 82, 0xFF22283A);
        context.fill(x + 166, y + 31, x + 194, y + 79, 0xFF111522);
        context.fill(x + 8, y + 116, x + 352, y + 222, 0xFF111522);

        context.drawBorder(x, y, backgroundWidth, backgroundHeight, 0xFF777E9B);
        context.drawBorder(x + 8, y + 26, 152, 56, 0xFF8A8054);
        context.drawBorder(x + 200, y + 26, 152, 56, 0xFF8A8054);

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.translatable("screen.ultimate_upgrader.title"),
                x + backgroundWidth / 2,
                y + 8,
                0xFFFFFFFF
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal(handler.getChance() + "%"),
                x + 180,
                y + 43,
                0xFFFF5555
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.translatable("screen.ultimate_upgrader.source"),
                x + 84,
                y + 17,
                0xFFE6E6E6
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.translatable("screen.ultimate_upgrader.target"),
                x + 276,
                y + 17,
                0xFFE6E6E6
        );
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
