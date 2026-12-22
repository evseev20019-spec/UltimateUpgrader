
package com.example.ultimateupgrader;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UpgradeScreen extends HandledScreen<UpgradeScreenHandler> {

    private static final int BACKGROUND = 0xFF111318;
    private static final int PANEL = 0xFF1B1F27;
    private static final int PANEL_LIGHT = 0xFF252B35;
    private static final int ACCENT = 0xFFB7F34A;
    private static final int WHITE = 0xFFF1F3F5;
    private static final int MUTED = 0xFF858D9B;
    private static final int RED = 0xFFFF6262;
    private static final int SLOT_BORDER = 0xFF414957;

    private static final int SCREEN_WIDTH = 460;
    private static final int SCREEN_HEIGHT = 330;

    private static final long SPIN_DURATION_MS = 6000L;

    private boolean selectorOpen = false;
    private boolean spinning = false;

    private TextFieldWidget searchField;
    private TextFieldWidget minPriceField;
    private TextFieldWidget maxPriceField;

    private ButtonWidget upgradeButton;
    private ButtonWidget previousButton;
    private ButtonWidget nextButton;
    private ButtonWidget closeButton;

    private int catalogPage = 0;
    private int lastRollId = 0;

    // Положение стрелки: 0 — верх шкалы, 1 — низ шкалы.
    private float arrowPosition = 0.0f;
    private float arrowStartPosition = 0.0f;
    private float arrowTargetPosition = 0.0f;

    private long animationStartTime = 0L;

    private final List<Integer> filteredItems = new ArrayList<>();

    public UpgradeScreen(
            UpgradeScreenHandler handler,
            PlayerInventory inventory,
            Text title
    ) {
        super(handler, inventory, title);

        backgroundWidth = SCREEN_WIDTH;
        backgroundHeight = SCREEN_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();

        titleX = 0;
        titleY = -1000;

        playerInventoryTitleX = 20;
        playerInventoryTitleY = 1000;

        createCatalogWidgets();
        createUpgradeButton();

        lastRollId = handler.getRollId();
    }

    private void createUpgradeButton() {
        upgradeButton = ButtonWidget.builder(
                Text.literal("АПГРЕЙД"),
                button -> {
                    if (client != null && client.interactionManager != null) {
                        client.interactionManager.clickButton(handler.syncId, 0);
                    }
                }
        ).dimensions(
                x + 170,
                y + 158,
                120,
                25
        ).build();

        addDrawableChild(upgradeButton);
    }

    private void createCatalogWidgets() {
        searchField = new TextFieldWidget(
                textRenderer,
                x + 25,
                y + 65,
                250,
                20,
                Text.literal("Поиск")
        );
        searchField.setPlaceholder(Text.literal("Название предмета..."));
        searchField.setMaxLength(40);

        minPriceField = new TextFieldWidget(
                textRenderer,
                x + 285,
                y + 65,
                65,
                20,
                Text.literal("От")
        );
        minPriceField.setPlaceholder(Text.literal("От"));
        minPriceField.setMaxLength(10);

        maxPriceField = new TextFieldWidget(
                textRenderer,
                x + 360,
                y + 65,
                75,
                20,
                Text.literal("До")
        );
        maxPriceField.setPlaceholder(Text.literal("До"));
        maxPriceField.setMaxLength(10);

        addDrawableChild(searchField);
        addDrawableChild(minPriceField);
        addDrawableChild(maxPriceField);

        previousButton = ButtonWidget.builder(
                Text.literal("Назад"),
                button -> {
                    catalogPage = Math.max(0, catalogPage - 1);
                    updateCatalog();
                }
        ).dimensions(x + 25, y + 285, 90, 20).build();

        nextButton = ButtonWidget.builder(
                Text.literal("Далее"),
                button -> {
                    if ((catalogPage + 1) * 20 < filteredItems.size()) {
                        catalogPage++;
                    }
                    updateCatalog();
                }
        ).dimensions(x + 345, y + 285, 90, 20).build();

        closeButton = ButtonWidget.builder(
                Text.literal("Закрыть"),
                button -> closeSelector()
        ).dimensions(x + 170, y + 285, 110, 20).build();

        addDrawableChild(previousButton);
        addDrawableChild(nextButton);
        addDrawableChild(closeButton);

        updateCatalog();
        setCatalogWidgetsVisible(false);
    }

    private void setCatalogWidgetsVisible(boolean visible) {
        if (searchField != null) searchField.visible = visible;
        if (minPriceField != null) minPriceField.visible = visible;
        if (maxPriceField != null) maxPriceField.visible = visible;

        if (previousButton != null) previousButton.visible = visible;
        if (nextButton != null) nextButton.visible = visible;
        if (closeButton != null) closeButton.visible = visible;

        if (upgradeButton != null) upgradeButton.visible = !visible;
    }

    private void openSelector() {
        selectorOpen = true;
        catalogPage = 0;

        setCatalogWidgetsVisible(true);
        updateCatalog();

        if (searchField != null) {
            searchField.setFocused(true);
            setFocused(searchField);
        }
    }

    private void closeSelector() {
        selectorOpen = false;
        setCatalogWidgetsVisible(false);

        if (searchField != null) searchField.setFocused(false);
        if (minPriceField != null) minPriceField.setFocused(false);
        if (maxPriceField != null) maxPriceField.setFocused(false);

        setFocused(null);
    }

    private void updateCatalog() {
        if (searchField == null || minPriceField == null || maxPriceField == null) {
            return;
        }

        filteredItems.clear();

        String search = searchField.getText().toLowerCase(Locale.ROOT);
        int min = parsePrice(minPriceField.getText(), 0);
        int max = parsePrice(maxPriceField.getText(), Integer.MAX_VALUE);

        for (Item item : UpgradeScreenHandler.getCatalog()) {
            ItemStack stack = item.getDefaultStack();

            String name = stack.getName()
                    .getString()
                    .toLowerCase(Locale.ROOT);

            if (!search.isEmpty() && !name.contains(search)) {
                continue;
            }

            int price = UpgradeScreenHandler.getItemValue(stack);

            if (price < min || price > max) {
                continue;
            }

            filteredItems.add(Registries.ITEM.getRawId(item));
        }

        int maxPage = Math.max(0, (filteredItems.size() - 1) / 20);

        if (catalogPage > maxPage) {
            catalogPage = maxPage;
        }

        if (previousButton != null) {
            previousButton.active = catalogPage > 0;
        }

        if (nextButton != null) {
            nextButton.active = (catalogPage + 1) * 20 < filteredItems.size();
        }
    }

    private int parsePrice(String value, int fallback) {
        try {
            if (value == null || value.trim().isEmpty()) {
                return fallback;
            }

            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private void updateAnimation() {
        int currentRollId = handler.getRollId();

        if (currentRollId != lastRollId) {
            lastRollId = currentRollId;

            float chance = Math.max(
                    0.001f,
                    Math.min(0.90f, handler.getChanceTenths() / 1000.0f)
            );

            boolean success = handler.getRollSuccess() == 1;

            arrowStartPosition = 0.0f;

            // Зелёная область находится снизу.
            // При успехе стрелка останавливается внутри неё.
            // При неудаче — выше зелёной области.
            if (success) {
                float distanceInsideGreen = chance * 0.5f;
                arrowTargetPosition = 1.0f - distanceInsideGreen;
            } else {
                float positionAboveGreen = chance + (1.0f - chance) * 0.5f;
                arrowTargetPosition = 1.0f - positionAboveGreen;
            }

            arrowPosition = arrowStartPosition;
            animationStartTime = Util.getMeasuringTimeMs();
            spinning = true;
        }

        if (!spinning) {
            return;
        }

        long elapsed = Util.getMeasuringTimeMs() - animationStartTime;

        float progress = Math.min(
                1.0f,
                Math.max(0.0f, elapsed / (float) SPIN_DURATION_MS)
        );

        // Плавное замедление стрелки к результату.
        float eased = 1.0f - (float) Math.pow(1.0f - progress, 4.0);

        arrowPosition = arrowStartPosition
                + (arrowTargetPosition - arrowStartPosition) * eased;

        if (progress >= 1.0f) {
            arrowPosition = arrowTargetPosition;
            spinning = false;
        }
    }

    private void drawMainBackground(DrawContext context) {
        // Верхние панели.
        drawPanel(context, x + 15, y + 15, x + 160, y + 140);
        drawPanel(context, x + 170, y + 15, x + 290, y + 140);
        drawPanel(context, x + 300, y + 15, x + 445, y + 140);

        context.fill(x + 15, y + 15, x + 160, y + 18, ACCENT);
        context.fill(x + 170, y + 15, x + 290, y + 18, ACCENT);
        context.fill(x + 300, y + 15, x + 445, y + 18, ACCENT);

        // Рамки предметных слотов — совпадают с координатами Handler.
        drawSlotFrame(context, x + 65, y + 48);
        drawSlotFrame(context, x + 350, y + 48);

        drawChanceGauge(context);

        // Кнопка находится под индикатором.
        drawPanel(context, x + 15, y + 190, x + 445, y + 315);

        // Верхняя граница инвентаря.
        context.fill(
                x + 15,
                y + 190,
                x + 445,
                y + 192,
                0xFF343B47
        );

        // Рамки всех 36 ячеек инвентаря.
        int inventoryStartX = 149;
        int inventoryStartY = 205;

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotFrame(
                        context,
                        x + inventoryStartX + col * 18,
                        y + inventoryStartY + row * 18
                );
            }
        }

        // Хотбар.
        for (int col = 0; col < 9; col++) {
            drawSlotFrame(
                    context,
                    x + inventoryStartX + col * 18,
                    y + 277
            );
        }
    }

    private void drawPanel(
            DrawContext context,
            int left,
            int top,
            int right,
            int bottom
    ) {
        context.fill(left, top, right, bottom, PANEL);
        context.fill(left, top, right, top + 1, 0xFF343B47);
    }

    private void drawSlotFrame(
            DrawContext context,
            int left,
            int top
    ) {
        context.fill(left, top, left + 18, top + 18, 0xFF101318);

        context.fill(left, top, left + 18, top + 1, SLOT_BORDER);
        context.fill(left, top + 17, left + 18, top + 18, SLOT_BORDER);
        context.fill(left, top, left + 1, top + 18, SLOT_BORDER);
        context.fill(left + 17, top, left + 18, top + 18, SLOT_BORDER);
    }

    /**
     * Вертикальная шкала шанса.
     * Зелёная область растёт снизу вверх.
     * Красная стрелка движется по шкале.
     */
    private void drawChanceGauge(DrawContext context) {
        int centerX = x + 230;

        int gaugeTop = y + 34;
        int gaugeBottom = y + 112;
        int gaugeHeight = gaugeBottom - gaugeTop;

        int gaugeLeft = centerX - 10;
        int gaugeRight = centerX + 10;

        double chance = Math.max(
                0.0,
                Math.min(90.0, handler.getChanceTenths() / 10.0)
        );

        int greenHeight = (int) Math.round(gaugeHeight * chance / 100.0);
        int greenTop = gaugeBottom - greenHeight;

        // Основа шкалы.
        context.fill(
                gaugeLeft - 3,
                gaugeTop - 3,
                gaugeRight + 3,
                gaugeBottom + 3,
                0xFF080A0D
        );

        context.fill(
                gaugeLeft,
                gaugeTop,
                gaugeRight,
                gaugeBottom,
                0xFF424B59
        );

        // Зелёная зона шанса снизу вверх.
        if (greenHeight > 0) {
            context.fill(
                    gaugeLeft,
                    greenTop,
                    gaugeRight,
                    gaugeBottom,
                    ACCENT
            );
        }

        // Разделитель границы шанса.
        context.fill(
                gaugeLeft - 4,
                greenTop - 1,
                gaugeRight + 4,
                greenTop + 1,
                WHITE
        );

        // Красная стрелка.
        int arrowY = gaugeTop + Math.round(
                arrowPosition * gaugeHeight
        );

        arrowY = Math.max(gaugeTop, Math.min(gaugeBottom, arrowY));

        context.fill(
                centerX - 23,
                arrowY - 2,
                centerX - 8,
                arrowY + 2,
                RED
        );

        context.fill(
                centerX - 8,
                arrowY - 4,
                centerX - 4,
                arrowY + 4,
                RED
        );

        context.fill(
                centerX - 26,
                arrowY - 1,
                centerX - 22,
                arrowY + 1,
                RED
        );
    }

    private void drawSelectorOverlay(DrawContext context) {
        context.fill(
                x,
                y,
                x + backgroundWidth,
                y + backgroundHeight,
                BACKGROUND
        );

        context.fill(
                x + 12,
                y + 12,
                x + 448,
                y + 318,
                PANEL
        );

        context.fill(
                x + 12,
                y + 12,
                x + 448,
                y + 15,
                ACCENT
        );

        context.drawText(
                textRenderer,
                "КАТАЛОГ ПРЕДМЕТОВ",
                x + 25,
                y + 30,
                WHITE,
                false
        );

        context.drawText(
                textRenderer,
                "Выбери предмет для улучшения",
                x + 25,
                y + 45,
                MUTED,
                false
        );

        int start = catalogPage * 20;
        int end = Math.min(start + 20, filteredItems.size());

        for (int i = start; i < end; i++) {
            int index = i - start;

            int column = index % 5;
            int row = index / 5;

            int itemX = x + 25 + column * 83;
            int itemY = y + 100 + row * 38;

            context.fill(
                    itemX,
                    itemY,
                    itemX + 76,
                    itemY + 33,
                    PANEL_LIGHT
            );

            int rawId = filteredItems.get(i);
            Item item = Registries.ITEM.get(rawId);

            if (item == null) {
                continue;
            }

            ItemStack stack = item.getDefaultStack();

            context.drawItem(stack, itemX + 5, itemY + 7);

            context.drawText(
                    textRenderer,
                    shorten(stack.getName().getString(), 9),
                    itemX + 25,
                    itemY + 5,
                    WHITE,
                    false
            );

            context.drawText(
                    textRenderer,
                    UpgradeScreenHandler.getItemValue(stack) + " UC",
                    itemX + 25,
                    itemY + 18,
                    ACCENT,
                    false
            );
        }

        if (filteredItems.isEmpty()) {
            context.drawText(
                    textRenderer,
                    "Ничего не найдено",
                    x + 170,
                    y + 165,
                    MUTED,
                    false
            );
        }

        context.drawText(
                textRenderer,
                "Найдено: " + filteredItems.size(),
                x + 25,
                y + 260,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "Страница: " + (catalogPage + 1),
                x + 190,
                y + 260,
                WHITE,
                false
        );
    }

    private String shorten(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(0, maxLength - 2) + "..";
    }

    @Override
    protected void drawBackground(
            DrawContext context,
            float delta,
            int mouseX,
            int mouseY
    ) {
        context.fill(
                x,
                y,
                x + backgroundWidth,
                y + backgroundHeight,
                BACKGROUND
        );

        if (!selectorOpen) {
            drawMainBackground(context);
        }
    }

    @Override
    protected void drawForeground(
            DrawContext context,
            int mouseX,
            int mouseY
    ) {
        if (selectorOpen) {
            return;
        }

        context.drawText(
                textRenderer,
                "ULTIMATE UPGRADER",
                20,
                8,
                WHITE,
                false
        );

        context.drawText(
                textRenderer,
                "ИСХОДНЫЙ ПРЕДМЕТ",
                25,
                30,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "ЦЕЛЕВОЙ ПРЕДМЕТ",
                310,
                30,
                MUTED,
                false
        );

        ItemStack input = handler.getSlot(0).getStack();
        ItemStack target = handler.getSlot(1).getStack();

        context.drawText(
                textRenderer,
                input.isEmpty()
                        ? "Положи предмет"
                        : shorten(input.getName().getString(), 18),
                20,
                96,
                input.isEmpty() ? MUTED : WHITE,
                false
        );

        context.drawText(
                textRenderer,
                target.isEmpty()
                        ? "Нажми, чтобы выбрать"
                        : shorten(target.getName().getString(), 18),
                305,
                96,
                target.isEmpty() ? ACCENT : WHITE,
                false
        );

        double chance = handler.getChanceTenths() / 10.0;

        context.drawText(
                textRenderer,
                "ШАНС УСПЕХА",
                185,
                118,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                String.format(Locale.ROOT, "%.1f%%", chance),
                203,
                132,
                ACCENT,
                false
        );

        context.drawText(
                textRenderer,
                "ИНВЕНТАРЬ",
                20,
                180,
                MUTED,
                false
        );

        if (handler.getRollId() > 0 && !spinning) {
            if (handler.getRollSuccess() == 1) {
                context.drawText(
                        textRenderer,
                        "УСПЕХ!",
                        195,
                        145,
                        ACCENT,
                        false
                );
            } else {
                context.drawText(
                        textRenderer,
                        "НЕУДАЧА",
                        190,
                        145,
                        RED,
                        false
                );
            }
        }

        context.drawText(
                textRenderer,
                "UC",
                410,
                8,
                ACCENT,
                false
        );
    }

    @Override
    public boolean mouseClicked(
            double mouseX,
            double mouseY,
            int button
    ) {
        if (selectorOpen) {
            if (button == 0) {
                int start = catalogPage * 20;
                int end = Math.min(start + 20, filteredItems.size());

                for (int i = start; i < end; i++) {
                    int index = i - start;

                    int column = index % 5;
                    int row = index / 5;

                    int itemX = x + 25 + column * 83;
                    int itemY = y + 100 + row * 38;

                    if (mouseX >= itemX && mouseX <= itemX + 76
                            && mouseY >= itemY && mouseY <= itemY + 33) {

                        int rawId = filteredItems.get(i);

                        if (client != null && client.interactionManager != null) {
                            client.interactionManager.clickButton(
                                    handler.syncId,
                                    1000 + rawId
                            );
                        }

                        closeSelector();
                        return true;
                    }
                }
            }

            // Не передаём клики игровым слотам, пока открыт каталог.
            if (searchField.mouseClicked(mouseX, mouseY, button)) {
                setFocused(searchField);
                return true;
            }

            if (minPriceField.mouseClicked(mouseX, mouseY, button)) {
                setFocused(minPriceField);
                return true;
            }

            if (maxPriceField.mouseClicked(mouseX, mouseY, button)) {
                setFocused(maxPriceField);
                return true;
            }

            if (previousButton.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }

            if (nextButton.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }

            if (closeButton.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }

            setFocused(null);
            return true;
        }

        if (button == 0) {
            int slotX = x + 350;
            int slotY = y + 48;

            if (mouseX >= slotX && mouseX <= slotX + 18
                    && mouseY >= slotY && mouseY <= slotY + 18) {
                openSelector();
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(
            int keyCode,
            int scanCode,
            int modifiers
    ) {
        if (selectorOpen) {
            if (keyCode == 256) {
                closeSelector();
                return true;
            }

            Element focused = getFocused();

            if (focused == searchField && searchField.keyPressed(keyCode, scanCode, modifiers)) {
                updateCatalog();
                return true;
            }

            if (focused == minPriceField && minPriceField.keyPressed(keyCode, scanCode, modifiers)) {
                updateCatalog();
                return true;
            }

            if (focused == maxPriceField && maxPriceField.keyPressed(keyCode, scanCode, modifiers)) {
                updateCatalog();
                return true;
            }

            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (selectorOpen) {
            Element focused = getFocused();

            if (focused == searchField && searchField.charTyped(chr, modifiers)) {
                updateCatalog();
                return true;
            }

            if (focused == minPriceField && minPriceField.charTyped(chr, modifiers)) {
                updateCatalog();
                return true;
            }

            if (focused == maxPriceField && maxPriceField.charTyped(chr, modifiers)) {
                updateCatalog();
                return true;
            }

            return true;
        }

        return super.charTyped(chr, modifiers);
    }

    @Override
    public void render(
            DrawContext context,
            int mouseX,
            int mouseY,
            float delta
    ) {
        updateAnimation();

        if (selectorOpen) {
            updateCatalog();

            // В режиме каталога не вызываем super.render():
            // он рисует игровые слоты и инвентарь поверх каталога.
            renderBackground(context);
            drawSelectorOverlay(context);

            searchField.render(context, mouseX, mouseY, delta);
            minPriceField.render(context, mouseX, mouseY, delta);
            maxPriceField.render(context, mouseX, mouseY, delta);

            previousButton.render(context, mouseX, mouseY, delta);
            nextButton.render(context, mouseX, mouseY, delta);
            closeButton.render(context, mouseX, mouseY, delta);

            return;
        }

        renderBackground(context);

        super.render(context, mouseX, mouseY, delta);

        drawMouseoverTooltip(context, mouseX, mouseY);
    }
}
