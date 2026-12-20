package com.example.ultimateupgrader;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

public class UpgradeScreen extends HandledScreen<UpgradeScreenHandler> {
    private static final int BG = 0xF20C111D;
    private static final int PANEL = 0xFF192334;
    private static final int PANEL_LIGHT = 0xFF25364B;
    private static final int ACCENT = 0xFF58B7E8;
    private static final int MUTED = 0xFF9BAABD;
    private static final int GOLD = 0xFFFFC94A;
    private static final int WHITE = 0xFFF2F6FC;

    private static final String[] TYPES = {"Мечи", "Кирки", "Топоры", "Лопаты", "Мотыги"};
    private static final String[] MATERIALS = {"Дерево", "Камень", "Железо", "Алмаз", "Незерит"};

    public UpgradeScreen(UpgradeScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        backgroundWidth = 460;
        backgroundHeight = 300;
        playerInventoryTitleY = 208;
        titleX = 12;
        titleY = 8;
    }

    @Override
    protected void init() {
        super.init();
        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        addButton(x + 164, y + 119, 132, 20, "▲  УЛУЧШИТЬ", 9);
        String[] multipliers = {"x1", "x2", "x3", "x5", "x10", "x25"};
        for (int i = 0; i < multipliers.length; i++) {
            addButton(x + 164 + i * 22, y + 143, 21, 18, multipliers[i], i);
        }
        addButton(x + 164, y + 165, 42, 18, "30%", 6);
        addButton(x + 209, y + 165, 42, 18, "50%", 7);
        addButton(x + 254, y + 165, 42, 18, "70%", 8);
    }

    private void addButton(int x, int y, int w, int h, String label, int id) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b ->
                client.interactionManager.clickButton(handler.syncId, id)
        ).dimensions(x, y, w, h).build());
    }

    @Override
    protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        ctx.fill(x, y, x + 460, y + 300, BG);
        ctx.fill(x, y, x + 460, y + 27, 0xFF101927);
        ctx.fill(x + 7, y + 34, x + 151, y + 204, PANEL);
        ctx.fill(x + 309, y + 34, x + 453, y + 204, PANEL);
        ctx.fill(x + 158, y + 34, x + 302, y + 110, PANEL);
        ctx.fill(x + 158, y + 115, x + 302, y + 187, 0xFF111B2A);
        ctx.drawBorder(x + 7, y + 34, 144, 170, 0xFF34465D);
        ctx.drawBorder(x + 309, y + 34, 144, 170, 0xFF34465D);
        ctx.drawBorder(x + 158, y + 34, 144, 76, 0xFF34465D);

        ctx.drawText(textRenderer, "ULTIMATE UPGRADER", x + 12, y + 9, WHITE, false);
        ctx.drawText(textRenderer, "ИСХОДНЫЙ ПРЕДМЕТ", x + 15, y + 39, ACCENT, false);
        ctx.drawText(textRenderer, "ЖЕЛАЕМЫЙ ПРЕДМЕТ", x + 317, y + 39, ACCENT, false);
        ctx.drawText(textRenderer, "КАТАЛОГ", x + 15, y + 91, MUTED, false);
        ctx.drawText(textRenderer, "КАТАЛОГ", x + 317, y + 91, MUTED, false);

        drawCatalog(ctx, x + 15, y + 108, false);
        drawCatalog(ctx, x + 317, y + 108, true);

        // Two large preview areas
        ctx.fill(x + 48, y + 51, x + 110, y + 91, 0xFF0D1521);
        ctx.fill(x + 350, y + 51, x + 412, y + 91, 0xFF0D1521);
        ctx.drawBorder(x + 48, y + 51, 62, 40, 0xFF42566E);
        ctx.drawBorder(x + 350, y + 51, 62, 40, 0xFF42566E);
        ItemStack left = handler.getSlot(0).getStack();
        ItemStack right = handler.getSlot(1).getStack();
        if (!left.isEmpty()) ctx.drawItem(left, x + 70, y + 62);
        if (!right.isEmpty()) ctx.drawItem(right, x + 372, y + 62);

        // Compact gauge
        ctx.fill(x + 195, y + 44, x + 265, y + 100, 0xFF0B1421);
        ctx.drawBorder(x + 195, y + 44, 70, 56, 0xFF60738A);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("0.00%"), x + 230, y + 60, 0xFFFF5967);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ШАНС"), x + 230, y + 77, MUTED);

        ctx.drawText(textRenderer, "ИНВЕНТАРЬ", x + 149, y + 207, WHITE, false);
        ctx.fill(x + 145, y + 216, x + 315, y + 298, 0x66101A29);
    }

    private void drawCatalog(DrawContext ctx, int x, int y, boolean target) {
        for (int category = 0; category < 5; category++) {
            for (int tier = 0; tier < 5; tier++) {
                int cellX = x + category * 25;
                int cellY = y + tier * 18;
                ctx.fill(cellX, cellY, cellX + 23, cellY + 17, 0xFF101A28);
                ctx.drawBorder(cellX, cellY, 23, 17, 0xFF34465D);
                ItemStack stack = new ItemStack(UpgradeScreenHandler.getCatalogItem(category, tier));
                if (!stack.isEmpty()) ctx.drawItem(stack, cellX + 4, cellY + 1);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int x = (width - backgroundWidth) / 2;
            int y = (height - backgroundHeight) / 2;
            int localX = (int) mouseX - x;
            int localY = (int) mouseY - y;
            if (localY >= 108 && localY < 198) {
                int tier = (localY - 108) / 18;
                if (tier >= 0 && tier < 5) {
                    if (localX >= 15 && localX < 140) {
                        int category = (localX - 15) / 25;
                        client.interactionManager.clickButton(handler.syncId, 10 + category * 5 + tier);
                        return true;
                    }
                    if (localX >= 317 && localX < 442) {
                        int category = (localX - 317) / 25;
                        client.interactionManager.clickButton(handler.syncId, 40 + category * 5 + tier);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        super.render(context, mouseX, mouseY, delta);
        drawMouseoverTooltip(context, mouseX, mouseY);
    }
}
