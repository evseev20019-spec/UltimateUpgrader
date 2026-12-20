package com.example.ultimateupgrader;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.registry.Registries;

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
    private static final int SCREEN_HEIGHT = 300;

    private boolean selectorOpen = false;
    private TextFieldWidget searchField;
    private TextFieldWidget minPriceField;
    private TextFieldWidget maxPriceField;

    private int catalogPage = 0;
    private int lastRollId = -1;
    private long animationStart = 0L;
    private float wheelRotation = 0;

    private final List<Integer> filteredItems = new ArrayList<>();

    public UpgradeScreen(
            UpgradeScreenHandler handler,
            PlayerInventory inventory,
            Text title
    ) {
        super(handler, inventory, title);
        this.backgroundWidth = SCREEN_WIDTH;
        this.backgroundHeight = SCREEN_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();

        titleX = 0;
        titleY = -1000;
        playerInventoryTitleX = 20;
        playerInventoryTitleY = 1000;

        createCatalogWidgets();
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

        addDrawableChild(ButtonWidget.builder(
                Text.literal("Назад"),
                button -> {
                    catalogPage = Math.max(0, catalogPage - 1);
                    updateCatalog();
                }
        ).dimensions(x + 25, y + 265, 90, 20).build());

        addDrawableChild(ButtonWidget.builder(
                Text.literal("Далее"),
                button -> {
                    catalogPage++;
                    updateCatalog();
                }
        ).dimensions(x + 345, y + 265, 90, 20).build());

        addDrawableChild(ButtonWidget.builder(
                Text.literal("Закрыть"),
                button -> closeSelector()
        ).dimensions(x + 170, y + 265, 110, 20).build());

        updateCatalog();
        setCatalogWidgetsVisible(false);
    }

    private void setCatalogWidgetsVisible(boolean visible) {
        if (searchField != null) searchField.visible = visible;
        if (minPriceField != null) minPriceField.visible = visible;
        if (maxPriceField != null) maxPriceField.visible = visible;

        for (var child : children()) {
            if (child instanceof ButtonWidget button) {
                button.visible = visible;
            }
        }
    }

    private void openSelector() {
        selectorOpen = true;
        catalogPage = 0;
        setCatalogWidgetsVisible(true);
        updateCatalog();
    }

    private void closeSelector() {
        selectorOpen = false;
        setCatalogWidgetsVisible(false);
    }

    private void updateCatalog() {
        if (searchField == null) return;

        filteredItems.clear();

        String search = searchField.getText().toLowerCase(Locale.ROOT);
        int min = parsePrice(minPriceField.getText(), 0);
        int max = parsePrice(maxPriceField.getText(), Integer.MAX_VALUE);

        List<Integer> allItems = handler.getCatalogItemIds();

        for (int rawId : allItems) {
            var item = Registries.ITEM.get(rawId);

            if (item == null) continue;

            String name = item.getName().getString().toLowerCase(Locale.ROOT);
            int price = handler.getItemValue(item.getDefaultStack());

            if (!search.isEmpty() && !name.contains(search)) continue;
            if (price < min || price > max) continue;

            filteredItems.add(rawId);
        }
    }

    private int parsePrice(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    @Override
    public void tick() {
        super.tick();

        if (selectorOpen) {
            updateCatalog();
        }

        if (animationStart != 0L) {
            long elapsed = System.currentTimeMillis() - animationStart;
            wheelRotation += 12.0f;

            if (elapsed > 3500) {
                animationStart = 0L;
            }
        }

        int rollId = handler.getRollId();

        if (rollId != lastRollId) {
            lastRollId = rollId;
            animationStart = System.currentTimeMillis();
            wheelRotation = 0;
        }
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

        if (selectorOpen) {
            drawSelectorOverlay(context, mouseX, mouseY);
            return;
        }

        drawMainBackground(context);
    }

    private void drawMainBackground(DrawContext context) {
        drawPanel(context, x + 15, y + 15, 145, 125);
        drawPanel(context, x + 300, y + 15, 145, 125);
        drawPanel(context, x + 170, y + 15, 120, 125);

        context.fill(
                x + 15,
                y + 15,
                x + 160,
                y + 18,
                ACCENT
        );

        context.fill(
                x + 300,
                y + 15,
                x + 445,
                y + 18,
                ACCENT
        );

        context.fill(
                x + 170,
                y + 15,
                x + 290,
                y + 18,
                ACCENT
        );

        drawSlot(context, x + 65, y + 48);
        drawSlot(context, x + 350, y + 48);

        drawWheel(context);

        drawPanel(context, x + 15, y + 150, 430, 125);

        context.fill(
                x + 15,
                y + 150,
                x + 445,
                y + 152,
                PANEL_LIGHT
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

    private void drawSlot(
            DrawContext context,
            int left,
            int top
    ) {
        context.fill(
                left,
                top,
                left + 30,
                top + 30,
                0xFF101318
        );

        context.fill(
                left,
                top,
                left + 30,
                top + 1,
                0xFF414957
        );

        context.fill(
                left,
                top + 29,
                left + 30,
                top + 30,
                0xFF414957
        );

        context.fill(
                left,
                top,
                left + 1,
                top + 30,
                0xFF414957
        );

        context.fill(
                left + 29,
                top,
                left + 30,
                top + 30,
                0xFF414957
        );
    }

    private void drawWheel(DrawContext context) {
        int centerX = x + 230;
        int centerY = y + 82;

        int radius = 42;

        for (int i = 0; i < 72; i++) {
            double angle = Math.toRadians(i * 5 + wheelRotation);

            int px = centerX + (int) (Math.cos(angle) * radius);
            int py = centerY + (int) (Math.sin(angle) * radius);

            int color = i % 6 == 0
                    ? ACCENT
                    : 0xFF454D5A;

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

        context.fill(
                centerX - 3,
                centerY - 49,
                centerX + 3,
                centerY - 40,
                RED
        );
    }

    private void drawSelectorOverlay(
            DrawContext context,
            int mouseX,
            int mouseY
    ) {
        context.fill(
                x,
                y,
                x + backgroundWidth,
                y + backgroundHeight,
                0xFF101217
        );

        context.fill(
                x + 12,
                y + 12,
                x + 448,
                y + 288,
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
            var item = Registries.ITEM.get(rawId);

            if (item != null) {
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
                        handler.getItemValue(stack) + " UC",
                        itemX + 25,
                        itemY + 18,
                        ACCENT,
                        false
                );
            }
        }

        context.drawText(
                textRenderer,
                "Найдено: " + filteredItems.size(),
                x + 25,
                y + 245,
                MUTED,
                false
        );

        context.drawText(
                textRenderer,
                "Страница: " + (catalogPage + 1),
                x + 190,
                y + 245,
                WHITE,
                false
        );
    }

    private String shorten(String value, int maxLength) {
        if (value.length() <= maxLength) return value;
        return value.substring(0, maxLength - 2) + "..";
    }

    @Override
    protected void drawForeground(
            DrawContext context,
            int mouseX,
            int mouseY
    ) {
        if (selectorOpen) return;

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

        ItemStack input = handler.getInputStack();
        ItemStack target = handler.getTargetStack();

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
                String.format(
                        Locale.ROOT,
                        "%.1f%%",
                        handler.getChance() / 10.0
                ),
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

        if (handler.getLastResult() == 1) {
            context.drawText(
                    textRenderer,
                    "УСПЕШНО!",
                    190,
                    158,
                    ACCENT,
                    false
            );
        } else if (handler.getLastResult() == 2) {
            context.drawText(
                    textRenderer,
                    "НЕУДАЧА",
                    195,
                    158,
                    RED,
                    false
            );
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

                        handler.selectCatalogItem(rawId);
                        closeSelector();
                        return true;
                    }
                }
            }

            return super.mouseClicked(mouseX, mouseY, button);
        }

        if (button == 0) {
            int slotX = x + 350;
            int slotY = y + 48;

            if (mouseX >= slotX && mouseX <= slotX + 30
                    && mouseY >= slotY && mouseY <= slotY + 30) {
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
        if (selectorOpen && searchField != null
                && searchField.isFocused()) {
            return super.keyPressed(keyCode, scanCode, modifiers);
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
        renderBackground(context);
        super.render(context, mouseX, mouseY, delta);

        if (selectorOpen) {
            drawSelectorOverlay(context, mouseX, mouseY);
        }

        drawMouseoverTooltip(context, mouseX, mouseY);
    }
}
