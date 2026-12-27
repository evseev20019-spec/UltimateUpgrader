package com.example.ultimateupgrader;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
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
    private static final int STREAK_GREEN = 0xFF18C964;
    private static final int WHITE = 0xFFF1F3F5;
    private static final int MUTED = 0xFF858D9B;
    private static final int RED = 0xFFFF6262;
    private static final int ORANGE = 0xFFFFB347;
    private static final int SLOT_BORDER = 0xFF414957;

    private static final int SCREEN_WIDTH = 430;
    private static final int SCREEN_HEIGHT = 290;

    private static final long SPIN_DURATION_MS = 6000L;
    private static final float SPIN_ROTATIONS = 4.0f;

    private static final int MIN_QUANTITY = 1;
    private static final int MAX_QUANTITY = 64;

    private static final int QUANTITY_SLIDER_X = 300;
    private static final int QUANTITY_SLIDER_Y = 126;
    private static final int QUANTITY_SLIDER_WIDTH = 78;

    private static final int LOWER_PANEL_Y = 172;
    private static final int LOWER_PANEL_BOTTOM = 256;

    // Мини-каталог: 3 колонки и 2 строки.
    private static final int CATALOG_PAGE_SIZE = 6;
    private static final int CATALOG_COLUMNS = 3;
    private static final int CATALOG_START_X = 205;
    private static final int CATALOG_START_Y = 201;
    private static final int CATALOG_ITEM_WIDTH = 67;
    private static final int CATALOG_ITEM_HEIGHT = 24;
    private static final int CATALOG_COLUMN_GAP = 2;
    private static final int CATALOG_ROW_GAP = 1;

    private boolean settingsOpen = false;
    private boolean spinning = false;
    private boolean finishSent = false;
    private boolean quantitySliderDragging = false;

    private int selectedQuantity = 1;
    private int lastSourceCount = -1;

    private TextFieldWidget searchField;
    private TextFieldWidget minPriceField;
    private TextFieldWidget maxPriceField;

    private final TextFieldWidget[] settingFields =
            new TextFieldWidget[5];

    private final ButtonWidget[] settingTypeButtons =
            new ButtonWidget[5];

    private final boolean[] settingPercent =
            new boolean[5];

    private ButtonWidget upgradeButton;
    private ButtonWidget previousButton;
    private ButtonWidget nextButton;
    private ButtonWidget settingsButton;
    private ButtonWidget settingsSaveButton;
    private ButtonWidget settingsCancelButton;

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

        ItemStack existingTarget = handler.getSlot(1).getStack();

        if (!existingTarget.isEmpty()) {
            selectedQuantity = Math.max(
                    MIN_QUANTITY,
                    Math.min(MAX_QUANTITY, existingTarget.getCount())
            );
        }

        pricingContext = client != null && client.world != null
                ? UpgradeScreenHandler.createPricingContext(client.world)
                : null;

        createCatalogWidgets();
        createMultiplierButtons();
        createSettingsWidgets();
        createUpgradeButton();

        updateCatalog();
        syncQuantityWithSource();

        lastRollId = handler.getRollId();
    }

    // ------------------------------------------------------------
    // КНОПКА АПГРЕЙДА
    // ------------------------------------------------------------

    private void createUpgradeButton() {
        upgradeButton = ButtonWidget.builder(
                Text.literal("АПГРЕЙД"),
                button -> {
                    if (client == null
                            || client.interactionManager == null
                            || handler.isRollPending()
                            || spinning) {
                        return;
                    }

                    ItemStack source = handler.getSlot(0).getStack();
                    ItemStack target = handler.getSlot(1).getStack();

                    if (!UpgradeScreenHandler.isUpgradeAllowed(
                            source,
                            target,
                            pricingContext
                    )) {
                        return;
                    }

                    client.interactionManager.clickButton(
                            handler.syncId,
                            0
                    );
                }
        ).dimensions(
                x + 15,
                y + 140,
                125,
                22
        ).build();

        addDrawableChild(upgradeButton);
    }

    // ------------------------------------------------------------
    // КНОПКИ МНОЖИТЕЛЕЙ
    // ------------------------------------------------------------

    private void createMultiplierButtons() {
        multiplierButtons.clear();

        int startX = 148;
        int startY = 141;
        int buttonWidth = 40;
        int buttonHeight = 21;
        int horizontalGap = 4;

        for (int i = 0; i < 5; i++) {
            final int index = i;

            UpgradeButtonConfig.Setting setting =
                    UpgradeButtonConfig.get(i);

            int buttonX = startX + i * (buttonWidth + horizontalGap);

            ButtonWidget button = ButtonWidget.builder(
                    Text.literal(setting.getLabel()),
                    widget -> {
                        if (client == null
                                || client.interactionManager == null
                                || handler.isRollPending()
                                || spinning) {
                            return;
                        }

                        UpgradeButtonConfig.Setting current =
                                UpgradeButtonConfig.get(index);

                        if (!UpgradeButtonConfig.isValid(current)) {
                            return;
                        }

                        int valueCode;

                        if (current.percent) {
                            valueCode =
                                    UpgradeScreenHandler.CUSTOM_PERCENT_FLAG
                                            + (int) Math.round(
                                                    current.value
                                                            * UpgradeScreenHandler.CUSTOM_MULTIPLIER_SCALE
                                            );
                        } else {
                            valueCode = (int) Math.round(
                                    current.value
                                            * UpgradeScreenHandler.CUSTOM_MULTIPLIER_SCALE
                            );
                        }

                        int encodedId =
                                UpgradeScreenHandler.CUSTOM_MULTIPLIER_BUTTON_BASE
                                        + index
                                        * UpgradeScreenHandler.CUSTOM_MULTIPLIER_BUTTON_STRIDE
                                        + valueCode;

                        client.interactionManager.clickButton(
                                handler.syncId,
                                encodedId
                        );
                    }
            ).dimensions(
                    x + buttonX,
                    y + startY,
                    buttonWidth,
                    buttonHeight
            ).build();

            multiplierButtons.add(button);
            addDrawableChild(button);
        }

        settingsButton = ButtonWidget.builder(
                Text.literal("⚙"),
                button -> openSettings()
        ).dimensions(
                x + startX + 5 * (buttonWidth + horizontalGap),
                y + startY,
                buttonWidth,
                buttonHeight
        ).build();

        addDrawableChild(settingsButton);
    }

    // ------------------------------------------------------------
    // МИНИ-КАТАЛОГ РЯДОМ С ИНВЕНТАРЁМ
    // ------------------------------------------------------------

    private void createCatalogWidgets() {

        // Поиск по названию.
        searchField = new TextFieldWidget(
                textRenderer,
                x + 205,
                y + 178,
                85,
                17,
                Text.literal("Название")
        );

        searchField.setMaxLength(64);
        searchField.setPlaceholder(Text.literal("Название"));
        searchField.setChangedListener(value -> {
            catalogPage = 0;
            updateCatalog();
        });

        addDrawableChild(searchField);

        // Минимальная стоимость.
        minPriceField = new TextFieldWidget(
                textRenderer,
                x + 292,
                y + 178,
                37,
                17,
                Text.literal("От")
        );

        minPriceField.setMaxLength(9);
        minPriceField.setPlaceholder(Text.literal("От"));
        minPriceField.setTextPredicate(value ->
                value.isEmpty() || value.matches("\\d{0,9}")
        );

        minPriceField.setChangedListener(value -> {
            catalogPage = 0;
            updateCatalog();
        });

        addDrawableChild(minPriceField);

        // Максимальная стоимость.
        maxPriceField = new TextFieldWidget(
                textRenderer,
                x + 331,
                y + 178,
                37,
                17,
                Text.literal("До")
        );

        maxPriceField.setMaxLength(9);
        maxPriceField.setPlaceholder(Text.literal("До"));
        maxPriceField.setTextPredicate(value ->
                value.isEmpty() || value.matches("\\d{0,9}")
        );

        maxPriceField.setChangedListener(value -> {
            catalogPage = 0;
            updateCatalog();
        });

        addDrawableChild(maxPriceField);

        // Переключение страниц.
        previousButton = ButtonWidget.builder(
                Text.literal("<"),
                button -> {
                    if (catalogPage > 0) {
                        catalogPage--;
                    }
                }
        ).dimensions(
                x + 370,
                y + 178,
                18,
                17
        ).build();

        nextButton = ButtonWidget.builder(
                Text.literal(">"),
                button -> {
                    if ((catalogPage + 1) * CATALOG_PAGE_SIZE
                            < filteredItems.size()) {
                        catalogPage++;
                    }
                }
        ).dimensions(
                x + 390,
                y + 178,
                18,
                17
        ).build();

        addDrawableChild(previousButton);
        addDrawableChild(nextButton);
    }

    private void updateCatalog() {
        filteredItems.clear();

        if (searchField == null
                || minPriceField == null
                || maxPriceField == null) {
            return;
        }

        String search = searchField.getText()
                .trim()
                .toLowerCase(Locale.ROOT);

        int minPrice = parsePrice(minPriceField.getText(), 0);
        int maxPrice = parsePrice(
                maxPriceField.getText(),
                Integer.MAX_VALUE
        );

        if (minPrice > maxPrice) {
            return;
        }

        for (Item item : UpgradeScreenHandler.getCatalog()) {
            ItemStack stack = new ItemStack(item);

            String name = stack.getName().getString()
                    .toLowerCase(Locale.ROOT);

            String id = Registries.ITEM.getId(item).toString()
                    .toLowerCase(Locale.ROOT);

            if (!search.isEmpty()
                    && !name.contains(search)
                    && !id.contains(search)) {
                continue;
            }

            int price = UpgradeScreenHandler.getItemValue(
                    stack,
                    pricingContext
            );

            if (price < minPrice || price > maxPrice) {
                continue;
            }

            filteredItems.add(Registries.ITEM.getRawId(item));
        }

        int maxPage = Math.max(
                0,
                (filteredItems.size() - 1) / CATALOG_PAGE_SIZE
        );

        catalogPage = Math.min(catalogPage, maxPage);
    }

    private int parsePrice(String value, int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private void drawMiniCatalog(DrawContext context) {
        int panelLeft = x + 198;
        int panelTop = y + 174;
        int panelRight = x + 413;
        int panelBottom = y + 254;

        context.fill(
                panelLeft,
                panelTop,
                panelRight,
                panelBottom,
                0xFF151920
        );

        context.fill(
                panelLeft,
                panelTop,
                panelRight,
                panelTop + 1,
                0xFF343B47
        );

        int start = catalogPage * CATALOG_PAGE_SIZE;
        int end = Math.min(
                start + CATALOG_PAGE_SIZE,
                filteredItems.size()
        );

        for (int i = start; i < end; i++) {
            int index = i - start;

            int column = index % CATALOG_COLUMNS;
            int row = index / CATALOG_COLUMNS;

            int itemX = x + CATALOG_START_X
                    + column * (CATALOG_ITEM_WIDTH + CATALOG_COLUMN_GAP);

            int itemY = y + CATALOG_START_Y
                    + row * (CATALOG_ITEM_HEIGHT + CATALOG_ROW_GAP);

            int rawId = filteredItems.get(i);

            if (rawId < 0 || rawId >= Registries.ITEM.size()) {
                continue;
            }

            Item item = Registries.ITEM.get(rawId);

            if (item == null) {
                continue;
            }

            ItemStack stack = new ItemStack(item);

            ItemStack currentTarget = handler.getSlot(1).getStack();

            boolean selected = !currentTarget.isEmpty()
                    && currentTarget.getItem() == item;

            boolean hovered =
                    context.getScaledWindowWidth() >= 0
                            && false;

            int background = selected
                    ? 0xFF35452B
                    : PANEL_LIGHT;

            context.fill(
                    itemX,
                    itemY,
                    itemX + CATALOG_ITEM_WIDTH,
                    itemY + CATALOG_ITEM_HEIGHT,
                    background
            );

            if (selected) {
                context.fill(
                        itemX,
                        itemY,
                        itemX + CATALOG_ITEM_WIDTH,
                        itemY + 1,
                        ACCENT
                );
            }

            context.drawItem(stack, itemX + 3, itemY + 4);

            context.drawText(
                    textRenderer,
                    shorten(stack.getName().getString(), 7),
                    itemX + 21,
                    itemY + 2,
                    WHITE,
                    false
            );

            int price = UpgradeScreenHandler.getItemValue(
                    stack,
                    pricingContext
            );

            context.drawText(
                    textRenderer,
                    formatCompactPrice(price) + " UC",
                    itemX + 21,
                    itemY + 13,
                    ACCENT,
                    false
            );
        }

        if (filteredItems.isEmpty()) {
            context.drawText(
                    textRenderer,
                    "Ничего не найдено",
                    x + 250,
                    y + 220,
                    MUTED,
                    false
            );
        }

        String countText = filteredItems.size()
                + " предметов";

        context.drawText(
                textRenderer,
                countText,
                x + 205,
                y + 244,
                MUTED,
                false
        );

        String pageText = (catalogPage + 1)
                + "/"
                + Math.max(
                        1,
                        (filteredItems.size() + CATALOG_PAGE_SIZE - 1)
                                / CATALOG_PAGE_SIZE
                );

        context.drawText(
                textRenderer,
                pageText,
                x + 390 - textRenderer.getWidth(pageText) / 2,
                y + 244,
                WHITE,
                false
        );
    }

    private boolean handleCatalogItemClick(
            double mouseX,
            double mouseY
    ) {
        int relativeX = (int) mouseX - x;
        int relativeY = (int) mouseY - y;

        int startX = CATALOG_START_X;
        int startY = CATALOG_START_Y;

        int column = (relativeX - startX)
                / (CATALOG_ITEM_WIDTH + CATALOG_COLUMN_GAP);

        int row = (relativeY - startY)
                / (CATALOG_ITEM_HEIGHT + CATALOG_ROW_GAP);

        if (column < 0 || column >= CATALOG_COLUMNS
                || row < 0 || row >= 2) {
            return false;
        }

        int itemX = startX
                + column * (CATALOG_ITEM_WIDTH + CATALOG_COLUMN_GAP);

        int itemY = startY
                + row * (CATALOG_ITEM_HEIGHT + CATALOG_ROW_GAP);

        if (relativeX < itemX
                || relativeX >= itemX + CATALOG_ITEM_WIDTH
                || relativeY < itemY
                || relativeY >= itemY + CATALOG_ITEM_HEIGHT) {
            return false;
        }

        int index = catalogPage * CATALOG_PAGE_SIZE
                + row * CATALOG_COLUMNS
                + column;

        if (index < 0 || index >= filteredItems.size()) {
            return false;
        }

        selectCatalogItem(filteredItems.get(index));
        return true;
    }

    private void selectCatalogItem(int rawId) {
        if (rawId < 0
                || rawId >= Registries.ITEM.size()
                || client == null
                || client.interactionManager == null
                || handler.isRollPending()
                || spinning
                || handler.isStreakActive()) {
            return;
        }

        Item item = Registries.ITEM.get(rawId);

        if (item == null
                || !UpgradeScreenHandler.isAllowedItem(new ItemStack(item))) {
            return;
        }

        int maximumQuantity = getMaximumQuantity();

        if (maximumQuantity <= 0) {
            return;
        }

        selectedQuantity = Math.max(
                MIN_QUANTITY,
                Math.min(maximumQuantity, selectedQuantity)
        );

        int encodedButtonId =
                UpgradeScreenHandler.SELECT_ITEM_QUANTITY_BUTTON_BASE
                        + selectedQuantity
                        * UpgradeScreenHandler.SELECT_ITEM_QUANTITY_MULTIPLIER
                        + rawId;

        client.interactionManager.clickButton(
                handler.syncId,
                encodedButtonId
        );
    }

    // ------------------------------------------------------------
    // НАСТРОЙКИ КНОПОК
    // ------------------------------------------------------------

    private void createSettingsWidgets() {
        int left = x + 75;
        int top = y + 85;

        for (int i = 0; i < 5; i++) {
            final int index = i;

            UpgradeButtonConfig.Setting setting =
                    UpgradeButtonConfig.get(i);

            settingPercent[i] = setting.percent;

            TextFieldWidget field = new TextFieldWidget(
                    textRenderer,
                    left + 165,
                    top + i * 27,
                    70,
                    20,
                    Text.literal("Значение")
            );

            field.setMaxLength(7);
            field.setText(UpgradeButtonConfig.format(setting.value));
            field.setTextPredicate(value ->
                    value.isEmpty()
                            || value.matches("\\d{0,3}(\\.\\d{0,2})?")
            );

            field.setChangedListener(value -> updateSettingsSaveState());

            settingFields[i] = field;
            addDrawableChild(field);

            ButtonWidget typeButton = ButtonWidget.builder(
                    Text.literal(setting.percent ? "%" : "x"),
                    button -> {
                        settingPercent[index] = !settingPercent[index];

                        settingFields[index].setText(
                                settingPercent[index] ? "75" : "1.5"
                        );

                        button.setMessage(Text.literal(
                                settingPercent[index] ? "%" : "x"
                        ));

                        updateSettingsSaveState();
                    }
            ).dimensions(
                    left + 245,
                    top + i * 27,
                    35,
                    20
            ).build();

            settingTypeButtons[i] = typeButton;
            addDrawableChild(typeButton);

            field.visible = false;
            typeButton.visible = false;
        }

        settingsSaveButton = ButtonWidget.builder(
                Text.literal("СОХРАНИТЬ"),
                button -> saveSettings()
        ).dimensions(
                x + 90,
                y + 235,
                115,
                22
        ).build();

        settingsCancelButton = ButtonWidget.builder(
                Text.literal("ОТМЕНА"),
                button -> closeSettings()
        ).dimensions(
                x + 225,
                y + 235,
                115,
                22
        ).build();

        settingsSaveButton.visible = false;
        settingsCancelButton.visible = false;

        addDrawableChild(settingsSaveButton);
        addDrawableChild(settingsCancelButton);
    }

    private void updateSettingsSaveState() {
        if (settingsSaveButton == null) {
            return;
        }

        boolean valid = true;

        for (int i = 0; i < 5; i++) {
            String text = settingFields[i].getText().trim();

            if (text.isEmpty()) {
                valid = false;
                break;
            }

            try {
                double value = Double.parseDouble(text);

                UpgradeButtonConfig.Setting setting =
                        new UpgradeButtonConfig.Setting(
                                settingPercent[i],
                                value
                        );

                if (!UpgradeButtonConfig.isValid(setting)) {
                    valid = false;
                    break;
                }

            } catch (NumberFormatException exception) {
                valid = false;
                break;
            }
        }

        settingsSaveButton.active = valid;
    }

    private void openSettings() {
        if (handler.isRollPending() || spinning) {
            return;
        }

        settingsOpen = true;

        for (int i = 0; i < 5; i++) {
            UpgradeButtonConfig.Setting setting =
                    UpgradeButtonConfig.get(i);

            settingPercent[i] = setting.percent;

            settingFields[i].setText(
                    UpgradeButtonConfig.format(setting.value)
            );

            settingTypeButtons[i].setMessage(
                    Text.literal(setting.percent ? "%" : "x")
            );

            settingFields[i].visible = true;
            settingTypeButtons[i].visible = true;
        }

        settingsSaveButton.visible = true;
        settingsCancelButton.visible = true;

        upgradeButton.visible = false;
        settingsButton.visible = false;

        for (ButtonWidget button : multiplierButtons) {
            button.visible = false;
        }

        searchField.visible = false;
        minPriceField.visible = false;
        maxPriceField.visible = false;
        previousButton.visible = false;
        nextButton.visible = false;

        setFocused(null);
        updateSettingsSaveState();
    }

    private void closeSettings() {
        settingsOpen = false;

        for (TextFieldWidget field : settingFields) {
            field.visible = false;
            field.setFocused(false);
        }

        for (ButtonWidget button : settingTypeButtons) {
            button.visible = false;
        }

        settingsSaveButton.visible = false;
        settingsCancelButton.visible = false;

        upgradeButton.visible = true;
        settingsButton.visible = true;

        for (ButtonWidget button : multiplierButtons) {
            button.visible = true;
        }

        searchField.visible = true;
        minPriceField.visible = true;
        maxPriceField.visible = true;
        previousButton.visible = true;
        nextButton.visible = true;

        setFocused(null);
    }

    private void saveSettings() {
        UpgradeButtonConfig.Setting[] newSettings =
                new UpgradeButtonConfig.Setting[5];

        for (int i = 0; i < 5; i++) {
            try {
                double value = Double.parseDouble(
                        settingFields[i].getText().trim()
                );

                newSettings[i] = new UpgradeButtonConfig.Setting(
                        settingPercent[i],
                        value
                );

                if (!UpgradeButtonConfig.isValid(newSettings[i])) {
                    updateSettingsSaveState();
                    return;
                }

            } catch (NumberFormatException exception) {
                updateSettingsSaveState();
                return;
            }
        }

        if (!UpgradeButtonConfig.setAll(newSettings)) {
            updateSettingsSaveState();
            return;
        }

        for (int i = 0; i < 5; i++) {
            multiplierButtons.get(i).setMessage(
                    Text.literal(UpgradeButtonConfig.get(i).getLabel())
            );
        }

        closeSettings();
    }

    // ------------------------------------------------------------
    // АНИМАЦИЯ КОЛЕСА
    // ------------------------------------------------------------

    private float normalizeAngle(float angle) {
        angle %= 360.0f;

        if (angle < 0) {
            angle += 360.0f;
        }

        return angle;
    }

    private float getGreenHalfAngle(float chance) {
        return Math.min(30.0f, chance) * 1.8f;
    }

    private void startWheelAnimation() {
        float chance = Math.max(
                0.0f,
                Math.min(
                        100.0f,
                        handler.getChanceTenths() / 10.0f
                )
        );

        int result = handler.getRollSuccess();

        float successHalfAngle = chance * 1.8f;

        float greenHalfAngle = Math.min(
                getGreenHalfAngle(chance),
                successHalfAngle
        );

        float targetAngle;

        if (result == 2) {
            float offset = (float) (
                    (Math.random() * 2.0 - 1.0)
                            * Math.max(0.0, greenHalfAngle - 1.5f)
            );

            targetAngle = 90.0f + offset;

        } else if (result == 1) {
            float available = Math.max(
                    0.0f,
                    successHalfAngle - greenHalfAngle
            );

            float offset = greenHalfAngle + available * 0.5f;

            if (available > 1.0f) {
                offset = greenHalfAngle + 0.5f
                        + (float) Math.random() * (available - 1.0f);
            }

            if (Math.random() < 0.5) {
                offset = -offset;
            }

            targetAngle = 90.0f + offset;

        } else {
            float failureHalfAngle = (100.0f - chance) * 1.8f;

            float offset = (float) (
                    (Math.random() * 2.0 - 1.0)
                            * Math.max(0.0, failureHalfAngle - 2.0f)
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

        finishSent = false;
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

            if (!finishSent
                    && client != null
                    && client.interactionManager != null) {

                finishSent = true;

                client.interactionManager.clickButton(
                        handler.syncId,
                        UpgradeScreenHandler.FINISH_ROLL_BUTTON_ID
                );
            }
        }
    }

    private void drawPointerLine(
            DrawContext context,
            int x1,
            int y1,
            int x2,
            int y2,
            int thickness,
            int color
    ) {
        int steps = Math.max(
                Math.abs(x2 - x1),
                Math.abs(y2 - y1)
        );

        for (int i = 0; i <= steps; i++) {
            float progress = steps == 0 ? 0.0f : i / (float) steps;

            int px = Math.round(x1 + (x2 - x1) * progress);
            int py = Math.round(y1 + (y2 - y1) * progress);

            context.fill(
                    px - thickness / 2,
                    py - thickness / 2,
                    px + thickness / 2 + 1,
                    py + thickness / 2 + 1,
                    color
            );
        }
    }

    private void drawWheelPointer(
            DrawContext context,
            int centerX,
            int centerY,
            int radius
    ) {
        double radians = Math.toRadians(pointerAngle);

        double directionX = Math.cos(radians);
        double directionY = Math.sin(radians);

        double perpendicularX = -directionY;
        double perpendicularY = directionX;

        int tipDistance = radius - radius / 12;
        int neckDistance = radius + 2;
        int baseDistance = radius + 12;

        int tipX = centerX + (int) Math.round(directionX * tipDistance);
        int tipY = centerY + (int) Math.round(directionY * tipDistance);

        int neckX = centerX + (int) Math.round(directionX * neckDistance);
        int neckY = centerY + (int) Math.round(directionY * neckDistance);

        int baseX = centerX + (int) Math.round(directionX * baseDistance);
        int baseY = centerY + (int) Math.round(directionY * baseDistance);

        int leftBaseX = baseX + (int) Math.round(perpendicularX * 2);
        int leftBaseY = baseY + (int) Math.round(perpendicularY * 2);

        int rightBaseX = baseX - (int) Math.round(perpendicularX * 2);
        int rightBaseY = baseY - (int) Math.round(perpendicularY * 2);

        int leftHeadX = neckX + (int) Math.round(perpendicularX * 4);
        int leftHeadY = neckY + (int) Math.round(perpendicularY * 4);

        int rightHeadX = neckX - (int) Math.round(perpendicularX * 4);
        int rightHeadY = neckY - (int) Math.round(perpendicularY * 4);

        drawPointerLine(context, baseX + 1, baseY + 1,
                neckX + 1, neckY + 1, 4, 0xFF080A0D);

        drawPointerLine(context, baseX, baseY,
                neckX, neckY, 4, 0xFF111318);

        drawPointerLine(context, baseX, baseY,
                neckX, neckY, 2, RED);

        drawPointerLine(context, leftHeadX, leftHeadY,
                tipX, tipY, 5, 0xFF111318);

        drawPointerLine(context, rightHeadX, rightHeadY,
                tipX, tipY, 5, 0xFF111318);

        drawPointerLine(context, leftHeadX, leftHeadY,
                tipX, tipY, 2, RED);

        drawPointerLine(context, rightHeadX, rightHeadY,
                tipX, tipY, 2, 0xFFFF8585);

        drawPointerLine(context, leftHeadX, leftHeadY,
                rightHeadX, rightHeadY, 2, RED);

        drawPointerLine(context, leftBaseX, leftBaseY,
                rightBaseX, rightBaseY, 2, 0xFF111318);
    }

    private void drawCircle(
            DrawContext context,
            int centerX,
            int centerY,
            int radius,
            int color
    ) {
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.floor(
                    Math.sqrt(radius * radius - dy * dy)
            );

            context.fill(
                    centerX - dx,
                    centerY + dy,
                    centerX + dx + 1,
                    centerY + dy + 1,
                    color
            );
        }
    }

    private float getAngleDistance(float angle, float target) {
        return Math.abs(
                normalizeAngle(angle - target + 180.0f) - 180.0f
        );
    }

    private void drawRing(
            DrawContext context,
            int centerX,
            int centerY,
            int radius,
            int thickness,
            int baseColor,
            float chance,
            float greenHalfAngle
    ) {
        int outerRadius = radius;
        int innerRadius = Math.max(0, radius - thickness);

        int outerRadiusSquared = outerRadius * outerRadius;
        int innerRadiusSquared = innerRadius * innerRadius;

        float successHalfAngle = chance * 1.8f;

        float actualGreenHalfAngle = Math.min(
                greenHalfAngle,
                successHalfAngle
        );

        for (int dy = -outerRadius; dy <= outerRadius; dy++) {
            int runStart = Integer.MIN_VALUE;
            int runColor = 0;

            for (int dx = -outerRadius; dx <= outerRadius; dx++) {
                int distanceSquared = dx * dx + dy * dy;

                boolean insideRing =
                        distanceSquared <= outerRadiusSquared
                                && distanceSquared >= innerRadiusSquared;

                if (!insideRing) {
                    if (runStart != Integer.MIN_VALUE) {
                        context.fill(
                                centerX + runStart,
                                centerY + dy,
                                centerX + dx,
                                centerY + dy + 1,
                                runColor
                        );

                        runStart = Integer.MIN_VALUE;
                    }

                    continue;
                }

                double angle = Math.toDegrees(Math.atan2(dy, dx));
                float normalizedAngle = normalizeAngle((float) angle);

                float distance = getAngleDistance(
                        normalizedAngle,
                        90.0f
                );

                boolean successSector = chance > 0.0f
                        && distance <= successHalfAngle;

                boolean specialGreenSector = successSector
                        && distance <= actualGreenHalfAngle;

                int pixelColor = specialGreenSector
                        ? STREAK_GREEN
                        : successSector ? WHITE : baseColor;

                if (runStart == Integer.MIN_VALUE) {
                    runStart = dx;
                    runColor = pixelColor;

                } else if (runColor != pixelColor) {
                    context.fill(
                            centerX + runStart,
                            centerY + dy,
                            centerX + dx,
                            centerY + dy + 1,
                            runColor
                    );

                    runStart = dx;
                    runColor = pixelColor;
                }
            }

            if (runStart != Integer.MIN_VALUE) {
                context.fill(
                        centerX + runStart,
                        centerY + dy,
                        centerX + outerRadius + 1,
                        centerY + dy + 1,
                        runColor
                );
            }
        }
    }

    private void drawGreenSectorExtension(
            DrawContext context,
            int centerX,
            int centerY,
            float greenHalfAngle
    ) {
        int innerRadius = 43;
        int outerRadius = 48;

        int innerSquared = innerRadius * innerRadius;
        int outerSquared = outerRadius * outerRadius;

        for (int dy = -outerRadius; dy <= outerRadius; dy++) {
            int runStart = Integer.MIN_VALUE;

            for (int dx = -outerRadius; dx <= outerRadius; dx++) {
                int distanceSquared = dx * dx + dy * dy;

                boolean inside = distanceSquared >= innerSquared
                        && distanceSquared <= outerSquared;

                if (!inside) {
                    if (runStart != Integer.MIN_VALUE) {
                        context.fill(
                                centerX + runStart,
                                centerY + dy,
                                centerX + dx,
                                centerY + dy + 1,
                                STREAK_GREEN
                        );

                        runStart = Integer.MIN_VALUE;
                    }

                    continue;
                }

                float angle = normalizeAngle(
                        (float) Math.toDegrees(Math.atan2(dy, dx))
                );

                boolean insideGreen = getAngleDistance(angle, 90.0f)
                        <= greenHalfAngle;

                if (insideGreen) {
                    if (runStart == Integer.MIN_VALUE) {
                        runStart = dx;
                    }
                } else if (runStart != Integer.MIN_VALUE) {
                    context.fill(
                            centerX + runStart,
                            centerY + dy,
                            centerX + dx,
                            centerY + dy + 1,
                            STREAK_GREEN
                    );

                    runStart = Integer.MIN_VALUE;
                }
            }

            if (runStart != Integer.MIN_VALUE) {
                context.fill(
                        centerX + runStart,
                        centerY + dy,
                        centerX + outerRadius + 1,
                        centerY + dy + 1,
                        STREAK_GREEN
                );
            }
        }
    }

    private void drawChanceWheel(DrawContext context) {
        int centerX = x + 214;
        int centerY = y + 75;

        int radius = 53;

        float chance = Math.max(
                0.0f,
                Math.min(
                        100.0f,
                        handler.getChanceTenths() / 10.0f
                )
        );

        float greenHalfAngle = getGreenHalfAngle(chance);

        drawRing(context, centerX, centerY, radius,
                7, 0xFF0B0D11, chance, greenHalfAngle);

        drawRing(context, centerX, centerY, radius - 1,
                5, 0xFF555F6D, chance, greenHalfAngle);

        drawRing(context, centerX, centerY, radius - 7,
                2, 0xFF303844, chance, greenHalfAngle);

        drawCircle(context, centerX, centerY, 42, 0xFF101318);
        drawCircle(context, centerX, centerY, 38, PANEL_LIGHT);
        drawCircle(context, centerX, centerY, 34, 0xFF1A2028);

        if (chance > 0.0f) {
            drawGreenSectorExtension(
                    context,
                    centerX,
                    centerY,
                    greenHalfAngle
            );
        }

        drawWheelPointer(context, centerX, centerY, radius);

        if (handler.isStreakActive()) {
            String streakLabel = "STREAK";
            String multiplier = handler.getStreakLevel() + "x";
            String defuseLabel = "DEFUSE KIT";
            String defuseCount = String.valueOf(handler.getDefuseKits());

            context.drawText(
                    textRenderer,
                    streakLabel,
                    centerX - textRenderer.getWidth(streakLabel) / 2,
                    centerY - 25,
                    WHITE,
                    false
            );

            context.drawText(
                    textRenderer,
                    multiplier,
                    centerX - textRenderer.getWidth(multiplier) / 2,
                    centerY - 12,
                    STREAK_GREEN,
                    false
            );

            context.drawText(
                    textRenderer,
                    defuseLabel,
                    centerX - textRenderer.getWidth(defuseLabel) / 2,
                    centerY + 3,
                    MUTED,
                    false
            );

            int shieldX = centerX - 13;
            int shieldY = centerY + 17;

            drawDefuseShield(context, shieldX, shieldY);

            context.drawText(
                    textRenderer,
                    defuseCount,
                    centerX + 3,
                    centerY + 19,
                    WHITE,
                    false
            );

        } else {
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
        }
    }

    private void drawDefuseShield(DrawContext context, int left, int top) {
        context.fill(left + 2, top, left + 10, top + 2, STREAK_GREEN);
        context.fill(left, top + 2, left + 12, top + 7, STREAK_GREEN);
        context.fill(left + 1, top + 7, left + 11, top + 10, STREAK_GREEN);
        context.fill(left + 3, top + 10, left + 9, top + 13, STREAK_GREEN);
        context.fill(left + 5, top + 13, left + 7, top + 15, STREAK_GREEN);

        context.fill(left + 4, top + 3, left + 8, top + 5, 0xFF075C32);
        context.fill(left + 5, top + 5, left + 7, top + 9, 0xFF075C32);
        context.fill(left + 5, top + 9, left + 7, top + 11, 0xFF075C32);
    }

    private void drawWheelStatus(DrawContext context) {
        String status;
        int color;

        if (spinning || handler.isRollPending()) {
            status = "Крутим...";
            color = ORANGE;

        } else if (handler.getRollId() > 0
                && handler.getSlot(0).getStack().isEmpty()) {

            if (handler.getRollSuccess() == 2) {
                status = "STREAK!";
                color = STREAK_GREEN;

            } else if (handler.getRollSuccess() == 1) {
                status = "Удача!";
                color = ACCENT;

            } else {
                status = "Не повезло";
                color = RED;
            }

        } else {
            status = "Шанс";
            color = MUTED;
        }

        context.drawText(
                textRenderer,
                status,
                214 - textRenderer.getWidth(status) / 2,
                80,
                color,
                false
        );
    }

    // ------------------------------------------------------------
    // ОТРИСОВКА ПАНЕЛЕЙ И СЛОТОВ
    // ------------------------------------------------------------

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

    private void drawAllSlotFrames(DrawContext context) {
        for (Slot slot : handler.slots) {
            drawSlotFrame(
                    context,
                    x + slot.x - 1,
                    y + slot.y - 1
            );
        }
    }

    private void drawMainBackground(DrawContext context) {
        drawPanel(context, x + 15, y + 15, x + 150, y + 135);
        drawPanel(context, x + 155, y + 15, x + 275, y + 135);
        drawPanel(context, x + 280, y + 15, x + 415, y + 135);

        context.fill(x + 15, y + 15, x + 150, y + 18, ACCENT);
        context.fill(x + 155, y + 15, x + 275, y + 18, ACCENT);
        context.fill(x + 280, y + 15, x + 415, y + 18, ACCENT);

        // Общая панель инвентаря.
        // Отдельной полосы под кнопками больше нет.
        drawPanel(
                context,
                x + 15,
                y + LOWER_PANEL_Y,
                x + 415,
                y + LOWER_PANEL_BOTTOM
        );

        drawChanceWheel(context);
        drawAllSlotFrames(context);
    }

    // ------------------------------------------------------------
    // ПОЛЗУНОК КОЛИЧЕСТВА
    // ------------------------------------------------------------

    private int getMaximumQuantity() {
        ItemStack source = handler.getSlot(0).getStack();

        if (source.isEmpty()) {
            return 0;
        }

        return Math.max(
                MIN_QUANTITY,
                Math.min(MAX_QUANTITY, source.getCount())
        );
    }

    private void syncQuantityWithSource() {
        ItemStack source = handler.getSlot(0).getStack();
        int sourceCount = source.isEmpty() ? 0 : source.getCount();

        if (sourceCount == lastSourceCount) {
            return;
        }

        lastSourceCount = sourceCount;

        if (sourceCount <= 0) {
            selectedQuantity = MIN_QUANTITY;
            return;
        }

        selectedQuantity = Math.max(
                MIN_QUANTITY,
                Math.min(sourceCount, selectedQuantity)
        );

        ItemStack target = handler.getSlot(1).getStack();

        if (!target.isEmpty()
                && target.getCount() != selectedQuantity) {
            sendQuantitySelection(target);
        }
    }

    private void drawQuantitySlider(DrawContext context) {
        int trackLeft = QUANTITY_SLIDER_X;
        int trackRight = QUANTITY_SLIDER_X + QUANTITY_SLIDER_WIDTH;
        int trackY = QUANTITY_SLIDER_Y;

        int maximumQuantity = getMaximumQuantity();
        boolean enabled = maximumQuantity > 0;

        context.fill(
                trackLeft,
                trackY,
                trackRight,
                trackY + 4,
                enabled ? 0xFF080A0D : 0xFF252A32
        );

        float progress = 0.0f;

        if (maximumQuantity > MIN_QUANTITY) {
            progress = (selectedQuantity - MIN_QUANTITY)
                    / (float) (maximumQuantity - MIN_QUANTITY);
        }

        int knobX = trackLeft
                + Math.round(progress * QUANTITY_SLIDER_WIDTH);

        context.fill(
                trackLeft,
                trackY,
                knobX + 1,
                trackY + 4,
                enabled ? ACCENT : MUTED
        );

        drawCircle(
                context,
                knobX,
                trackY + 2,
                3,
                enabled ? 0xFF080A0D : 0xFF252A32
        );

        drawCircle(
                context,
                knobX,
                trackY + 2,
                2,
                enabled ? WHITE : MUTED
        );
    }

    private boolean isMouseOverQuantitySlider(
            double mouseX,
            double mouseY
    ) {
        if (getMaximumQuantity() <= 0
                || handler.isRollPending()
                || spinning
                || handler.isStreakActive()) {
            return false;
        }

        double left = x + QUANTITY_SLIDER_X - 3;
        double right = x + QUANTITY_SLIDER_X
                + QUANTITY_SLIDER_WIDTH + 3;

        double top = y + QUANTITY_SLIDER_Y - 5;
        double bottom = y + QUANTITY_SLIDER_Y + 9;

        return mouseX >= left
                && mouseX <= right
                && mouseY >= top
                && mouseY <= bottom;
    }

    private void updateQuantityFromMouse(double mouseX) {
        int maximumQuantity = getMaximumQuantity();

        if (maximumQuantity <= 0
                || handler.isRollPending()
                || spinning
                || handler.isStreakActive()) {
            return;
        }

        double trackLeft = x + QUANTITY_SLIDER_X;
        double trackRight = trackLeft + QUANTITY_SLIDER_WIDTH;

        double progress = (mouseX - trackLeft)
                / QUANTITY_SLIDER_WIDTH;

        progress = Math.max(0.0, Math.min(1.0, progress));

        int newQuantity = MIN_QUANTITY;

        if (maximumQuantity > MIN_QUANTITY) {
            newQuantity += (int) Math.round(
                    progress * (maximumQuantity - MIN_QUANTITY)
            );
        }

        newQuantity = Math.max(
                MIN_QUANTITY,
                Math.min(maximumQuantity, newQuantity)
        );

        if (newQuantity == selectedQuantity) {
            return;
        }

        selectedQuantity = newQuantity;

        ItemStack target = handler.getSlot(1).getStack();

        if (!target.isEmpty()) {
            sendQuantitySelection(target);
        }
    }

    private void sendQuantitySelection(ItemStack target) {
        if (target.isEmpty()
                || client == null
                || client.interactionManager == null
                || handler.isRollPending()) {
            return;
        }

        int maximumQuantity = getMaximumQuantity();

        if (maximumQuantity <= 0) {
            return;
        }

        selectedQuantity = Math.max(
                MIN_QUANTITY,
                Math.min(maximumQuantity, selectedQuantity)
        );

        int rawId = Registries.ITEM.getRawId(target.getItem());

        int encodedButtonId =
                UpgradeScreenHandler.SELECT_ITEM_QUANTITY_BUTTON_BASE
                        + selectedQuantity
                        * UpgradeScreenHandler.SELECT_ITEM_QUANTITY_MULTIPLIER
                        + rawId;

        client.interactionManager.clickButton(
                handler.syncId,
                encodedButtonId
        );
    }

    // ------------------------------------------------------------
    // ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ
    // ------------------------------------------------------------

    private String formatCompactPrice(int price) {
        if (price >= 1_000_000) {
            return String.format(
                    Locale.ROOT,
                    "%.1fm",
                    price / 1_000_000.0
            );
        }

        if (price >= 10_000) {
            return (price / 1000) + "k";
        }

        if (price >= 1_000) {
            return String.format(
                    Locale.ROOT,
                    "%.1fk",
                    price / 1000.0
            );
        }

        return String.valueOf(price);
    }

    private String shorten(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(0, maxLength - 2) + "..";
    }

    // ------------------------------------------------------------
    // ЭКРАН НАСТРОЕК
    // ------------------------------------------------------------

    private void drawSettingsOverlay(DrawContext context) {
        context.fill(
                x,
                y,
                x + backgroundWidth,
                y + backgroundHeight,
                BACKGROUND
        );

        context.fill(
                x + 55,
                y + 45,
                x + 375,
                y + 260,
                PANEL
        );

        context.fill(
                x + 55,
                y + 45,
                x + 375,
                y + 48,
                ACCENT
        );

        String title = "НАСТРОЙКА КНОПОК";

        context.drawText(
                textRenderer,
                title,
                x + 215 - textRenderer.getWidth(title) / 2,
                y + 59,
                WHITE,
                false
        );

        context.drawText(
                textRenderer,
                "Кнопка",
                x + 90,
                y + 73,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "Значение",
                x + 240,
                y + 73,
                MUTED,
                false
        );

        for (int i = 0; i < 5; i++) {
            int rowY = y + 88 + i * 27;

            context.drawText(
                    textRenderer,
                    "Кнопка " + (i + 1),
                    x + 90,
                    rowY + 6,
                    WHITE,
                    false
            );
        }

        String hint = "Проценты: 1–90. Множитель: 1.2–100.";

        context.drawText(
                textRenderer,
                hint,
                x + 215 - textRenderer.getWidth(hint) / 2,
                y + 225,
                MUTED,
                false
        );
    }

    // ------------------------------------------------------------
    // РЕНДЕР ОСНОВНОГО ЭКРАНА
    // ------------------------------------------------------------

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

        if (!settingsOpen) {
            drawMainBackground(context);
        }
    }

    @Override
    protected void drawForeground(
            DrawContext context,
            int mouseX,
            int mouseY
    ) {
        if (settingsOpen) {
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
                90,
                input.isEmpty() ? MUTED : WHITE,
                false
        );

        if (!target.isEmpty()) {
            context.drawText(
                    textRenderer,
                    shorten(target.getName().getString(), 18)
                            + " x" + target.getCount(),
                    300,
                    90,
                    WHITE,
                    false
            );

            int price = UpgradeScreenHandler.getItemValue(
                    target,
                    pricingContext
            );

            context.drawText(
                    textRenderer,
                    price + " UC",
                    300,
                    105,
                    ACCENT,
                    false
            );
        }

        drawQuantitySlider(context);

        if (!input.isEmpty()) {
            int price = UpgradeScreenHandler.getItemValue(
                    input,
                    pricingContext
            );

            context.drawText(
                    textRenderer,
                    price + " UC",
                    20,
                    105,
                    ACCENT,
                    false
            );
        }

        drawWheelStatus(context);

        // Заголовок расположен над реальной сеткой инвентаря.
        context.drawText(
                textRenderer,
                "ИНВЕНТАРЬ",
                110 - textRenderer.getWidth("ИНВЕНТАРЬ") / 2,
                165,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "КАТАЛОГ",
                305 - textRenderer.getWidth("КАТАЛОГ") / 2,
                165,
                MUTED,
                false
        );
    }

    @Override
    protected void drawMouseoverTooltip(
            DrawContext context,
            int mouseX,
            int mouseY
    ) {
        if (settingsOpen) {
            return;
        }

        super.drawMouseoverTooltip(context, mouseX, mouseY);
    }

    // ------------------------------------------------------------
    // ОБРАБОТКА МЫШИ
    // ------------------------------------------------------------

    @Override
    public boolean mouseClicked(
            double mouseX,
            double mouseY,
            int button
    ) {
        if (settingsOpen) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        // Выбор предмета из мини-каталога.
        if (button == 0
                && !handler.isRollPending()
                && !spinning
                && !handler.isStreakActive()
                && handleCatalogItemClick(mouseX, mouseY)) {
            return true;
        }

        // Слот цели больше НЕ открывает каталог.
        // Он остаётся обычным заблокированным слотом.

        if (button == 0 && isMouseOverQuantitySlider(mouseX, mouseY)) {
            quantitySliderDragging = true;
            updateQuantityFromMouse(mouseX);
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(
            double mouseX,
            double mouseY,
            int button
    ) {
        if (button == 0 && quantitySliderDragging) {
            quantitySliderDragging = false;
            return true;
        }

        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(
            double mouseX,
            double mouseY,
            int button,
            double deltaX,
            double deltaY
    ) {
        if (button == 0 && quantitySliderDragging) {
            updateQuantityFromMouse(mouseX);
            return true;
        }

        return super.mouseDragged(
                mouseX,
                mouseY,
                button,
                deltaX,
                deltaY
        );
    }

    @Override
    public boolean keyPressed(
            int keyCode,
            int scanCode,
            int modifiers
    ) {
        if (settingsOpen && keyCode == 256) {
            closeSettings();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ------------------------------------------------------------
    // ФИНАЛЬНЫЙ РЕНДЕР
    // ------------------------------------------------------------

    @Override
    public void render(
            DrawContext context,
            int mouseX,
            int mouseY,
            float delta
    ) {
        updateAnimation();
        syncQuantityWithSource();

        if (settingsOpen) {
            drawSettingsOverlay(context);

            for (TextFieldWidget field : settingFields) {
                field.render(context, mouseX, mouseY, delta);
            }

            for (ButtonWidget button : settingTypeButtons) {
                button.render(context, mouseX, mouseY, delta);
            }

            settingsSaveButton.render(context, mouseX, mouseY, delta);
            settingsCancelButton.render(context, mouseX, mouseY, delta);

            return;
        }

        boolean canInteract = !handler.isRollPending()
                && !spinning
                && !handler.isStreakActive();

        ItemStack source = handler.getSlot(0).getStack();
        ItemStack target = handler.getSlot(1).getStack();

        boolean validUpgrade = UpgradeScreenHandler.isUpgradeAllowed(
                source,
                target,
                pricingContext
        );

        upgradeButton.active = canInteract && validUpgrade;
        settingsButton.active = canInteract;

        for (ButtonWidget button : multiplierButtons) {
            button.active = canInteract && !source.isEmpty();
        }

        previousButton.active = catalogPage > 0;

        nextButton.active =
                (catalogPage + 1) * CATALOG_PAGE_SIZE
                        < filteredItems.size();

        renderBackground(context);

        super.render(context, mouseX, mouseY, delta);

        // Карточки рисуются после стандартного рендера,
        // чтобы предметы и цены были поверх панели.
        drawMiniCatalog(context);
    }
}
