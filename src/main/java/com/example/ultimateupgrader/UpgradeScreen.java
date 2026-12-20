package com.example.ultimateupgrader;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.List;

public class UpgradeScreen extends HandledScreen<UpgradeScreenHandler> {

    private static final int BG = 0xF20C111D;
    private static final int PANEL = 0xFF192334;
    private static final int ACCENT = 0xFF58B7E8;
    private static final int MUTED = 0xFF9BAABD;
    private static final int GOLD = 0xFFFFC94A;
    private static final int WHITE = 0xFFF2F6FC;

    private static final int ITEMS_PER_PAGE = 15;

    private int catalogPage;

    private int observedRollId;
    private long animationStart;

    private boolean animationSuccess;
    private boolean animating;

    public UpgradeScreen(
            UpgradeScreenHandler handler,
            PlayerInventory inventory,
            Text title
    ) {
        super(handler, inventory, title);

        backgroundWidth = 460;
        backgroundHeight = 300;

        playerInventoryTitleY = 150;
        titleX = 12;
        titleY = 8;

        observedRollId = handler.getRollId();
    }

    @Override
    protected void init() {
        super.init();

        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        // Предыдущая страница каталога
        addDrawableChild(
                ButtonWidget.builder(
                        Text.literal("◀"),
                        button -> {
                            catalogPage = Math.max(0, catalogPage - 1);
                        }
                ).dimensions(x + 318, y + 178, 34, 18).build()
        );

        // Следующая страница каталога
        addDrawableChild(
                ButtonWidget.builder(
                        Text.literal("▶"),
                        button -> {
                            int maxPage = Math.max(
                                    0,
                                    (UpgradeScreenHandler.getCatalog().size() - 1)
                                            / ITEMS_PER_PAGE
                            );

                            catalogPage = Math.min(
                                    maxPage,
                                    catalogPage + 1
                            );
                        }
                ).dimensions(x + 398, y + 178, 34, 18).build()
        );

        // Кнопка апгрейда
        addDrawableChild(
                ButtonWidget.builder(
                        Text.literal("УЛУЧШИТЬ"),
                        button -> {
                            if (client != null
                                    && client.interactionManager != null) {
                                client.interactionManager.clickButton(
                                        handler.syncId,
                                        0
                                );
                            }
                        }
                ).dimensions(x + 157, y + 126, 146, 22).build()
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

        // Основной фон
        context.fill(
                x,
                y,
                x + backgroundWidth,
                y + backgroundHeight,
                BG
        );

        // Верхняя панель
        context.fill(
                x,
                y,
                x + backgroundWidth,
                y + 27,
                0xFF101927
        );

        // Левая панель
        context.fill(
                x + 7,
                y + 34,
                x + 125,
                y + 112,
                PANEL
        );

        // Правая панель
        context.fill(
                x + 300,
                y + 34,
                x + 453,
                y + 204,
                PANEL
        );

        // Центральная панель
        context.fill(
                x + 140,
                y + 34,
                x + 290,
                y + 112,
                0xFF111B2A
        );

        context.fill(
                x + 140,
                y + 115,
                x + 290,
                y + 153,
                0xFF111B2A
        );

        // Рамки
        context.drawBorder(
                x + 7,
                y + 34,
                118,
                78,
                0xFF34465D
        );

        context.drawBorder(
                x + 300,
                y + 34,
                153,
                170,
                0xFF34465D
        );

        context.drawBorder(
                x + 140,
                y + 34,
                150,
                78,
                0xFF34465D
        );

        // Заголовки
        context.drawText(
                textRenderer,
                "ULTIMATE UPGRADER",
                x + 12,
                y + 9,
                WHITE,
                false
        );

        context.drawText(
                textRenderer,
                "ТВОЙ ПРЕДМЕТ",
                x + 15,
                y + 39,
                ACCENT,
                false
        );

        context.drawText(
                textRenderer,
                "ВЫБЕРИ ЦЕЛЬ",
                x + 310,
                y + 39,
                ACCENT,
                false
        );

        // Исходный предмет
        ItemStack input = handler.getSlot(0).getStack();

        if (!input.isEmpty()) {
            context.drawText(
                    textRenderer,
                    input.getName(),
                    x + 15,
                    y + 91,
                    WHITE,
                    false
            );
        } else {
            context.drawText(
                    textRenderer,
                    "Положи предмет в слот",
                    x + 15,
                    y + 91,
                    MUTED,
                    false
            );
        }

        // Целевой предмет
        ItemStack target = handler.getSlot(1).getStack();

        if (!target.isEmpty()) {
            context.drawText(
                    textRenderer,
                    target.getName(),
                    x + 145,
                    y + 98,
                    WHITE,
                    false
            );
        } else {
            context.drawText(
                    textRenderer,
                    "Награда не выбрана",
                    x + 145,
                    y + 98,
                    MUTED,
                    false
            );
        }

        // Колесо удачи
        drawWheel(
                context,
                x + 215,
                y + 72
        );

        // Шанс
        double chance = UpgradeScreenHandler.calculateChance(
                input,
                target
        );

        String chanceText = chance <= 0.0
                ? "—"
                : String.format(
                        java.util.Locale.ROOT,
                        "%.1f%%",
                        chance
                );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal(chanceText),
                x + 215,
                y + 61,
                chance >= 50 ? GOLD : 0xFFFF6875
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("ШАНС УСПЕХА"),
                x + 215,
                y + 78,
                MUTED
        );

        // Каталог
        context.drawText(
                textRenderer,
                "КАТАЛОГ ПРЕДМЕТОВ",
                x + 310,
                y + 53,
                WHITE,
                false
        );

        drawCatalog(
                context,
                x,
                y,
                mouseX,
                mouseY
        );

        // Инвентарь
        context.drawText(
                textRenderer,
                "ИНВЕНТАРЬ",
                x + 79,
                y + 150,
                WHITE,
                false
        );

        context.fill(
                x + 74,
                y + 160,
                x + 244,
                y + 298,
                0x33101A29
        );

        // Результат после вращения
        if (animating) {
            long elapsed = System.currentTimeMillis() - animationStart;

            if (elapsed >= 1800L) {
                animating = false;
            }
        }

        if (!animating && observedRollId > 0) {
            String result = animationSuccess
                    ? "УСПЕШНО!"
                    : "НЕУДАЧА";

            context.drawCenteredTextWithShadow(
                    textRenderer,
                    Text.literal(result),
                    x + 215,
                    y + 145,
                    animationSuccess
                            ? 0xFF66E58A
                            : 0xFFFF6875
            );
        }
    }

    private void drawCatalog(
            DrawContext context,
            int x,
            int y,
            int mouseX,
            int mouseY
    ) {
        List<Item> catalog = UpgradeScreenHandler.getCatalog();

        int start = catalogPage * ITEMS_PER_PAGE;

        for (int index = 0; index < ITEMS_PER_PAGE; index++) {
            int catalogIndex = start + index;

            int col = index % 5;
            int row = index / 5;

            int cellX = x + 310 + col * 28;
            int cellY = y + 70 + row * 34;

            context.fill(
                    cellX,
                    cellY,
                    cellX + 26,
                    cellY + 30,
                    0xFF101A28
            );

            context.drawBorder(
                    cellX,
                    cellY,
                    26,
                    30,
                    0xFF34465D
            );

            if (catalogIndex < catalog.size()) {
                ItemStack stack = new ItemStack(
                        catalog.get(catalogIndex)
                );

                context.drawItem(
                        stack,
                        cellX + 5,
                        cellY + 6
                );
            }
        }

        int maxPage = Math.max(
                0,
                (catalog.size() - 1) / ITEMS_PER_PAGE
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal(
                        (catalogPage + 1) + " / " + (maxPage + 1)
                ),
                x + 375,
                y + 183,
                MUTED
        );
    }

    private void drawWheel(
            DrawContext context,
            int cx,
            int cy
    ) {
        int radius = 34;

        double chance = UpgradeScreenHandler.calculateChance(
                handler.getSlot(0).getStack(),
                handler.getSlot(1).getStack()
        );

        int goldSegments = (int) Math.round(
                MathHelper.clamp(chance, 0.1, 90.0)
                        / 100.0 * 64.0
        );

        long elapsed = System.currentTimeMillis() - animationStart;

        double progress = animating
                ? MathHelper.clamp(elapsed / 1800.0, 0.0, 1.0)
                : 1.0;

        double finalAngle;

        if (animationSuccess) {
            finalAngle = -Math.PI / 2.0
                    + (goldSegments / 64.0 * Math.PI * 2.0) / 2.0;
        } else {
            finalAngle = -Math.PI / 2.0 + Math.PI;
        }

        double angle = animating
                ? -Math.PI / 2.0
                    + (Math.PI * 2.0 * 5.0 * (1.0 - progress))
                    + finalAngle * progress
                : finalAngle;

        // Внешний круг
        context.fill(
                cx - radius - 5,
                cy - radius - 5,
                cx + radius + 5,
                cy + radius + 5,
                0xFF34465D
        );

        // Внутренняя область
        context.fill(
                cx - radius,
                cy - radius,
                cx + radius,
                cy + radius,
                0xFF0B1421
        );

        // Сегменты колеса
        for (int i = 0; i < 64; i++) {
            double a = -Math.PI / 2.0
                    + i * (Math.PI * 2.0 / 64.0);

            int px = cx + (int) Math.round(
                    Math.cos(a) * radius
            );

            int py = cy + (int) Math.round(
                    Math.sin(a) * radius
            );

            int color = i < goldSegments
                    ? GOLD
                    : 0xFF52647A;

            context.fill(
                    px - 2,
                    py - 2,
                    px + 2,
                    py + 2,
                    color
            );
        }

        // Указатель
        int pointerX = cx + (int) Math.round(
                Math.cos(angle) * (radius + 7)
        );

        int pointerY = cy + (int) Math.round(
                Math.sin(angle) * (radius + 7)
        );

        context.fill(
                pointerX - 3,
                pointerY - 3,
                pointerX + 3,
                pointerY + 3,
                WHITE
        );

        // Центр колеса
        context.fill(
                cx - 9,
                cy - 9,
                cx + 9,
                cy + 9,
                0xFF192334
        );

        context.drawBorder(
                cx - 9,
                cy - 9,
                18,
                18,
                GOLD
        );
    }

    @Override
    public boolean mouseClicked(
            double mouseX,
            double mouseY,
            int button
    ) {
        if (button == 0) {
            int x = (width - backgroundWidth) / 2;
            int y = (height - backgroundHeight) / 2;

            int localX = (int) mouseX - x;
            int localY = (int) mouseY - y;

            if (localX >= 310
                    && localX < 450
                    && localY >= 70
                    && localY < 172) {

                int col = (localX - 310) / 28;
                int row = (localY - 70) / 34;

                if (col >= 0 && col < 5
                        && row >= 0 && row < 3) {

                    int index = catalogPage * ITEMS_PER_PAGE
                            + row * 5 + col;

                    List<Item> catalog =
                            UpgradeScreenHandler.getCatalog();

                    if (index < catalog.size()
                            && client != null
                            && client.interactionManager != null) {

                        int rawId =
                                net.minecraft.registry.Registries.ITEM
                                        .getRawId(catalog.get(index));

                        client.interactionManager.clickButton(
                                handler.syncId,
                                1000 + rawId
                        );
                    }

                    return true;
                }
            }
        }

        return super.mouseClicked(
                mouseX,
                mouseY,
                button
        );
    }

    @Override
    public void tick() {
        super.tick();

        int currentRollId = handler.getRollId();

        if (currentRollId != observedRollId) {
            observedRollId = currentRollId;

            animationSuccess =
                    handler.getRollSuccess() == 1;

            animationStart = System.currentTimeMillis();
            animating = true;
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

        super.render(
                context,
                mouseX,
                mouseY,
                delta
        );

        drawMouseoverTooltip(
                context,
                mouseX,
                mouseY
        );

        // Подсказка предмета в каталоге
        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        int localX = mouseX - x;
        int localY = mouseY - y;

        if (localX >= 310
                && localX < 450
                && localY >= 70
                && localY < 172) {

            int col = (localX - 310) / 28;
            int row = (localY - 70) / 34;

            int index = catalogPage * ITEMS_PER_PAGE
                    + row * 5 + col;

            List<Item> catalog =
                    UpgradeScreenHandler.getCatalog();

            if (col >= 0 && col < 5
                    && row >= 0 && row < 3
                    && index < catalog.size()) {

                context.drawTooltip(
                        textRenderer,
                        new ItemStack(catalog.get(index)).getName(),
                        mouseX,
                        mouseY
                );
            }
        }
    }
}
