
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
    private static final int ORANGE = 0xFFFFB347;
    private static final int SLOT_BORDER = 0xFF414957;

    private static final int SCREEN_WIDTH = 430;
    private static final int SCREEN_HEIGHT = 290;

    private static final long SPIN_DURATION_MS = 6000L;
    private static final float SPIN_ROTATIONS = 4.0f;

    private static final int MIN_QUANTITY = 1;
    private static final int MAX_QUANTITY = 64;

    private static final int QUANTITY_SLIDER_X = 300;
    private static final int QUANTITY_SLIDER_Y = 129;
    private static final int QUANTITY_SLIDER_WIDTH = 105;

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
        createSearchButton();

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
                y + 258,
                400,
                22
        ).build();

        addDrawableChild(upgradeButton);
    }

    private void createSearchButton() {
        searchButton = ButtonWidget.builder(
                Text.literal("🔍"),
                button -> {
                    if (!handler.isRollPending()) {
                        openSelector();
                    }
                }
        ).dimensions(
                x + 386,
                y + 107,
                23,
                23
        ).build();

        addDrawableChild(searchButton);
    }

    private void createMultiplierButtons() {
        multiplierButtons.clear();

        int startX = 322;
        int startY = 168;
        int buttonWidth = 43;
        int buttonHeight = 20;
        int horizontalGap = 5;
        int verticalGap = 5;

        for (int i = 0; i < 5; i++) {
            final int index = i;

            UpgradeButtonConfig.Setting setting =
                    UpgradeButtonConfig.get(i);

            int column = i % 2;
            int row = i / 2;

            int buttonX = startX + column * (buttonWidth + horizontalGap);
            int buttonY = startY + row * (buttonHeight + verticalGap);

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
                    y + buttonY,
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
                x + startX + buttonWidth + horizontalGap,
                y + startY + 2 * (buttonHeight + verticalGap),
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
                    Text.literal(newSettings[i].getLabel())
            );
        }

        closeSettings();
    }

    private void createCatalogWidgets() {
        searchField = new TextFieldWidget(
                textRenderer,
                x + 18,
                y + 58,
                190,
                20,
                Text.literal("Поиск")
        );

        searchField.setPlaceholder(
                Text.literal("Название предмета...")
        );
        searchField.setMaxLength(40);

        minPriceField = new TextFieldWidget(
                textRenderer,
                x + 213,
                y + 58,
                55,
                20,
                Text.literal("От")
        );

        minPriceField.setPlaceholder(Text.literal("От"));
        minPriceField.setMaxLength(10);

        maxPriceField = new TextFieldWidget(
                textRenderer,
                x + 273,
                y + 58,
                55,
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

        if (upgradeButton != null) upgradeButton.visible = !visible;
        if (searchButton != null) searchButton.visible = !visible;

        if (settingsButton != null) settingsButton.visible = !visible;

        for (ButtonWidget button : multiplierButtons) {
            button.visible = !visible;
        }
    }

    private void openSelector() {
        if (handler.isRollPending()) {
            return;
        }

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
            ItemStack stack = new ItemStack(item);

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
                    new ItemStack(firstItem),
                    pricingContext
            );

            int secondValue = UpgradeScreenHandler.getItemValue(
                    new ItemStack(secondItem),
                    pricingContext
            );

            int comparison = Integer.compare(firstValue, secondValue);

            if (comparison != 0) {
                return comparison;
            }

            return Registries.ITEM.getId(firstItem).toString()
                    .compareTo(Registries.ITEM.getId(secondItem).toString());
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

        // Кончик заходит внутрь колеса на 1/10 радиуса.
        int tipDistance = radius - Math.max(1, radius / 10);

        int neckDistance = radius + 2;
        int baseDistance = radius + 14;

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

                float distance = Math.abs(
                        normalizeAngle(normalizedAngle - 90.0f + 180.0f)
                                - 180.0f
                );

                boolean successSector = chance > 0.0f
                        && distance <= greenHalfAngle;

                int pixelColor = successSector ? WHITE : baseColor;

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

    private void drawChanceWheel(DrawContext context) {
        int centerX = x + 215;
        int centerY = y + 75;
        int radius = 53;

        float chance = Math.max(
                0.0f,
                Math.min(
                        90.0f,
                        handler.getChanceTenths() / 10.0f
                )
        );

        float greenHalfAngle = chance * 1.8f;

        drawRing(
                context,
                centerX,
                centerY,
                radius,
                9,
                0xFF0B0D11,
                chance,
                greenHalfAngle
        );

        drawRing(
                context,
                centerX,
                centerY,
                radius - 1,
                6,
                0xFF555F6D,
                chance,
                greenHalfAngle
        );

        drawRing(
                context,
                centerX,
                centerY,
                radius - 9,
                3,
                0xFF303844,
                chance,
                greenHalfAngle
        );

        drawCircle(context, centerX, centerY, 39, 0xFF101318);
        drawCircle(context, centerX, centerY, 34, PANEL_LIGHT);
        drawCircle(context, centerX, centerY, 29, 0xFF1A2028);

        drawWheelPointer(context, centerX, centerY, radius);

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

    private void drawWheelStatus(DrawContext context) {
        String status;
        int color;

        if (spinning || handler.isRollPending()) {
            status = "Крутим...";
            color = ORANGE;

        } else if (handler.getRollId() > 0
                && handler.getSlot(0).getStack().isEmpty()) {

            if (handler.getRollSuccess() == 1) {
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
                215 - textRenderer.getWidth(status) / 2,
                119,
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
        String quantityText = "КОЛИЧЕСТВО: " + selectedQuantity;

        context.drawText(
                textRenderer,
                quantityText,
                QUANTITY_SLIDER_X,
                116,
                ACCENT,
                false
        );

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

        drawCircle(context, knobX, trackY + 2, 4, 0xFF080A0D);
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

    private void drawMainBackground(DrawContext context) {
        drawPanel(context, x + 15, y + 15, x + 150, y + 135);
        drawPanel(context, x + 155, y + 15, x + 275, y + 135);
        drawPanel(context, x + 280, y + 15, x + 415, y + 135);

        context.fill(x + 15, y + 15, x + 150, y + 18, ACCENT);
        context.fill(x + 155, y + 15, x + 275, y + 18, ACCENT);
        context.fill(x + 280, y + 15, x + 415, y + 18, ACCENT);

        drawPanel(context, x + 131, y + 140, x + 299, y + 244);
        drawPanel(context, x + 318, y + 140, x + 415, y + 244);

        context.fill(x + 131, y + 140, x + 299, y + 141, 0xFF343B47);
        context.fill(x + 318, y + 140, x + 415, y + 141, 0xFF343B47);

        drawChanceWheel(context);
        drawAllSlotFrames(context);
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

        context.drawText(
                textRenderer,
                "Проценты: 1–90. Множитель: 1.2–100.",
                x + 215 - textRenderer.getWidth(
                        "Проценты: 1–90. Множитель: 1.2–100."
                ) / 2,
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

        context.drawText(
                textRenderer,
                "ИНВЕНТАРЬ",
                215 - textRenderer.getWidth("ИНВЕНТАРЬ") / 2,
                149,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "МНОЖИТЕЛЬ",
                366 - textRenderer.getWidth("МНОЖИТЕЛЬ") / 2,
                149,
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

        super.drawMouseoverTooltip(context, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(
            double mouseX,
            double mouseY,
            int button
    ) {
        if (settingsOpen) {
            for (int i = 0; i < 5; i++) {
                if (settingFields[i].mouseClicked(mouseX, mouseY, button)) {
                    setFocused(settingFields[i]);
                    return true;
                }

                if (settingTypeButtons[i].mouseClicked(
                        mouseX, mouseY, button
                )) {
                    return true;
                }
            }

            if (settingsSaveButton.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }

            if (settingsCancelButton.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }

            setFocused(null);
            return true;
        }

        if (selectorOpen) {
            if (button == 0) {
                int start = catalogPage * 20;
                int end = Math.min(start + 20, filteredItems.size());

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
                                && client.interactionManager != null
                                && !handler.isRollPending()) {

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

            if (previousButton.mouseClicked(mouseX, mouseY, button)) return true;
            if (nextButton.mouseClicked(mouseX, mouseY, button)) return true;
            if (closeButton.mouseClicked(mouseX, mouseY, button)) return true;

            setFocused(null);
            return true;
        }

        if (button == 0
                && !handler.isRollPending()
                && isMouseOverQuantitySlider(mouseX, mouseY)) {

            quantitySliderDragging = true;
            updateQuantityFromMouse(mouseX);
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(
            double mouseX,
            double mouseY,
            int button,
            double deltaX,
            double deltaY
    ) {
        if (!selectorOpen
                && !settingsOpen
                && quantitySliderDragging
                && button == 0
                && !handler.isRollPending()) {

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
    public boolean keyPressed(
            int keyCode,
            int scanCode,
            int modifiers
    ) {
        if (settingsOpen) {
            if (keyCode == 256) {
                closeSettings();
                return true;
            }

            Element focused = getFocused();

            for (TextFieldWidget field : settingFields) {
                if (focused == field) {
                    return field.keyPressed(keyCode, scanCode, modifiers);
                }
            }

            return true;
        }

        if (selectorOpen) {
            if (keyCode == 256) {
                closeSelector();
                return true;
            }

            Element focused = getFocused();

            if (focused == searchField) {
                boolean handled = searchField.keyPressed(
                        keyCode, scanCode, modifiers
                );

                if (handled) updateCatalog();
                return true;
            }

            if (focused == minPriceField) {
                boolean handled = minPriceField.keyPressed(
                        keyCode, scanCode, modifiers
                );

                if (handled) updateCatalog();
                return true;
            }

            if (focused == maxPriceField) {
                boolean handled = maxPriceField.keyPressed(
                        keyCode, scanCode, modifiers
                );

                if (handled) updateCatalog();
                return true;
            }

            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (settingsOpen) {
            Element focused = getFocused();

            for (TextFieldWidget field : settingFields) {
                if (focused == field) {
                    return field.charTyped(chr, modifiers);
                }
            }

            return true;
        }

        if (selectorOpen) {
            Element focused = getFocused();

            if (focused == searchField) {
                boolean handled = searchField.charTyped(chr, modifiers);
                if (handled) updateCatalog();
                return true;
            }

            if (focused == minPriceField) {
                boolean handled = minPriceField.charTyped(chr, modifiers);
                if (handled) updateCatalog();
                return true;
            }

            if (focused == maxPriceField) {
                boolean handled = maxPriceField.charTyped(chr, modifiers);
                if (handled) updateCatalog();
                return true;
            }

            return true;
        }

        return super.charTyped(chr, modifiers);
    }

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
                        Math.max(0, (filteredItems.size() - 1) / 20)
                );

            } else if (amount > 0) {
                catalogPage = Math.max(0, catalogPage - 1);
            }

            updateCatalog();
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public void render(
            DrawContext context,
            int mouseX,
            int mouseY,
            float delta
    ) {
        updateAnimation();

        if (settingsOpen) {
            renderBackground(context);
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

        if (selectorOpen) {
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

        boolean canInteract = !handler.isRollPending() && !spinning;

        upgradeButton.active =
                canInteract
                        && !handler.getSlot(0).getStack().isEmpty()
                        && !handler.getSlot(1).getStack().isEmpty();

        searchButton.active = canInteract;
        settingsButton.active = canInteract;

        for (ButtonWidget button : multiplierButtons) {
            button.active = canInteract
                    && !handler.getSlot(0).getStack().isEmpty();
        }

        renderBackground(context);

        super.render(context, mouseX, mouseY, delta);
    }
}
