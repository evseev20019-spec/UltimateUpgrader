
package com.example.ultimateupgrader;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UpgradeScreen extends HandledScreen<UpgradeScreenHandler> {
    private static final int BG = 0xFF10141D;
    private static final int PANEL = 0xFF1B222E;
    private static final int PANEL_DARK = 0xFF151B25;
    private static final int BORDER = 0xFF303B4B;
    private static final int ACCENT = 0xFFB7F34A;
    private static final int ACCENT_DARK = 0xFF6F9E25;
    private static final int MUTED = 0xFF929EAF;
    private static final int WHITE = 0xFFF2F5F9;
    private static final int RED = 0xFFFF6675;

    private static final int ITEMS_PER_PAGE = 20;

    private int catalogPage;
    private int observedRollId;
    private long animationStart;

    private boolean animationSuccess;
    private boolean animating;
    private boolean selectorOpen;

    private TextFieldWidget searchField;
    private TextFieldWidget minPriceField;
    private TextFieldWidget maxPriceField;

    private ButtonWidget upgradeButton;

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

        upgradeButton = ButtonWidget.builder(
                Text.literal("УЛУЧШИТЬ"),
                button -> {
                    if (client != null && client.interactionManager != null) {
                        client.interactionManager.clickButton(handler.syncId, 0);
                    }
                }
        ).dimensions(x + 157, y + 126, 146, 22).build();

        addDrawableChild(upgradeButton);

        searchField = new TextFieldWidget(
                textRenderer,
                x + 14,
                y + 43,
                190,
                18,
                Text.literal("Поиск предмета")
        );

        searchField.setMaxLength(40);
        searchField.setChangedListener(value -> catalogPage = 0);
        searchField.visible = false;

        addDrawableChild(searchField);

        minPriceField = new TextFieldWidget(
                textRenderer,
                x + 212,
                y + 43,
                72,
                18,
                Text.literal("От")
        );

        minPriceField.setMaxLength(10);
        minPriceField.setChangedListener(value -> catalogPage = 0);
        minPriceField.visible = false;

        addDrawableChild(minPriceField);

        maxPriceField = new TextFieldWidget(
                textRenderer,
                x + 292,
                y + 43,
                72,
                18,
                Text.literal("До")
        );

        maxPriceField.setMaxLength(10);
        maxPriceField.setChangedListener(value -> catalogPage = 0);
        maxPriceField.visible = false;

        addDrawableChild(maxPriceField);
    }

    private void setSelectorOpen(boolean open) {
        selectorOpen = open;

        searchField.visible = open;
        minPriceField.visible = open;
        maxPriceField.visible = open;

        upgradeButton.visible = !open;

        if (open) {
            catalogPage = 0;
            searchField.setFocused(true);
        } else {
            searchField.setFocused(false);
            minPriceField.setFocused(false);
            maxPriceField.setFocused(false);
        }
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

        if (selectorOpen) {
            context.fill(
                    x,
                    y,
                    x + backgroundWidth,
                    y + backgroundHeight,
                    BG
            );

            context.fill(
                    x,
                    y,
                    x + backgroundWidth,
                    y + 30,
                    0xFF0B1018
            );

            return;
        }

        context.fill(
                x,
                y,
                x + backgroundWidth,
                y + backgroundHeight,
                BG
        );

        context.fill(
                x,
                y,
                x + backgroundWidth,
                y + 30,
                0xFF0B1018
        );

        // Карточки исходного и целевого предметов
        context.fill(x + 10, y + 39, x + 133, y + 119, PANEL);
        context.fill(x + 327, y + 39, x + 450, y + 119, PANEL);

        context.drawBorder(x + 10, y + 39, 123, 80, BORDER);
        context.drawBorder(x + 327, y + 39, 123, 80, BORDER);

        // Центральная панель рулетки
        context.fill(x + 143, y + 39, x + 317, y + 119, PANEL_DARK);
        context.drawBorder(x + 143, y + 39, 174, 80, BORDER);

        context.fill(x + 143, y + 122, x + 317, y + 154, PANEL);
        context.drawBorder(x + 143, y + 122, 174, 32, BORDER);

        // Область инвентаря
        context.fill(x + 72, y + 160, x + 388, y + 298, 0xFF141A24);
        context.drawBorder(x + 72, y + 160, 316, 138, BORDER);

        context.drawText(
                textRenderer,
                "SKINBRO STYLE  /  ULTIMATE UPGRADER",
                x + 12,
                y + 10,
                WHITE,
                false
        );

        context.fill(x + 427, y + 10, x + 438, y + 21, ACCENT);

        context.drawText(
                textRenderer,
                "ТВОЙ ПРЕДМЕТ",
                x + 17,
                y + 45,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "ЦЕЛЬ АПГРЕЙДА",
                x + 334,
                y + 45,
                MUTED,
                false
        );

        ItemStack input = handler.getSlot(0).getStack();
        ItemStack target = handler.getSlot(1).getStack();

        context.drawText(
                textRenderer,
                input.isEmpty() ? "Положи предмет" : input.getName(),
                x + 17,
                y + 96,
                input.isEmpty() ? MUTED : WHITE,
                false
        );

        context.drawText(
                textRenderer,
                target.isEmpty() ? "Нажми, чтобы выбрать" : target.getName(),
                x + 334,
                y + 96,
                target.isEmpty() ? ACCENT : WHITE,
                false
        );

        context.drawText(
                textRenderer,
                "РУЛЕТКА",
                x + 150,
                y + 45,
                MUTED,
                false
        );

        drawWheel(context, x + 230, y + 83);

        double chance = UpgradeScreenHandler.calculateChance(input, target);

        String chanceText = chance <= 0.0
                ? "—"
                : String.format(Locale.ROOT, "%.1f%%", chance);

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal(chanceText),
                x + 230,
                y + 126,
                chance >= 50.0 ? ACCENT : RED
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("ШАНС УСПЕХА"),
                x + 230,
                y + 141,
                MUTED
        );

        if (!input.isEmpty()) {
            drawCoinValue(
                    context,
                    x + 17,
                    y + 107,
                    UpgradeScreenHandler.getItemValue(input)
            );
        }

        if (!target.isEmpty()) {
            drawCoinValue(
                    context,
                    x + 334,
                    y + 107,
                    UpgradeScreenHandler.getItemValue(target)
            );
        }

        context.drawText(
                textRenderer,
                "ИНВЕНТАРЬ",
                x + 79,
                y + 150,
                WHITE,
                false
        );

        if (animating && System.currentTimeMillis() - animationStart >= 1800L) {
            animating = false;
        }

        if (!animating && observedRollId > 0) {
            context.drawCenteredTextWithShadow(
                    textRenderer,
                    Text.literal(animationSuccess ? "УСПЕШНО!" : "НЕУДАЧА"),
                    x + 230,
                    y + 160,
                    animationSuccess ? ACCENT : RED
            );
        }
    }

    private void drawCoinValue(DrawContext context, int x, int y, int value) {
        context.fill(x, y, x + 9, y + 9, ACCENT);

        context.drawText(
                textRenderer,
                "U",
                x + 2,
                y + 1,
                0xFF18210D,
                false
        );

        context.drawText(
                textRenderer,
                value + " UC",
                x + 13,
                y,
                ACCENT,
                false
        );
    }

    private void drawWheel(DrawContext context, int cx, int cy) {
        int radius = 30;

        double chance = UpgradeScreenHandler.calculateChance(
                handler.getSlot(0).getStack(),
                handler.getSlot(1).getStack()
        );

        int winningSegments = (int) Math.round(
                MathHelper.clamp(chance, 0.1, 90.0) / 100.0 * 72.0
        );

        long elapsed = System.currentTimeMillis() - animationStart;

        double progress = animating
                ? MathHelper.clamp(elapsed / 1800.0, 0.0, 1.0)
                : 1.0;

        double endAngle = animationSuccess
                ? -Math.PI / 2.0
                    + (winningSegments / 72.0 * Math.PI * 2.0) / 2.0
                : -Math.PI / 2.0 + Math.PI;

        double angle = animating
                ? -Math.PI / 2.0
                    + Math.PI * 2.0 * 6.0 * (1.0 - progress)
                    + endAngle * progress
                : endAngle;

        context.fill(
                cx - radius - 5,
                cy - radius - 5,
                cx + radius + 5,
                cy + radius + 5,
                0xFF3A4655
        );

        context.fill(
                cx - radius - 2,
                cy - radius - 2,
                cx + radius + 2,
                cy + radius + 2,
                0xFF0B1018
        );

        for (int i = 0; i < 72; i++) {
            double a = -Math.PI / 2.0 + i * (Math.PI * 2.0 / 72.0);

            int px = cx + (int) Math.round(Math.cos(a) * radius);
            int py = cy + (int) Math.round(Math.sin(a) * radius);

            int color = i < winningSegments ? ACCENT : 0xFF465363;

            context.fill(
                    px - 2,
                    py - 2,
                    px + 2,
                    py + 2,
                    color
            );
        }

        int pointerX = cx + (int) Math.round(Math.cos(angle) * (radius + 8));
        int pointerY = cy + (int) Math.round(Math.sin(angle) * (radius + 8));

        context.fill(
                pointerX - 3,
                pointerY - 3,
                pointerX + 3,
                pointerY + 3,
                WHITE
        );

        context.fill(cx - 7, cy - 7, cx + 7, cy + 7, ACCENT_DARK);
        context.drawBorder(cx - 7, cy - 7, 14, 14, ACCENT);
    }

    private List<Item> getFilteredCatalog() {
        String query = searchField.getText().trim().toLowerCase(Locale.ROOT);

        int min = parsePrice(minPriceField.getText(), 0);
        int max = parsePrice(maxPriceField.getText(), Integer.MAX_VALUE);

        List<Item> filtered = new ArrayList<>();

        for (Item item : UpgradeScreenHandler.getCatalog()) {
            ItemStack stack = new ItemStack(item);

            int price = UpgradeScreenHandler.getItemValue(stack);
            String name = stack.getName().getString().toLowerCase(Locale.ROOT);

            if (!query.isEmpty() && !name.contains(query)) {
                continue;
            }

            if (price < min || price > max) {
                continue;
            }

            filtered.add(item);
        }

        return filtered;
    }

    private int parsePrice(String value, int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }

        try {
            return Math.max(0, Integer.parseInt(value.trim()));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private void drawSelectorOverlay(
            DrawContext context,
            int mouseX,
            int mouseY,
            float delta
    ) {
        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        // Закрываем обычный экран и показываем каталог на всю область интерфейса.
        context.fill(
                x,
                y,
                x + backgroundWidth,
                y + backgroundHeight,
                BG
        );

        context.fill(
                x,
                y,
                x + backgroundWidth,
                y + 30,
                0xFF0B1018
        );

        context.drawText(
                textRenderer,
                "ВЫБОР ПРЕДМЕТА",
                x + 12,
                y + 10,
                WHITE,
                false
        );

        context.drawText(
                textRenderer,
                "Найди предмет и выбери его для апгрейда",
                x + 155,
                y + 10,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "ПОИСК ПО НАЗВАНИЮ",
                x + 14,
                y + 32,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "ОТ UC",
                x + 212,
                y + 32,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "ДО UC",
                x + 292,
                y + 32,
                MUTED,
                false
        );

        // Рисуем поля поверх каталога.
        searchField.render(context, mouseX, mouseY, delta);
        minPriceField.render(context, mouseX, mouseY, delta);
        maxPriceField.render(context, mouseX, mouseY, delta);

        List<Item> catalog = getFilteredCatalog();

        int maxPage = Math.max(
                0,
                (catalog.size() - 1) / ITEMS_PER_PAGE
        );

        catalogPage = MathHelper.clamp(catalogPage, 0, maxPage);

        int start = catalogPage * ITEMS_PER_PAGE;

        for (int index = 0; index < ITEMS_PER_PAGE; index++) {
            int itemIndex = start + index;

            int col = index % 5;
            int row = index / 5;

            int cellX = x + 12 + col * 88;
            int cellY = y + 72 + row * 43;

            context.fill(
                    cellX,
                    cellY,
                    cellX + 84,
                    cellY + 39,
                    PANEL
            );

            context.drawBorder(
                    cellX,
                    cellY,
                    84,
                    39,
                    BORDER
            );

            if (itemIndex < catalog.size()) {
                Item item = catalog.get(itemIndex);
                ItemStack stack = new ItemStack(item);

                context.drawItem(stack, cellX + 4, cellY + 10);

                String name = textRenderer.trimToWidth(
                        stack.getName().getString(),
                        55
                );

                context.drawText(
                        textRenderer,
                        name,
                        cellX + 25,
                        cellY + 8,
                        WHITE,
                        false
                );

                context.drawText(
                        textRenderer,
                        UpgradeScreenHandler.getItemValue(stack) + " UC",
                        cellX + 25,
                        cellY + 23,
                        ACCENT,
                        false
                );
            }
        }

        // Кнопки страниц
        context.fill(x + 12, y + 249, x + 42, y + 269, PANEL);
        context.drawBorder(x + 12, y + 249, 30, 20, BORDER);

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("◀"),
                x + 27,
                y + 255,
                WHITE
        );

        context.fill(x + 418, y + 249, x + 448, y + 269, PANEL);
        context.drawBorder(x + 418, y + 249, 30, 20, BORDER);

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal("▶"),
                x + 433,
                y + 255,
                WHITE
        );

        context.drawCenteredTextWithShadow(
                textRenderer,
                Text.literal(
                        (catalogPage + 1) + " / " + (maxPage + 1)
                                + "     Предметов: " + catalog.size()
                ),
                x + 230,
                y + 255,
                MUTED
        );

        context.drawText(
                textRenderer,
                "Нажми на карточку, чтобы выбрать предмет",
                x + 12,
                y + 281,
                MUTED,
                false
        );

        int localX = mouseX - x;
        int localY = mouseY - y;

        if (localY >= 72 && localY < 244 && localX >= 12 && localX < 452) {
            int col = (localX - 12) / 88;
            int row = (localY - 72) / 43;

            int index = catalogPage * ITEMS_PER_PAGE + row * 5 + col;

            if (col >= 0 && col < 5
                    && row >= 0 && row < 4
                    && index < catalog.size()) {

                ItemStack hovered = new ItemStack(catalog.get(index));

                context.drawTooltip(
                        textRenderer,
                        hovered.getName(),
                        mouseX,
                        mouseY
                );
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

            if (selectorOpen) {
                // Предыдущая страница
                if (localY >= 249 && localY < 269
                        && localX >= 12 && localX < 42) {

                    catalogPage = Math.max(0, catalogPage - 1);
                    return true;
                }

                // Следующая страница
                if (localY >= 249 && localY < 269
                        && localX >= 418 && localX < 448) {

                    int maxPage = Math.max(
                            0,
                            (getFilteredCatalog().size() - 1) / ITEMS_PER_PAGE
                    );

                    catalogPage = Math.min(maxPage, catalogPage + 1);
                    return true;
                }

                // Выбор предмета
                if (localY >= 72 && localY < 244
                        && localX >= 12 && localX < 452) {

                    int col = (localX - 12) / 88;
                    int row = (localY - 72) / 43;

                    if (col >= 0 && col < 5 && row >= 0 && row < 4) {
                        int index = catalogPage * ITEMS_PER_PAGE + row * 5 + col;

                        List<Item> catalog = getFilteredCatalog();

                        if (index < catalog.size()
                                && client != null
                                && client.interactionManager != null) {

                            int rawId = net.minecraft.registry.Registries.ITEM
                                    .getRawId(catalog.get(index));

                            client.interactionManager.clickButton(
                                    handler.syncId,
                                    1000 + rawId
                            );

                            setSelectorOpen(false);
                        }

                        return true;
                    }
                }

                return super.mouseClicked(mouseX, mouseY, button);
            }

            // Нажатие на слот цели открывает каталог.
            if (localX >= 367 && localX < 385
                    && localY >= 67 && localY < 85) {

                setSelectorOpen(true);
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(
            DrawContext context,
            int mouseX,
            int mouseY,
            float delta
    ) {
        int currentRollId = handler.getRollId();

        if (currentRollId != observedRollId) {
            observedRollId = currentRollId;

            animationSuccess = handler.getRollSuccess() == 1;
            animationStart = System.currentTimeMillis();
            animating = true;
        }

        renderBackground(context);

        super.render(context, mouseX, mouseY, delta);

        if (selectorOpen) {
            drawSelectorOverlay(context, mouseX, mouseY, delta);
        } else {
            drawMouseoverTooltip(context, mouseX, mouseY);
        }
    }
}
