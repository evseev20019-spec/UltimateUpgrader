package com.example.ultimateupgrader;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.StreamSupport;

public class UpgradeScreenHandler extends ScreenHandler {

    private static final int SELECT_ITEM_BUTTON_BASE = 1000;

    private static final List<Item> CATALOG = buildCatalog();

    private final Inventory upgradeInventory;
    private final PropertyDelegate properties = new ArrayPropertyDelegate(3);

    public UpgradeScreenHandler(int syncId, PlayerInventory playerInventory) {
        super(UltimateUpgrader.UPGRADE_SCREEN_HANDLER, syncId);

        upgradeInventory = new SimpleInventory(2);

        // Слот исходного предмета
        addSlot(new Slot(upgradeInventory, 0, 42, 67) {
            @Override
            public boolean canInsert(ItemStack stack) {
                return !stack.isEmpty() && isAllowedItem(stack);
            }
        });

        // Слот выбранной награды
        addSlot(new Slot(upgradeInventory, 1, 278, 67) {
            @Override
            public boolean canInsert(ItemStack stack) {
                return false;
            }

            @Override
            public boolean canTakeItems(PlayerEntity player) {
                return false;
            }
        });

        // Инвентарь игрока
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(
                        playerInventory,
                        col + row * 9 + 9,
                        79 + col * 18,
                        168 + row * 18
                ));
            }
        }

        // Хотбар
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(
                    playerInventory,
                    col,
                    79 + col * 18,
                    226
            ));
        }

        addProperties(properties);
    }

    public static List<Item> getCatalog() {
        return CATALOG;
    }

    public static boolean isAllowedItem(ItemStack stack) {
        if (stack.isEmpty() || stack.isOf(Items.AIR)) {
            return false;
        }

        String path = Registries.ITEM.getId(stack.getItem()).getPath();

        return !path.contains("spawn_egg")
                && !path.contains("potion")
                && !path.contains("enchanted_book")
                && !path.contains("written_book")
                && !path.contains("writable_book")
                && !path.contains("suspicious_stew")
                && !path.contains("filled_map");
    }

    private static List<Item> buildCatalog() {
        List<Item> items = new ArrayList<>();

        StreamSupport.stream(Registries.ITEM.spliterator(), false)
                .filter(item -> item != Items.AIR)
                .filter(item -> isAllowedItem(new ItemStack(item)))
                .forEach(items::add);

        items.sort(
                Comparator
                        .comparingDouble((Item item) ->
                                getItemValue(new ItemStack(item)))
                        .thenComparing(item ->
                                Registries.ITEM.getId(item).toString())
        );

        return List.copyOf(items);
    }

    public static double getItemValue(ItemStack stack) {
        if (!isAllowedItem(stack)) {
            return 0.0;
        }

        String id = Registries.ITEM.getId(stack.getItem()).getPath();

        double value = switch (stack.getRarity()) {
            case COMMON -> 1.0;
            case UNCOMMON -> 2.0;
            case RARE -> 5.0;
            case EPIC -> 12.0;
        };

        if (id.startsWith("wooden_")) {
            value = 4.0;
        } else if (id.startsWith("stone_")) {
            value = 7.0;
        } else if (id.startsWith("golden_")) {
            value = 10.0;
        } else if (id.startsWith("iron_")) {
            value = 16.0;
        } else if (id.startsWith("diamond_")) {
            value = 42.0;
        } else if (id.startsWith("netherite_")) {
            value = 110.0;
        } else if (id.equals("coal")) {
            value = 2.0;
        } else if (id.equals("raw_iron") || id.equals("raw_copper")) {
            value = 3.0;
        } else if (id.equals("raw_gold")) {
            value = 5.0;
        } else if (id.equals("iron_ingot") || id.equals("copper_ingot")) {
            value = 5.0;
        } else if (id.equals("gold_ingot")) {
            value = 8.0;
        } else if (id.equals("diamond")) {
            value = 28.0;
        } else if (id.equals("emerald")) {
            value = 24.0;
        } else if (id.equals("netherite_ingot")) {
            value = 85.0;
        } else if (id.equals("nether_star")) {
            value = 180.0;
        } else if (id.equals("elytra")) {
            value = 160.0;
        } else if (id.equals("dragon_egg")) {
            value = 250.0;
        } else if (id.endsWith("_block")) {
            value *= 9.0;
        }

        // Учитываем оставшуюся прочность
        if (stack.isDamageable()) {
            double durability =
                    (double) (stack.getMaxDamage() - stack.getDamage())
                            / stack.getMaxDamage();

            value *= Math.max(0.05, durability);
        }

        return Math.max(0.1, value);
    }

    public static double calculateChance(
            ItemStack source,
            ItemStack target
    ) {
        double sourceValue = getItemValue(source);
        double targetValue = getItemValue(target);

        if (sourceValue <= 0.0 || targetValue <= 0.0) {
            return 0.0;
        }

        return Math.max(
                0.1,
                Math.min(90.0, 90.0 * sourceValue / targetValue)
        );
    }

    public int getChanceTenths() {
        return properties.get(0);
    }

    public int getRollSuccess() {
        return properties.get(1);
    }

    public int getRollId() {
        return properties.get(2);
    }

    @Override
    public boolean onButtonClick(PlayerEntity player, int id) {

        // Запуск апгрейда
        if (id == 0) {
            performUpgrade(player);
            return true;
        }

        // Выбор предмета из каталога
        if (id >= SELECT_ITEM_BUTTON_BASE) {
            int rawId = id - SELECT_ITEM_BUTTON_BASE;

            if (rawId < 0 || rawId >= Registries.ITEM.size()) {
                return false;
            }

            Item selected = Registries.ITEM.get(rawId);

            if (selected == null
                    || selected == Items.AIR
                    || !isAllowedItem(new ItemStack(selected))) {
                return false;
            }

            upgradeInventory.setStack(1, new ItemStack(selected));

            updateChanceProperty();
            sendContentUpdates();

            return true;
        }

        return false;
    }

    private void performUpgrade(PlayerEntity player) {
        if (player.getWorld().isClient) {
            return;
        }

        ItemStack source = upgradeInventory.getStack(0);
        ItemStack target = upgradeInventory.getStack(1);

        if (source.isEmpty() || target.isEmpty()) {
            player.sendMessage(
                    Text.literal("Сначала положи предмет и выбери цель."),
                    true
            );
            return;
        }

        if (!isAllowedItem(source) || !isAllowedItem(target)) {
            player.sendMessage(
                    Text.literal("Этот предмет нельзя использовать в апгрейде."),
                    true
            );
            return;
        }

        if (source.isOf(target.getItem())) {
            player.sendMessage(
                    Text.literal("Выбери другой предмет."),
                    true
            );
            return;
        }

        double chance = calculateChance(source, target);

        if (chance <= 0.0) {
            player.sendMessage(
                    Text.literal("Не удалось рассчитать стоимость предметов."),
                    true
            );
            return;
        }

        boolean success =
                player.getRandom().nextDouble() * 100.0 < chance;

        // Ставка сгорает в любом случае
        source.decrement(1);

        if (source.isEmpty()) {
            upgradeInventory.setStack(0, ItemStack.EMPTY);
        }

        if (success) {
            ItemStack reward = target.copy();
            reward.setCount(1);

            if (!player.getInventory().insertStack(reward)) {
                player.dropItem(reward, false);
            }

            player.sendMessage(
                    Text.literal(
                            String.format(
                                    java.util.Locale.ROOT,
                                    "§aУСПЕХ! Получен %s (шанс %.1f%%)",
                                    target.getName().getString(),
                                    chance
                            )
                    ),
                    true
            );

        } else {
            player.sendMessage(
                    Text.literal(
                            String.format(
                                    java.util.Locale.ROOT,
                                    "§cНЕУДАЧА! Предмет потерян (шанс %.1f%%)",
                                    chance
                            )
                    ),
                    true
            );
        }

        // Передаём результат клиенту для анимации
        properties.set(0, (int) Math.round(chance * 10.0));
        properties.set(1, success ? 1 : 0);
        properties.set(2, properties.get(2) + 1);

        upgradeInventory.markDirty();
        sendContentUpdates();
    }

    private void updateChanceProperty() {
        properties.set(
                0,
                (int) Math.round(
                        calculateChance(
                                upgradeInventory.getStack(0),
                                upgradeInventory.getStack(1)
                        ) * 10.0
                )
        );
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        if (index < 0 || index >= slots.size() || index == 1) {
            return ItemStack.EMPTY;
        }

        Slot slot = slots.get(index);

        if (!slot.hasStack()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();

        if (index == 0) {
            if (!insertItem(stack, 2, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!isAllowedItem(stack)
                    || !insertItem(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setStack(ItemStack.EMPTY);
        } else {
            slot.markDirty();
        }

        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTakeItem(player, stack);
        updateChanceProperty();

        return original;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return true;
    }

    @Override
    public void onClosed(PlayerEntity player) {
        super.onClosed(player);

        if (!player.getWorld().isClient) {
            ItemStack input = upgradeInventory.removeStack(0);

            if (!input.isEmpty()) {
                player.getInventory().offerOrDrop(input);
            }

            // Целевой предмет — только выбор, он не расходуется
            upgradeInventory.removeStack(1);
        }
    }
}
