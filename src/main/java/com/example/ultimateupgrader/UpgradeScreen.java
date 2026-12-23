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
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class UpgradeScreen extends HandledScreen<UpgradeScreenHandler> {

    private static final int BACKGROUND = 0xFF111318;
    private static final int PANEL = 0xFF1B1F27;
    private static final int PANEL_LIGHT = 0xFF252B35;
    private static final int ACCENT = 0xFFB7F34A;
    private static final int WHITE = 0xFFF1F3F5;
    private static final int MUTED = 0xFF858D9B;
    private static final int RED = 0xFFFF6262;
    private static final int SLOT_BORDER = 0xFF414957;

    private static final int SCREEN_WIDTH = 430;
    private static final int SCREEN_HEIGHT = 290;

    private static final long SPIN_DURATION_MS = 6000L;
    private static final float SPIN_ROTATIONS = 4.0f;

    private static final int MULTIPLIER_BUTTON_BASE = 1;

    private static final String[] MULTIPLIER_LABELS = {
            "1.5x", "2x", "3x", "4x", "8x"
    };

    private boolean selectorOpen = false;
    private boolean spinning = false;

    private TextFieldWidget searchField;
    private TextFieldWidget minPriceField;
    private TextFieldWidget maxPriceField;

    private ButtonWidget upgradeButton;
    private ButtonWidget previousButton;
    private ButtonWidget nextButton;
    private ButtonWidget closeButton;

    private final List<ButtonWidget> multiplierButtons = new ArrayList<>();
    private final List<Integer> filteredItems = new ArrayList<>();

    private int catalogPage = 0;
    private int lastRollId = 0;

    private float pointerAngle = 270.0f;
    private float spinStartAngle = 270.0f;
    private float spinTotalRotation = 0.0f;

    private long animationStartTime = 0L;

    private UpgradeScreenHandler.PricingContext pricingContext;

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

        playerInventoryTitleX = 1000;
        playerInventoryTitleY = 1000;

        pricingContext = client != null && client.world != null
                ? UpgradeScreenHandler.createPricingContext(client.world)
                : null;

        createCatalogWidgets();
        createMultiplierButtons();
        createUpgradeButton();

        lastRollId = handler.getRollId();
    }

    // --------------------------------------------------
    // КНОПКА АПГРЕЙДА
    // --------------------------------------------------

    private void createUpgradeButton() {
        upgradeButton = ButtonWidget.builder(
                Text.literal("АПГРЕЙД"),
                button -> {
                    if (client != null && client.interactionManager != null) {
                        client.interactionManager.clickButton(
                                handler.syncId,
                                0
                        );
                    }
                }
        ).dimensions(
                x + 155,
                y + 258,
                150,
                24
        ).build();

        addDrawableChild(upgradeButton);
    }

    // --------------------------------------------------
    // МНОЖИТЕЛИ
    // --------------------------------------------------

    private void createMultiplierButtons() {
        double[] multipliers = UpgradeScreenHandler.getMultipliers();

        // Две колонки: блок множителей занимает примерно треть
        // нижней панели, а инвентарь — оставшиеся две трети.
        int[][] positions = {
                {315, 168},
                {363, 168},
                {315, 194},
                {363, 194},
                {339, 220}
        };

        multiplierButtons.clear();

        for (int i = 0; i < multipliers.length; i++) {
            final int index = i;

            String label = i < MULTIPLIER_LABELS.length
                    ? MULTIPLIER_LABELS[i]
                    : String.format(Locale.ROOT, "%.1fx", multipliers[i]);

            ButtonWidget button = ButtonWidget.builder(
                    Text.literal(label),
                    widget -> {
                        if (client != null
                                && client.interactionManager != null) {

                            client.interactionManager.clickButton(
                                    handler.syncId,
                                    MULTIPLIER_BUTTON_BASE + index
                            );
                        }
                    }
            ).dimensions(
                    x + positions[i][0],
                    y + positions[i][1],
                    44,
                    22
            ).build();

            multiplierButtons.add(button);
            addDrawableChild(button);
        }
    }

    // --------------------------------------------------
    // КАТАЛОГ
    // --------------------------------------------------

    private void createCatalogWidgets() {
        searchField = new TextFieldWidget(
                textRenderer,
                x + 18,
                y + 58,
                230,
                20,
                Text.literal("Поиск")
        );

        searchField.setPlaceholder(
                Text.literal("Название предмета...")
        );

        searchField.setMaxLength(40);

        minPriceField = new TextFieldWidget(
                textRenderer,
                x + 258,
                y + 58,
                60,
                20,
                Text.literal("От")
        );

        minPriceField.setPlaceholder(Text.literal("От"));
        minPriceField.setMaxLength(10);

        maxPriceField = new TextFieldWidget(
                textRenderer,
                x + 328,
                y + 58,
                85,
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
        ).dimensions(
                x + 18,
                y + 258,
                90,
                20
        ).build();

        nextButton = ButtonWidget.builder(
                Text.literal("Далее"),
                button -> {
                    if ((catalogPage + 1) * 20 < filteredItems.size()) {
                        catalogPage++;
                    }

                    updateCatalog();
                }
        ).dimensions(
                x + 322,
                y + 258,
                90,
                20
        ).build();

        closeButton = ButtonWidget.builder(
                Text.literal("Закрыть"),
                button -> closeSelector()
        ).dimensions(
                x + 160,
                y + 258,
                110,
                20
        ).build();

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

        if (upgradeButton != null) {
            upgradeButton.visible = !visible;
        }

        for (ButtonWidget button : multiplierButtons) {
            button.visible = !visible;
        }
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

        searchField.setFocused(false);
        minPriceField.setFocused(false);
        maxPriceField.setFocused(false);

        setFocused(null);
    }

    private void updateCatalog() {
        if (searchField == null
                || minPriceField == null
                || maxPriceField == null) {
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

            int price = UpgradeScreenHandler.getItemValue(
                    stack,
                    pricingContext
            );

            if (price < min || price > max) {
                continue;
            }

            int rawId = Registries.ITEM.getRawId(item);

            if (!filteredItems.contains(rawId)) {
                filteredItems.add(rawId);
            }
        }

        filteredItems.sort((first, second) -> {
            Item firstItem = Registries.ITEM.get(first);
            Item secondItem = Registries.ITEM.get(second);

            int firstValue = UpgradeScreenHandler.getItemValue(
                    firstItem.getDefaultStack(),
                    pricingContext
            );

            int secondValue = UpgradeScreenHandler.getItemValue(
                    secondItem.getDefaultStack(),
                    pricingContext
            );

            int comparison = Integer.compare(firstValue, secondValue);

            if (comparison != 0) {
                return comparison;
            }

            return Registries.ITEM.getId(firstItem).toString()
                    .compareTo(
                            Registries.ITEM.getId(secondItem).toString()
                    );
        });

        int maxPage = Math.max(
                0,
                (filteredItems.size() - 1) / 20
        );

        catalogPage = Math.min(catalogPage, maxPage);

        if (previousButton != null) {
            previousButton.active = catalogPage > 0;
        }

        if (nextButton != null) {
            nextButton.active =
                    (catalogPage + 1) * 20 < filteredItems.size();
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

    // --------------------------------------------------
    // АНИМАЦИЯ КОЛЕСА
    // --------------------------------------------------

    private static float normalizeAngle(float angle) {
        angle %= 360.0f;

        if (angle < 0) {
            angle += 360.0f;
        }

        return angle;
    }

    private void startWheelAnimation() {
        float chance = Math.max(
                0.0f,
                Math.min(
                        90.0f,
                        handler.getChanceTenths() / 10.0f
                )
        );

        boolean success = handler.getRollSuccess() == 1;

        float greenHalfAngle = chance * 1.8f;
        float targetAngle;

        if (success) {
            float offset = (float) (
                    (Math.random() * 2.0 - 1.0)
                            * Math.max(0.0, greenHalfAngle - 2.0)
            );

            targetAngle = 90.0f + offset;

        } else {
            float redHalfAngle = (100.0f - chance) * 1.8f;

            float offset = (float) (
                    (Math.random() * 2.0 - 1.0)
                            * Math.max(0.0, redHalfAngle - 2.0)
            );

            targetAngle = 270.0f + offset;
        }

        spinStartAngle = pointerAngle;

        float normalizedStart = normalizeAngle(pointerAngle);
        float normalizedTarget = normalizeAngle(targetAngle);

        float finalDelta = normalizeAngle(
                normalizedTarget - normalizedStart
        );

        spinTotalRotation =
                360.0f * SPIN_ROTATIONS + finalDelta;

        animationStartTime = Util.getMeasuringTimeMs();

        spinning = true;
    }

    private void updateAnimation() {
        int currentRollId = handler.getRollId();

        if (currentRollId != lastRollId) {
            lastRollId = currentRollId;
            startWheelAnimation();
        }

        if (!spinning) {
            return;
        }

        long elapsed = Util.getMeasuringTimeMs() - animationStartTime;

        float progress = Math.min(
                1.0f,
                Math.max(
                        0.0f,
                        elapsed / (float) SPIN_DURATION_MS
                )
        );

        float eased = 1.0f - (float) Math.pow(
                1.0f - progress,
                3.0
        );

        pointerAngle =
                spinStartAngle + spinTotalRotation * eased;

        if (progress >= 1.0f) {
            pointerAngle = normalizeAngle(pointerAngle);
            spinning = false;
        }
    }

    // --------------------------------------------------
    // КОЛЕСО ШАНСА
    // --------------------------------------------------

    private void drawChanceWheel(DrawContext context) {
        int centerX = x + 214;
        int centerY = y + 77;
        int radius = 38;

        float chance = Math.max(
                0.0f,
                Math.min(
                        90.0f,
                        handler.getChanceTenths() / 10.0f
                )
        );

        float greenHalfAngle = chance * 1.8f;

        for (int i = 0; i < 72; i++) {
            float angle = i * 5.0f;

            float distance = Math.abs(
                    normalizeAngle(angle - 90.0f + 180.0f) - 180.0f
            );

            boolean green = chance > 0.0f
                    && distance <= greenHalfAngle + 2.5f;

            int color = green
                    ? ACCENT
                    : (i % 3 == 0 ? 0xFF687180 : 0xFF454D5A);

            double radians = Math.toRadians(angle);

            int px = centerX + (int) (Math.cos(radians) * radius);
            int py = centerY + (int) (Math.sin(radians) * radius);

            context.fill(
                    px - 2,
                    py - 2,
                    px + 2,
                    py + 2,
                    color
            );
        }

        context.fill(
                centerX - 25,
                centerY - 25,
                centerX + 25,
                centerY + 25,
                0xFF15191F
        );

        context.fill(
                centerX - 20,
                centerY - 20,
                centerX + 20,
                centerY + 20,
                PANEL_LIGHT
        );

        context.fill(
                centerX - 3,
                centerY - 3,
                centerX + 3,
                centerY + 3,
                ACCENT
        );

        double radians = Math.toRadians(pointerAngle);

        for (int distance = radius + 9; distance >= radius - 8; distance -= 2) {
            int px = centerX + (int) (Math.cos(radians) * distance);
            int py = centerY + (int) (Math.sin(radians) * distance);

            context.fill(
                    px - 2,
                    py - 2,
                    px + 2,
                    py + 2,
                    RED
            );
        }

        int tipX = centerX + (int) (Math.cos(radians) * (radius + 9));
        int tipY = centerY + (int) (Math.sin(radians) * (radius + 9));

        context.fill(
                tipX - 4,
                tipY - 4,
                tipX + 4,
                tipY + 4,
                RED
        );

        String percent = String.format(
                Locale.ROOT,
                "%.1f%%",
                chance
        );

        context.drawText(
                textRenderer,
                percent,
                centerX - textRenderer.getWidth(percent) / 2,
                centerY - 5,
                ACCENT,
                false
        );

        context.drawText(
                textRenderer,
                "ШАНС УСПЕХА",
                centerX - textRenderer.getWidth("ШАНС УСПЕХА") / 2,
                y + 120,
                MUTED,
                false
        );
    }

    // --------------------------------------------------
    // ПАНЕЛИ И СЛОТЫ
    // --------------------------------------------------

    private void drawPanel(
            DrawContext context,
            int left,
            int top,
            int right,
            int bottom
    ) {
        context.fill(
                left,
                top,
                right,
                bottom,
                PANEL
        );

        context.fill(
                left,
                top,
                right,
                top + 1,
                0xFF343B47
        );
    }

    private void drawSlotFrame(
            DrawContext context,
            int left,
            int top
    ) {
        context.fill(
                left,
                top,
                left + 18,
                top + 18,
                0xFF101318
        );

        context.fill(
                left,
                top,
                left + 18,
                top + 1,
                SLOT_BORDER
        );

        context.fill(
                left,
                top + 17,
                left + 18,
                top + 18,
                SLOT_BORDER
        );

        context.fill(
                left,
                top,
                left + 1,
                top + 18,
                SLOT_BORDER
        );

        context.fill(
                left + 17,
                top,
                left + 18,
                top + 18,
                SLOT_BORDER
        );
    }

    private void drawInventorySlotFrames(DrawContext context) {
        // Основной инвентарь.
        // Координаты самих слотов в Handler не меняются.
        // Рамки сдвинуты на 1 px вправо и вверх.

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotFrame(
                        context,
                        x + 150 + col * 18,
                        y + 167 + row * 18
                );
            }
        }

        // Хотбар.

        for (int col = 0; col < 9; col++) {
            drawSlotFrame(
                    context,
                    x + 150 + col * 18,
                    y + 225
            );
        }
    }

    private void drawMainBackground(DrawContext context) {
        // Верхние три компактные панели.

        drawPanel(
                context,
                x + 15,
                y + 15,
                x + 150,
                y + 140
        );

        drawPanel(
                context,
                x + 155,
                y + 15,
                x + 275,
                y + 140
        );

        drawPanel(
                context,
                x + 280,
                y + 15,
                x + 415,
                y + 140
        );

        // Зелёные верхние акценты.

        context.fill(
                x + 15,
                y + 15,
                x + 150,
                y + 18,
                ACCENT
        );

        context.fill(
                x + 155,
                y + 15,
                x + 275,
                y + 18,
                ACCENT
        );

        context.fill(
                x + 280,
                y + 15,
                x + 415,
                y + 18,
                ACCENT
        );

        // Рамки предметов сдвинуты на 1 px вправо и вверх,
        // чтобы совпадать с отображением самих предметов.
        // Координаты слотов Handler остаются прежними.

        drawSlotFrame(context, x + 43, y + 66);
        drawSlotFrame(context, x + 368, y + 66);

        drawChanceWheel(context);

        // Нижняя панель начинается рядом с инвентарём.
        // Инвентарь занимает около 2/3 ширины,
        // множители — около 1/3.

        drawPanel(
                context,
                x + 140,
                y + 150,
                x + 415,
                y + 280
        );

        context.fill(
                x + 140,
                y + 150,
                x + 415,
                y + 152,
                0xFF343B47
        );

        drawInventorySlotFrames(context);
    }

    // --------------------------------------------------
    // КАТАЛОГ
    // --------------------------------------------------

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
                x + 420,
                y + 280,
                PANEL
        );

        context.fill(
                x + 12,
                y + 12,
                x + 420,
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
        int end = Math.min(
                start + 20,
                filteredItems.size()
        );

        for (int i = start; i < end; i++) {
            int index = i - start;

            int column = index % 5;
            int row = index / 5;

            int itemX = x + 15 + column * 80;
            int itemY = y + 90 + row * 36;

            context.fill(
                    itemX,
                    itemY,
                    itemX + 74,
                    itemY + 33,
                    PANEL_LIGHT
            );

            Item item = Registries.ITEM.get(filteredItems.get(i));

            if (item == null) {
                continue;
            }

            ItemStack stack = item.getDefaultStack();

            context.drawItem(
                    stack,
                    itemX + 5,
                    itemY + 7
            );

            context.drawText(
                    textRenderer,
                    shorten(stack.getName().getString(), 9),
                    itemX + 24,
                    itemY + 5,
                    WHITE,
                    false
            );

            int price = UpgradeScreenHandler.getItemValue(
                    stack,
                    pricingContext
            );

            context.drawText(
                    textRenderer,
                    price + " UC",
                    itemX + 24,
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
                x + 18,
                y + 238,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "Страница: " + (catalogPage + 1),
                x + 180,
                y + 238,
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

    // --------------------------------------------------
    // BACKGROUND
    // --------------------------------------------------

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

    // --------------------------------------------------
    // ТЕКСТ И ИНФОРМАЦИЯ
    // --------------------------------------------------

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
                18,
                5,
                WHITE,
                false
        );

        context.drawText(
                textRenderer,
                "UC",
                392,
                5,
                ACCENT,
                false
        );

        context.drawText(
                textRenderer,
                "ИСХОДНЫЙ ПРЕДМЕТ",
                20,
                27,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "ЦЕЛЕВОЙ ПРЕДМЕТ",
                300,
                27,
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
                300,
                96,
                target.isEmpty() ? ACCENT : WHITE,
                false
        );

        // Цена исходного предмета.

        if (!input.isEmpty()) {
            int price = UpgradeScreenHandler.getItemValue(
                    input,
                    pricingContext
            );

            context.drawText(
                    textRenderer,
                    price + " UC",
                    20,
                    111,
                    ACCENT,
                    false
            );
        }

        // Цена целевого предмета.

        if (!target.isEmpty()) {
            int price = UpgradeScreenHandler.getItemValue(
                    target,
                    pricingContext
            );

            context.drawText(
                    textRenderer,
                    price + " UC",
                    300,
                    111,
                    ACCENT,
                    false
            );
        }

        if (handler.getRollId() > 0 && !spinning) {
            if (handler.getRollSuccess() == 1) {
                context.drawText(
                        textRenderer,
                        "УСПЕХ!",
                        195,
                        126,
                        ACCENT,
                        false
                );
            } else {
                context.drawText(
                        textRenderer,
                        "НЕУДАЧА",
                        190,
                        126,
                        RED,
                        false
                );
            }
        }

        context.drawText(
                textRenderer,
                "ИНВЕНТАРЬ",
                149,
                145,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "МНОЖИТЕЛЬ",
                315,
                155,
                MUTED,
                false
        );
    }

    // --------------------------------------------------
    // TOOLTIP С ЦЕНОЙ UC
    // --------------------------------------------------

    @Override
    protected void drawMouseoverTooltip(
            DrawContext context,
            int mouseX,
            int mouseY
    ) {
        if (selectorOpen) {
            return;
        }

        for (Slot slot : handler.slots) {
            int slotX = x + slot.x;
            int slotY = y + slot.y;

            if (mouseX >= slotX
                    && mouseX < slotX + 16
                    && mouseY >= slotY
                    && mouseY < slotY + 16
                    && slot.hasStack()) {

                ItemStack stack = slot.getStack();

                List<Text> tooltip = new ArrayList<>(
                        getTooltipFromItem(stack)
                );

                int price = UpgradeScreenHandler.getItemValue(
                        stack,
                        pricingContext
                );

                tooltip.add(
                        Text.literal("Стоимость: " + price + " UC")
                                .formatted(Formatting.GREEN)
                );

                context.drawTooltip(
                        textRenderer,
                        tooltip,
                        Optional.empty(),
                        mouseX,
                        mouseY
                );

                return;
            }
        }

        super.drawMouseoverTooltip(
                context,
                mouseX,
                mouseY
        );
    }

    // --------------------------------------------------
    // КЛИКИ
    // --------------------------------------------------

    @Override
    public boolean mouseClicked(
            double mouseX,
            double mouseY,
            int button
    ) {
        if (selectorOpen) {
            if (button == 0) {
                int start = catalogPage * 20;

                int end = Math.min(
                        start + 20,
                        filteredItems.size()
                );

                for (int i = start; i < end; i++) {
                    int index = i - start;

                    int column = index % 5;
                    int row = index / 5;

                    int itemX = x + 15 + column * 80;
                    int itemY = y + 90 + row * 36;

                    if (mouseX >= itemX
                            && mouseX <= itemX + 74
                            && mouseY >= itemY
                            && mouseY <= itemY + 33) {

                        int rawId = filteredItems.get(i);

                        if (client != null
                                && client.interactionManager != null) {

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

        // Нажатие на реальный слот цели открывает каталог.
        if (button == 0) {
            int slotX = x + 367;
            int slotY = y + 67;

            if (mouseX >= slotX
                    && mouseX <= slotX + 18
                    && mouseY >= slotY
                    && mouseY <= slotY + 18) {

                openSelector();

                return true;
            }
        }

        return super.mouseClicked(
                mouseX,
                mouseY,
                button
        );
    }

    // --------------------------------------------------
    // КЛАВИАТУРА
    // --------------------------------------------------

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

            if (focused == searchField) {
                boolean handled = searchField.keyPressed(
                        keyCode,
                        scanCode,
                        modifiers
                );

                if (handled) {
                    updateCatalog();
                }

                return true;
            }

            if (focused == minPriceField) {
                boolean handled = minPriceField.keyPressed(
                        keyCode,
                        scanCode,
                        modifiers
                );

                if (handled) {
                    updateCatalog();
                }

                return true;
            }

            if (focused == maxPriceField) {
                boolean handled = maxPriceField.keyPressed(
                        keyCode,
                        scanCode,
                        modifiers
                );

                if (handled) {
                    updateCatalog();
                }

                return true;
            }

            return true;
        }

        return super.keyPressed(
                keyCode,
                scanCode,
                modifiers
        );
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (selectorOpen) {
            Element focused = getFocused();

            if (focused == searchField) {
                boolean handled = searchField.charTyped(
                        chr,
                        modifiers
                );

                if (handled) {
                    updateCatalog();
                }

                return true;
            }

            if (focused == minPriceField) {
                boolean handled = minPriceField.charTyped(
                        chr,
                        modifiers
                );

                if (handled) {
                    updateCatalog();
                }

                return true;
            }

            if (focused == maxPriceField) {
                boolean handled = maxPriceField.charTyped(
                        chr,
                        modifiers
                );

                if (handled) {
                    updateCatalog();
                }

                return true;
            }

            return true;
        }

        return super.charTyped(
                chr,
                modifiers
        );
    }

    // --------------------------------------------------
    // ПРОКРУТКА КАТАЛОГА
    // --------------------------------------------------

    @Override
    public boolean mouseScrolled(
            double mouseX,
            double mouseY,
            double amount
    ) {
        if (selectorOpen) {
            if (amount < 0) {
                catalogPage = Math.min(
                        catalogPage + 1,
                        Math.max(
                                0,
                                (filteredItems.size() - 1) / 20
                        )
                );

            } else if (amount > 0) {
                catalogPage = Math.max(
                        0,
                        catalogPage - 1
                );
            }

            updateCatalog();

            return true;
        }

        return super.mouseScrolled(
                mouseX,
                mouseY,
                amount
        );
    }

    // --------------------------------------------------
    // RENDER
    // --------------------------------------------------

    @Override
    public void render(
            DrawContext context,
            int mouseX,
            int mouseY,
            float delta
    ) {
        updateAnimation();

        if (selectorOpen) {
            renderBackground(context);

            drawSelectorOverlay(context);

            searchField.render(
                    context,
                    mouseX,
                    mouseY,
                    delta
            );

            minPriceField.render(
                    context,
                    mouseX,
                    mouseY,
                    delta
            );

            maxPriceField.render(
                    context,
                    mouseX,
                    mouseY,
                    delta
            );

            previousButton.render(
                    context,
                    mouseX,
                    mouseY,
                    delta
            );

            nextButton.render(
                    context,
                    mouseX,
                    mouseY,
                    delta
            );

            closeButton.render(
                    context,
                    mouseX,
                    mouseY,
                    delta
            );

            return;
        }

        upgradeButton.active =
                !handler.getSlot(0).getStack().isEmpty()
                        && !handler.getSlot(1).getStack().isEmpty();

        for (ButtonWidget button : multiplierButtons) {
            button.active = !handler.getSlot(0).getStack().isEmpty();
        }

        renderBackground(context);

        super.render(
                context,
                mouseX,
                mouseY,
                delta
        );
    }
}
