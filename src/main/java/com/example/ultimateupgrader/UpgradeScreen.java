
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

    private static final int INLINE_ITEMS_PER_PAGE = 6;

    // Нижняя часть интерфейса опущена на 8 пикселей.
    private static final int LOWER_PANEL_Y = 172;
    private static final int LOWER_PANEL_BOTTOM = 256;
    private static final int INVENTORY_CONTENT_Y = 176;
    private static final int CATALOG_CONTENT_Y = 176;
    private static final int CATALOG_ROW_HEIGHT = 16;
    private static final int CATALOG_ITEM_HEIGHT = 15;

    private boolean selectorOpen = false;
    private boolean settingsOpen = false;
    private boolean spinning = false;
    private boolean finishSent = false;
    private boolean quantitySliderDragging = false;

    private int selectedQuantity = 1;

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
    private ButtonWidget searchButton;
    private ButtonWidget previousButton;
    private ButtonWidget nextButton;
    private ButtonWidget closeButton;
    private ButtonWidget settingsButton;
    private ButtonWidget settingsSaveButton;
    private ButtonWidget settingsCancelButton;

    private ButtonWidget catalogPreviousButton;
    private ButtonWidget catalogNextButton;

    private final List<ButtonWidget> multiplierButtons = new ArrayList<>();
    private final List<Integer> filteredItems = new ArrayList<>();

    private int catalogPage = 0;
    private int inlineCatalogPage = 0;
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
        createInlineCatalogWidgets();
        createMultiplierButtons();
        createSettingsWidgets();
        createUpgradeButton();
        createSearchButton();

        updateCatalog();

        lastRollId = handler.getRollId();
    }

    private void createUpgradeButton() {
        upgradeButton = ButtonWidget.builder(
                Text.literal("АПГРЕЙД"),
                button -> {
                    if (client != null && client.interactionManager != null
                            && !handler.isRollPending()) {
                        client.interactionManager.clickButton(
                                handler.syncId,
                                0
                        );
                    }
                }
        ).dimensions(
                x + 15,
                y + 140,
                125,
                22
        ).build();

        addDrawableChild(upgradeButton);
    }

    private void createSearchButton() {
        searchButton = ButtonWidget.builder(
                Text.literal("..."),
                button -> {
                    if (!handler.isRollPending()) {
                        openSelector();
                    }
                }
        ).dimensions(
                x + 376,
                y + 145,
                32,
                18
        ).build();

        addDrawableChild(searchButton);
    }

    private void createInlineCatalogWidgets() {
        catalogPreviousButton = ButtonWidget.builder(
                Text.literal("<"),
                button -> {
                    if (inlineCatalogPage > 0) {
                        inlineCatalogPage--;
                    }
                }
        ).dimensions(
                x + 220,
                y + 225,
                35,
                16
        ).build();

        catalogNextButton = ButtonWidget.builder(
                Text.literal(">"),
                button -> {
                    int maxPage = Math.max(
                            0,
                            (filteredItems.size() - 1) / INLINE_ITEMS_PER_PAGE
                    );

                    if (inlineCatalogPage < maxPage) {
                        inlineCatalogPage++;
                    }
                }
        ).dimensions(
                x + 375,
                y + 225,
                35,
                16
        ).build();

        addDrawableChild(catalogPreviousButton);
        addDrawableChild(catalogNextButton);
    }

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
                                || handler.isRollPending()) {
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
        searchButton.visible = false;
        settingsButton.visible = false;

        catalogPreviousButton.visible = false;
        catalogNextButton.visible = false;

        for (ButtonWidget button : multiplierButtons) {
            button.visible = false;
        }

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
        searchButton.visible = true;
        settingsButton.visible = true;

        catalogPreviousButton.visible = true;
        catalogNextButton.visible = true;

        for (ButtonWidget button : multiplierButtons) {
            button.visible = true;
        }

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

    private void createCatalogWidgets() {
        searchField = new TextFieldWidget(
                textRenderer,
                x + 25,
                y + 62,
                150,
                18,
                Text.literal("Поиск")
        );

        searchField.setPlaceholder(Text.literal("Название предмета"));
        searchField.setChangedListener(value -> {
            catalogPage = 0;
            inlineCatalogPage = 0;
            updateCatalog();
        });

        addDrawableChild(searchField);

        minPriceField = new TextFieldWidget(
                textRenderer,
                x + 185,
                y + 62,
                75,
                18,
                Text.literal("От")
        );

        minPriceField.setPlaceholder(Text.literal("От UC"));
        minPriceField.setTextPredicate(value ->
                value.isEmpty() || value.matches("\\d{0,9}")
        );
        minPriceField.setChangedListener(value -> {
            catalogPage = 0;
            inlineCatalogPage = 0;
            updateCatalog();
        });

        addDrawableChild(minPriceField);

        maxPriceField = new TextFieldWidget(
                textRenderer,
                x + 270,
                y + 62,
                75,
                18,
                Text.literal("До")
        );

        maxPriceField.setPlaceholder(Text.literal("До UC"));
        maxPriceField.setTextPredicate(value ->
                value.isEmpty() || value.matches("\\d{0,9}")
        );
        maxPriceField.setChangedListener(value -> {
            catalogPage = 0;
            inlineCatalogPage = 0;
            updateCatalog();
        });

        addDrawableChild(maxPriceField);

        previousButton = ButtonWidget.builder(
                Text.literal("Назад"),
                button -> {
                    if (catalogPage > 0) {
                        catalogPage--;
                    }
                }
        ).dimensions(
                x + 18,
                y + 250,
                75,
                20
        ).build();

        nextButton = ButtonWidget.builder(
                Text.literal("Далее"),
                button -> {
                    if ((catalogPage + 1) * 20 < filteredItems.size()) {
                        catalogPage++;
                    }
                }
        ).dimensions(
                x + 337,
                y + 250,
                75,
                20
        ).build();

        closeButton = ButtonWidget.builder(
                Text.literal("Закрыть"),
                button -> closeSelector()
        ).dimensions(
                x + 175,
                y + 250,
                80,
                20
        ).build();

        addDrawableChild(previousButton);
        addDrawableChild(nextButton);
        addDrawableChild(closeButton);

        setCatalogWidgetsVisible(false);
    }

    private void setCatalogWidgetsVisible(boolean visible) {
        searchField.visible = visible;
        minPriceField.visible = visible;
        maxPriceField.visible = visible;
        previousButton.visible = visible;
        nextButton.visible = visible;
        closeButton.visible = visible;
    }

    private void openSelector() {
        if (handler.isRollPending() || spinning || settingsOpen) {
            return;
        }

        selectorOpen = true;
        catalogPage = 0;

        updateCatalog();
        setCatalogWidgetsVisible(true);

        upgradeButton.visible = false;
        searchButton.visible = false;
        settingsButton.visible = false;

        catalogPreviousButton.visible = false;
        catalogNextButton.visible = false;

        for (ButtonWidget button : multiplierButtons) {
            button.visible = false;
        }

        searchField.setFocused(true);
        setFocused(searchField);
    }

    private void closeSelector() {
        selectorOpen = false;
        setCatalogWidgetsVisible(false);

        searchField.setFocused(false);
        minPriceField.setFocused(false);
        maxPriceField.setFocused(false);

        upgradeButton.visible = true;
        searchButton.visible = true;
        settingsButton.visible = true;

        catalogPreviousButton.visible = true;
        catalogNextButton.visible = true;

        for (ButtonWidget button : multiplierButtons) {
            button.visible = true;
        }

        setFocused(null);
    }

    private void updateCatalog() {
        filteredItems.clear();

        if (client == null || client.world == null) {
            return;
        }

        String search = searchField.getText()
                .trim()
                .toLowerCase(Locale.ROOT);

        int minPrice = parsePrice(minPriceField.getText(), 0);
        int maxPrice = parsePrice(maxPriceField.getText(), Integer.MAX_VALUE);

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

        int maxPage = Math.max(0, (filteredItems.size() - 1) / 20);
        catalogPage = Math.min(catalogPage, maxPage);

        int maxInlinePage = Math.max(
                0,
                (filteredItems.size() - 1) / INLINE_ITEMS_PER_PAGE
        );

        inlineCatalogPage = Math.min(inlineCatalogPage, maxInlinePage);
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
                        90.0f,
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

    /*
     * Небольшое продолжение зелёного сектора внутрь кольца.
     * Рисуется поверх внутренних кругов, чтобы зелёный край
     * действительно заходил за внутреннюю границу белого кольца.
     */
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
                        90.0f,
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

        // Во время стрика не показываем «Крутим...».
        // После завершения стрика обычная надпись возвращается.
        if (handler.isStreakActive()) {
            status = "STREAK АКТИВЕН";
            color = STREAK_GREEN;

        } else if (spinning || handler.isRollPending()) {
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

    private void drawQuantitySlider(DrawContext context) {
        int trackLeft = QUANTITY_SLIDER_X;
        int trackRight = QUANTITY_SLIDER_X + QUANTITY_SLIDER_WIDTH;
        int trackY = QUANTITY_SLIDER_Y;

        context.fill(
                trackLeft,
                trackY,
                trackRight,
                trackY + 4,
                0xFF080A0D
        );

        float progress = (selectedQuantity - MIN_QUANTITY)
                / (float) (MAX_QUANTITY - MIN_QUANTITY);

        int knobX = trackLeft
                + Math.round(progress * QUANTITY_SLIDER_WIDTH);

        context.fill(
                trackLeft,
                trackY,
                knobX + 1,
                trackY + 4,
                ACCENT
        );

        drawCircle(context, knobX, trackY + 2, 3, 0xFF080A0D);
        drawCircle(context, knobX, trackY + 2, 2, WHITE);
    }

    private boolean isMouseOverQuantitySlider(double mouseX, double mouseY) {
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
        double trackLeft = x + QUANTITY_SLIDER_X;
        double trackRight = trackLeft + QUANTITY_SLIDER_WIDTH;

        double progress = (mouseX - trackLeft)
                / QUANTITY_SLIDER_WIDTH;

        progress = Math.max(0.0, Math.min(1.0, progress));

        int newQuantity = MIN_QUANTITY
                + (int) Math.round(
                        progress * (MAX_QUANTITY - MIN_QUANTITY)
                );

        newQuantity = Math.max(
                MIN_QUANTITY,
                Math.min(MAX_QUANTITY, newQuantity)
        );

        if (newQuantity == selectedQuantity) {
            return;
        }

        selectedQuantity = newQuantity;

        ItemStack target = handler.getSlot(1).getStack();

        if (!target.isEmpty()
                && !handler.isRollPending()
                && client != null
                && client.interactionManager != null) {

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
    }

    private void drawCatalogPreview(DrawContext context) {
        int start = inlineCatalogPage * INLINE_ITEMS_PER_PAGE;
        int end = Math.min(
                start + INLINE_ITEMS_PER_PAGE,
                filteredItems.size()
        );

        for (int i = start; i < end; i++) {
            int localIndex = i - start;

            int column = localIndex % 2;
            int row = localIndex / 2;

            int itemX = x + 220 + column * 96;
            int itemY = y + CATALOG_CONTENT_Y
                    + row * CATALOG_ROW_HEIGHT;

            context.fill(
                    itemX,
                    itemY,
                    itemX + 94,
                    itemY + CATALOG_ITEM_HEIGHT,
                    PANEL_LIGHT
            );

            Item item = Registries.ITEM.get(filteredItems.get(i));

            if (item == null || item == net.minecraft.item.Items.AIR) {
                continue;
            }

            ItemStack stack = new ItemStack(item);

            context.drawItem(stack, itemX + 1, itemY);

            String name = shorten(
                    stack.getName().getString(),
                    6
            );

            context.drawText(
                    textRenderer,
                    name,
                    itemX + 19,
                    itemY + 4,
                    WHITE,
                    false
            );

            int price = UpgradeScreenHandler.getItemValue(
                    stack,
                    pricingContext
            );

            String priceText = formatCompactPrice(price);

            context.drawText(
                    textRenderer,
                    priceText,
                    itemX + 92 - textRenderer.getWidth(priceText),
                    itemY + 4,
                    ACCENT,
                    false
            );
        }

        if (filteredItems.isEmpty()) {
            context.drawText(
                    textRenderer,
                    "Нет предметов",
                    x + 267,
                    y + 202,
                    MUTED,
                    false
            );
        }
    }

    private String formatCompactPrice(int price) {
        if (price >= 1_000_000) {
            return String.format(Locale.ROOT, "%.1fm", price / 1_000_000.0);
        }

        if (price >= 10_000) {
            return (price / 1000) + "k";
        }

        if (price >= 1_000) {
            return String.format(Locale.ROOT, "%.1fk", price / 1000.0);
        }

        return String.valueOf(price);
    }

    private void drawMainBackground(DrawContext context) {
        drawPanel(context, x + 15, y + 15, x + 150, y + 135);
        drawPanel(context, x + 155, y + 15, x + 275, y + 135);
        drawPanel(context, x + 280, y + 15, x + 415, y + 135);

        context.fill(x + 15, y + 15, x + 150, y + 18, ACCENT);
        context.fill(x + 155, y + 15, x + 275, y + 18, ACCENT);
        context.fill(x + 280, y + 15, x + 415, y + 18, ACCENT);

        // Полоса кнопок оставлена на прежнем месте.
        drawPanel(context, x + 15, y + 140, x + 415, y + 164);

        // Нижние панели опущены на 8 пикселей.
        drawPanel(
                context,
                x + 15,
                y + LOWER_PANEL_Y,
                x + 205,
                y + LOWER_PANEL_BOTTOM
        );

        drawPanel(
                context,
                x + 215,
                y + LOWER_PANEL_Y,
                x + 415,
                y + LOWER_PANEL_BOTTOM
        );

        drawChanceWheel(context);
        drawAllSlotFrames(context);
        drawCatalogPreview(context);
    }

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
                "КАТАЛОГ ЦЕЛЕВЫХ ПРЕДМЕТОВ",
                x + 25,
                y + 30,
                WHITE,
                false
        );

        context.drawText(
                textRenderer,
                "Выбери предмет из списка",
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

            ItemStack stack = new ItemStack(item);

            context.drawItem(stack, itemX + 5, itemY + 7);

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

    private void selectCatalogItem(int rawId) {
        if (rawId < 0 || rawId >= Registries.ITEM.size()
                || client == null
                || client.interactionManager == null
                || handler.isRollPending()
                || spinning
                || handler.isStreakActive()) {
            return;
        }

        Item item = Registries.ITEM.get(rawId);

        if (item == null || item == net.minecraft.item.Items.AIR
                || !UpgradeScreenHandler.isAllowedItem(new ItemStack(item))) {
            return;
        }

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

    private boolean handleSelectorItemClick(
            double mouseX,
            double mouseY
    ) {
        int relativeX = (int) mouseX - x;
        int relativeY = (int) mouseY - y;

        int startX = 15;
        int startY = 90;

        int column = (relativeX - startX) / 80;
        int row = (relativeY - startY) / 36;

        if (column < 0 || column >= 5
                || row < 0 || row >= 4
                || relativeY < startY
                || relativeY >= startY + 144) {
            return false;
        }

        int index = catalogPage * 20 + row * 5 + column;

        if (index < 0 || index >= filteredItems.size()) {
            return false;
        }

        selectCatalogItem(filteredItems.get(index));
        closeSelector();

        return true;
    }

    private boolean handleInlineCatalogItemClick(
            double mouseX,
            double mouseY
    ) {
        int relativeX = (int) mouseX - x;
        int relativeY = (int) mouseY - y;

        int catalogBottom = CATALOG_CONTENT_Y
                + 3 * CATALOG_ROW_HEIGHT;

        if (relativeX < 220 || relativeX >= 412
                || relativeY < CATALOG_CONTENT_Y
                || relativeY >= catalogBottom) {
            return false;
        }

        int column = (relativeX - 220) / 96;
        int row = (relativeY - CATALOG_CONTENT_Y) / CATALOG_ROW_HEIGHT;

        if (column < 0 || column >= 2 || row < 0 || row >= 3) {
            return false;
        }

        int index = inlineCatalogPage * INLINE_ITEMS_PER_PAGE
                + row * 2 + column;

        if (index < 0 || index >= filteredItems.size()) {
            return false;
        }

        selectCatalogItem(filteredItems.get(index));
        return true;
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

        if (!selectorOpen && !settingsOpen) {
            drawMainBackground(context);
        }
    }

    @Override
    protected void drawForeground(
            DrawContext context,
            int mouseX,
            int mouseY
    ) {
        if (selectorOpen || settingsOpen) {
            return;
        }

        context.drawText(textRenderer, "ULTIMATE UPGRADER",
                18, 5, WHITE, false);

        context.drawText(textRenderer, "UC",
                392, 5, ACCENT, false);

        context.drawText(textRenderer, "ИСХОДНЫЙ ПРЕДМЕТ",
                20, 27, MUTED, false);

        context.drawText(textRenderer, "ЦЕЛЕВОЙ ПРЕДМЕТ",
                300, 27, MUTED, false);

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

        // Подписи нижних панелей также опущены.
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
                315 - textRenderer.getWidth("КАТАЛОГ") / 2,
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
        if (selectorOpen || settingsOpen) {
            return;
        }

        super.drawMouseoverTooltip(context, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(
            double mouseX,
            double mouseY,
            int button
    ) {
        if (selectorOpen) {
            if (button == 0 && handleSelectorItemClick(mouseX, mouseY)) {
                return true;
            }

            return super.mouseClicked(mouseX, mouseY, button);
        }

        if (settingsOpen) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        if (button == 0 && isMouseOverQuantitySlider(mouseX, mouseY)) {
            quantitySliderDragging = true;
            updateQuantityFromMouse(mouseX);

            return true;
        }

        if (button == 0
                && !handler.isRollPending()
                && !spinning
                && !handler.isStreakActive()
                && handleInlineCatalogItemClick(mouseX, mouseY)) {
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
        if (selectorOpen && keyCode == 256) {
            closeSelector();
            return true;
        }

        if (settingsOpen && keyCode == 256) {
            closeSettings();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(
            DrawContext context,
            int mouseX,
            int mouseY,
            float delta
    ) {
        // HandledScreen.tick() is final in Minecraft 1.20.1.
        updateAnimation();

        if (selectorOpen) {
            previousButton.active = catalogPage > 0;
            nextButton.active =
                    (catalogPage + 1) * 20 < filteredItems.size();

            drawSelectorOverlay(context);

            searchField.render(context, mouseX, mouseY, delta);
            minPriceField.render(context, mouseX, mouseY, delta);
            maxPriceField.render(context, mouseX, mouseY, delta);

            previousButton.render(context, mouseX, mouseY, delta);
            nextButton.render(context, mouseX, mouseY, delta);
            closeButton.render(context, mouseX, mouseY, delta);

            return;
        }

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

        upgradeButton.active =
                canInteract
                        && !handler.getSlot(0).getStack().isEmpty()
                        && !handler.getSlot(1).getStack().isEmpty();

        searchButton.active = canInteract;
        settingsButton.active = canInteract;

        int maxInlinePage = Math.max(
                0,
                (filteredItems.size() - 1) / INLINE_ITEMS_PER_PAGE
        );

        catalogPreviousButton.active =
                canInteract && inlineCatalogPage > 0;

        catalogNextButton.active =
                canInteract && inlineCatalogPage < maxInlinePage;

        for (ButtonWidget button : multiplierButtons) {
            button.active = canInteract
                    && !handler.getSlot(0).getStack().isEmpty();
        }

        renderBackground(context);

        super.render(context, mouseX, mouseY, delta);
    }
}
