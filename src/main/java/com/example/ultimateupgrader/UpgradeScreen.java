
package com.example.ultimateupgrader;

import net.minecraft.client.gui.DrawContext;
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

    private static final int SCREEN_WIDTH = 460;
    private static final int SCREEN_HEIGHT = 330;

    private static final long SPIN_DURATION_MS = 6000L;
    private static final float SPIN_ROTATIONS = 4.0f;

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

    private float wheelRotation = 0.0f;
    private float wheelStartRotation = 0.0f;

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
                        client.interactionManager.clickButton(
                                handler.syncId,
                                0
                        );
                    }
                }
        ).dimensions(
                x + 170,
                y + 255,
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

        searchField.setPlaceholder(
                Text.literal("Название предмета...")
        );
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
        ).dimensions(
                x + 25,
                y + 285,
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
                x + 345,
                y + 285,
                90,
                20
        ).build();

        closeButton = ButtonWidget.builder(
                Text.literal("Закрыть"),
                button -> closeSelector()
        ).dimensions(
                x + 170,
                y + 285,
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
        if (searchField != null) {
            searchField.visible = visible;
        }

        if (minPriceField != null) {
            minPriceField.visible = visible;
        }

        if (maxPriceField != null) {
            maxPriceField.visible = visible;
        }

        if (previousButton != null) {
            previousButton.visible = visible;
        }

        if (nextButton != null) {
            nextButton.visible = visible;
        }

        if (closeButton != null) {
            closeButton.visible = visible;
        }

        if (upgradeButton != null) {
            upgradeButton.visible = !visible;
        }
    }

    private void openSelector() {
        selectorOpen = true;
        catalogPage = 0;

        setCatalogWidgetsVisible(true);
        updateCatalog();

        if (searchField != null) {
            searchField.setFocused(true);
        }
    }

    private void closeSelector() {
        selectorOpen = false;

        setCatalogWidgetsVisible(false);

        if (searchField != null) {
            searchField.setFocused(false);
        }

        if (minPriceField != null) {
            minPriceField.setFocused(false);
        }

        if (maxPriceField != null) {
            maxPriceField.setFocused(false);
        }
    }

    private void updateCatalog() {
        if (searchField == null) {
            return;
        }

        filteredItems.clear();

        String search = searchField.getText()
                .toLowerCase(Locale.ROOT);

        int min = parsePrice(minPriceField.getText(), 0);

        int max = parsePrice(
                maxPriceField.getText(),
                Integer.MAX_VALUE
        );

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

        int maxPage = Math.max(
                0,
                (filteredItems.size() - 1) / 20
        );

        if (catalogPage > maxPage) {
            catalogPage = maxPage;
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

            wheelStartRotation = wheelRotation;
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

        float easedProgress = 1.0f -
                (float) Math.pow(1.0f - progress, 3.0);

        float totalRotation = 360.0f * SPIN_ROTATIONS;

        wheelRotation = wheelStartRotation +
                totalRotation * easedProgress;

        if (progress >= 1.0f) {
            spinning = false;
            wheelRotation = wheelStartRotation + totalRotation;
        }
    }

    private void drawMainBackground(DrawContext context) {
        drawPanel(context, x + 15, y + 15, x + 160, y + 140);
        drawPanel(context, x + 300, y + 15, x + 445, y + 140);
        drawPanel(context, x + 170, y + 15, x + 290, y + 140);

        context.fill(x + 15, y + 15, x + 160, y + 18, ACCENT);
        context.fill(x + 300, y + 15, x + 445, y + 18, ACCENT);
        context.fill(x + 170, y + 15, x + 290, y + 18, ACCENT);

        // Координаты совпадают со слотами из UpgradeScreenHandler.
        drawSlotFrame(context, x + 42, y + 67);
        drawSlotFrame(context, x + 367, y + 67);

        drawWheel(context);

        drawPanel(context, x + 15, y + 150, x + 445, y + 305);

        context.fill(
                x + 15,
                y + 150,
                x + 445,
                y + 152,
                0xFF343B47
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
        // Реальный размер слота Minecraft — 18x18.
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
                0xFF414957
        );

        context.fill(
                left,
                top + 17,
                left + 18,
                top + 18,
                0xFF414957
        );

        context.fill(
                left,
                top,
                left + 1,
                top + 18,
                0xFF414957
        );

        context.fill(
                left + 17,
                top,
                left + 18,
                top + 18,
                0xFF414957
        );
    }

    private void drawWheel(DrawContext context) {
        int centerX = x + 230;
        int centerY = y + 82;

        int radius = 42;

        for (int i = 0; i < 72; i++) {
            double angle = Math.toRadians(
                    i * 5.0 + wheelRotation
            );

            int px = centerX + (int) (
                    Math.cos(angle) * radius
            );

            int py = centerY + (int) (
                    Math.sin(angle) * radius
            );

            int color;

            if (i % 6 == 0) {
                color = ACCENT;
            } else if (i % 3 == 0) {
                color = 0xFF687180;
            } else {
                color = 0xFF454D5A;
            }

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

        // Неподвижный указатель.
        context.fill(
                centerX - 4,
                centerY - 50,
                centerX + 4,
                centerY - 40,
                RED
        );

        context.fill(
                centerX - 2,
                centerY - 40,
                centerX + 2,
                centerY - 36,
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

            context.drawItem(
                    stack,
                    itemX + 5,
                    itemY + 7
            );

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
                119,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                String.format(Locale.ROOT, "%.1f%%", chance),
                203,
                133,
                ACCENT,
                false
        );

        context.drawText(
                textRenderer,
                "ИНВЕНТАРЬ",
                20,
                145,
                MUTED,
                false
        );

        if (handler.getRollId() > 0 && !spinning) {
            if (handler.getRollSuccess() == 1) {
                context.drawText(
                        textRenderer,
                        "УСПЕХ!",
                        195,
                        158,
                        ACCENT,
                        false
                );
            } else {
                context.drawText(
                        textRenderer,
                        "НЕУДАЧА",
                        190,
                        158,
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
                return true;
            }

            if (minPriceField.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }

            if (maxPriceField.mouseClicked(mouseX, mouseY, button)) {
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

            // Не передаём клики игровым слотам во время каталога.
            return true;
        }

        if (button == 0) {
            // Координаты целевого слота из UpgradeScreenHandler.
            int slotX = x + 367;
            int slotY = y + 67;

            if (mouseX >= slotX && mouseX <= slotX + 18
                    && mouseY >= slotY && mouseY <= slotY + 18) {
                openSelector();
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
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
    public boolean keyPressed(
            int keyCode,
            int scanCode,
            int modifiers
    ) {
        if (selectorOpen && keyCode == 256) {
            closeSelector();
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
        updateAnimation();

        if (selectorOpen) {
            updateCatalog();

            // Каталог рисуется отдельно, без игровых слотов и инвентаря.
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
