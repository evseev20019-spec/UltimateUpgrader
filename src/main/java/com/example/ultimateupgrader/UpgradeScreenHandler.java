package com.example.ultimateupgrader;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeType;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.StreamSupport;

public class UpgradeScreenHandler extends ScreenHandler {

    public static final int SELECT_ITEM_QUANTITY_BUTTON_BASE = 1_000_000;
    public static final int SELECT_ITEM_QUANTITY_MULTIPLIER = 65_536;
    public static final int FINISH_ROLL_BUTTON_ID = Integer.MAX_VALUE;

    private static final int MULTIPLIER_BUTTON_BASE = 1;

    public static final int CUSTOM_MULTIPLIER_BUTTON_BASE = 100_000;
    public static final int CUSTOM_MULTIPLIER_BUTTON_STRIDE = 20_001;
    public static final int CUSTOM_MULTIPLIER_SCALE = 100;
    public static final int CUSTOM_PERCENT_FLAG = 10_000;

    private static final double[] MULTIPLIERS = {1.5, 2.0, 3.0, 4.0, 8.0};

    private static final double MULTIPLIER_PRICE_TOLERANCE = 0.05;
    private static final double PERCENT_CHANCE_TOLERANCE = 5.0;

    private static final double MAX_UPGRADE_CHANCE = 75.0;

    private static final List<Item> CATALOG = buildCatalog();

    private final Inventory upgradeInventory;
    private final PropertyDelegate properties = new ArrayPropertyDelegate(7);

    private ItemStack pendingSource = ItemStack.EMPTY;
    private boolean pendingRoll = false;

    private static final int RESULT_FAILURE = 0;
    private static final int RESULT_SUCCESS = 1;
    private static final int RESULT_GREEN = 2;

    private static final double GREEN_SECTOR_CHANCE = 30.0;
    private static final int MAX_STREAK_LEVEL = 20;

    public static final class PricingContext {
        private final World world;
        private final List<Recipe<?>> recipes;
        private final Map<Item, Integer> cache = new HashMap<>();

        private PricingContext(World world) {
            this.world = world;
            recipes = new ArrayList<>();
            recipes.addAll(world.getRecipeManager().listAllOfType(RecipeType.CRAFTING));
            recipes.addAll(world.getRecipeManager().listAllOfType(RecipeType.SMITHING));
            recipes.addAll(world.getRecipeManager().listAllOfType(RecipeType.STONECUTTING));
        }
    }

    public static PricingContext createPricingContext(World world) {
        return world == null ? null : new PricingContext(world);
    }

    public UpgradeScreenHandler(int syncId, PlayerInventory playerInventory) {
        super(UltimateUpgrader.UPGRADE_SCREEN_HANDLER, syncId);

        upgradeInventory = new SimpleInventory(2);

        addSlot(new Slot(upgradeInventory, 0, 74, 59) {
            @Override
            public boolean canInsert(ItemStack stack) {
                return !stack.isEmpty() && isAllowedItem(stack);
            }
        });

        addSlot(new Slot(upgradeInventory, 1, 339, 59) {
            @Override
            public boolean canInsert(ItemStack stack) {
                return false;
            }

            @Override
            public boolean canTakeItems(PlayerEntity player) {
                return false;
            }
        });

        // Основной инвентарь.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(
                        playerInventory,
                        col + row * 9 + 9,
                        29 + col * 18,
                        198 + row * 18
                ));
            }
        }

        // Панель быстрого доступа.
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(
                    playerInventory,
                    col,
                    29 + col * 18,
                    256
            ));
        }

        addProperties(properties);
    }

    public static List<Item> getCatalog() {
        return CATALOG;
    }

    public static double[] getMultipliers() {
        return MULTIPLIERS.clone();
    }

    public boolean isRollPending() {
        return properties.get(3) == 1;
    }

    public boolean isStreakActive() {
        return properties.get(4) == 1;
    }

    public int getStreakLevel() {
        return properties.get(5);
    }

    public int getDefuseKits() {
        return properties.get(6);
    }

    public static boolean isAllowedItem(ItemStack stack) {
        if (stack.isEmpty() || stack.isOf(Items.AIR) || stack.hasNbt()) {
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
        Set<Integer> uniqueIds = new LinkedHashSet<>();

        StreamSupport.stream(Registries.ITEM.spliterator(), false)
                .filter(item -> item != Items.AIR)
                .filter(item -> isAllowedItem(new ItemStack(item)))
                .forEach(item -> uniqueIds.add(Registries.ITEM.getRawId(item)));

        List<Item> items = new ArrayList<>();

        for (int rawId : uniqueIds) {
            Item item = Registries.ITEM.get(rawId);
            if (item != Items.AIR) {
                items.add(item);
            }
        }

        items.sort(
                Comparator.comparingInt(
                        (Item item) -> getItemValue(item.getDefaultStack())
                ).thenComparing(item -> Registries.ITEM.getId(item).toString())
        );

        return List.copyOf(items);
    }

    private static int multiplyValueByCount(int value, int count) {
        long total = (long) value * Math.max(1, count);
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, total));
    }

    public static int getItemValue(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }

        int value = getBaseValue(
                stack,
                Registries.ITEM.getId(stack.getItem()).getPath()
        );

        value = applyDurability(stack, value);
        return multiplyValueByCount(value, stack.getCount());
    }

    public static int getItemValue(ItemStack stack, World world) {
        return getItemValue(stack, createPricingContext(world));
    }

    public static int getItemValue(ItemStack stack, PricingContext context) {
        if (stack.isEmpty()) {
            return 0;
        }

        if (context == null) {
            return getItemValue(stack);
        }

        int value = getRecipeValue(
                stack.getItem(),
                context,
                new HashSet<>(),
                0
        );

        value = applyDurability(stack, value);
        return multiplyValueByCount(value, stack.getCount());
    }

    private static int applyDurability(ItemStack stack, int value) {
        if (stack.isDamageable()) {
            double durability = (double) (
                    stack.getMaxDamage() - stack.getDamage()
            ) / Math.max(1, stack.getMaxDamage());

            value = Math.max(
                    1,
                    (int) Math.ceil(value * Math.max(0.05, durability))
            );
        }

        return value;
    }

    private static int getRecipeValue(
            Item item,
            PricingContext context,
            Set<Item> visiting,
            int depth
    ) {
        Integer cached = context.cache.get(item);
        if (cached != null) {
            return cached;
        }

        int fallback = getBaseValue(
                item.getDefaultStack(),
                Registries.ITEM.getId(item).getPath()
        );

        if (depth >= 8 || !visiting.add(item)) {
            return fallback;
        }

        int bestValue = fallback;

        for (Recipe<?> recipe : context.recipes) {
            if (recipe == null) {
                continue;
            }

            ItemStack output;

            try {
                output = recipe.getOutput(context.world.getRegistryManager());
            } catch (Exception ignored) {
                continue;
            }

            if (output.isEmpty() || output.getItem() != item) {
                continue;
            }

            int ingredientValue = 0;

            for (Ingredient ingredient : recipe.getIngredients()) {
                if (ingredient.isEmpty()) {
                    continue;
                }

                int cheapest = Integer.MAX_VALUE;

                for (ItemStack ingredientStack : ingredient.getMatchingStacks()) {
                    if (ingredientStack.isEmpty()) {
                        continue;
                    }

                    int value = getRecipeValue(
                            ingredientStack.getItem(),
                            context,
                            visiting,
                            depth + 1
                    );

                    cheapest = Math.min(cheapest, value);
                }

                if (cheapest != Integer.MAX_VALUE) {
                    ingredientValue += cheapest;
                }
            }

            if (ingredientValue > 0) {
                int outputCount = Math.max(1, output.getCount());

                int calculated = (int) Math.ceil(
                        ingredientValue / (double) outputCount
                );

                bestValue = Math.max(bestValue, calculated);
            }
        }

        visiting.remove(item);
        context.cache.put(item, Math.max(1, bestValue));

        return Math.max(1, bestValue);
    }

    private static int getBaseValue(ItemStack stack, String id) {
        int value = 1;

        if (id.contains("diamond")) {
            value = 400;
        } else if (id.contains("emerald")) {
            value = 250;
        } else if (id.contains("netherite_block")) {
            value = 10800;
        } else if (id.contains("netherite_ingot")) {
            value = 1200;
        } else if (id.contains("nether_star")) {
            value = 5000;
        } else if (id.contains("elytra")) {
            value = 6000;
        } else if (id.contains("dragon_egg")) {
            value = 10000;
        } else if (id.contains("ancient_debris")) {
            value = 300;
        } else if (id.contains("gold_ingot")) {
            value = 20;
        } else if (id.contains("iron_ingot")) {
            value = 10;
        } else if (id.contains("copper_ingot")) {
            value = 5;
        } else if (id.contains("coal")) {
            value = 3;
        } else if (id.contains("lapis")) {
            value = 5;
        } else if (id.contains("redstone")) {
            value = 4;
        } else if (id.contains("amethyst")) {
            value = 12;
        } else if (id.contains("quartz")) {
            value = 8;
        } else if (id.contains("obsidian")) {
            value = 10;
        } else if (id.contains("nether_brick")) {
            value = 4;
        } else if (id.contains("stone")) {
            value = 2;
        } else if (id.contains("dirt")) {
            value = 1;
        }

        if (id.endsWith("_helmet")) {
            value = Math.max(value, 80);
        } else if (id.endsWith("_chestplate")) {
            value = Math.max(value, 100);
        } else if (id.endsWith("_leggings")) {
            value = Math.max(value, 50);
        } else if (id.endsWith("_boots")) {
            value = Math.max(value, 30);
        }

        if (id.contains("diamond")) {
            value = Math.max(value, 400);
        }

        if (id.contains("netherite")) {
            value = Math.max(value, 1200);
        }

        if (id.contains("ancient_debris")) {
            value = Math.max(value, 300);
        }

        return value;
    }

    /**
     * Точный шанс:
     * стоимость исходного предмета / стоимость целевого предмета * 100.
     *
     * Здесь нет дополнительного множителя 90 и нет искусственного ограничения
     * до 90 процентов.
     */
    public static double calculateChance(ItemStack source, ItemStack target) {
        int sourceValue = getItemValue(source);
        int targetValue = getItemValue(target);

        if (sourceValue <= 0 || targetValue <= 0) {
            return 0.0;
        }

        return sourceValue / (double) targetValue * 100.0;
    }

    public static double calculateChance(
            ItemStack source,
            ItemStack target,
            PricingContext context
    ) {
        int sourceValue = getItemValue(source, context);
        int targetValue = getItemValue(target, context);

        if (sourceValue <= 0 || targetValue <= 0) {
            return 0.0;
        }

        return sourceValue / (double) targetValue * 100.0;
    }

    /**
     * Проверяет все условия запуска апгрейда.
     * Целевой предмет должен быть дороже исходного,
     * а шанс не должен превышать 75 процентов.
     */
    public static boolean isUpgradeAllowed(
            ItemStack source,
            ItemStack target,
            PricingContext context
    ) {
        if (source == null || target == null
                || source.isEmpty() || target.isEmpty()
                || !isAllowedItem(source) || !isAllowedItem(target)
                || source.isOf(target.getItem())) {
            return false;
        }

        int sourceValue = getItemValue(source, context);
        int targetValue = getItemValue(target, context);

        if (sourceValue <= 0 || targetValue <= sourceValue) {
            return false;
        }

        double chance = sourceValue / (double) targetValue * 100.0;

        return chance > 0.0 && chance <= MAX_UPGRADE_CHANCE;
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
        if (id == FINISH_ROLL_BUTTON_ID) {
            if (!player.getWorld().isClient) {
                completePendingRoll(player);
            }
            return true;
        }

        if (pendingRoll || isRollPending() || isStreakActive()) {
            return false;
        }

        if (id == 0) {
            return performUpgrade(player);
        }

        if (id >= MULTIPLIER_BUTTON_BASE
                && id < MULTIPLIER_BUTTON_BASE + MULTIPLIERS.length) {
            selectTargetByMultiplier(
                    player,
                    MULTIPLIERS[id - MULTIPLIER_BUTTON_BASE]
            );
            return true;
        }

        int customButtonEnd = CUSTOM_MULTIPLIER_BUTTON_BASE
                + 5 * CUSTOM_MULTIPLIER_BUTTON_STRIDE;

        if (id >= CUSTOM_MULTIPLIER_BUTTON_BASE && id < customButtonEnd) {
            int encoded = id - CUSTOM_MULTIPLIER_BUTTON_BASE;

            int index = encoded / CUSTOM_MULTIPLIER_BUTTON_STRIDE;
            int valueCode = encoded % CUSTOM_MULTIPLIER_BUTTON_STRIDE;

            if (index < 0 || index >= 5) {
                return false;
            }

            if (valueCode >= CUSTOM_PERCENT_FLAG) {
                int scaledPercent = valueCode - CUSTOM_PERCENT_FLAG;

                if (scaledPercent < 100 || scaledPercent > 9000) {
                    return false;
                }

                double desiredChance =
                        scaledPercent / (double) CUSTOM_MULTIPLIER_SCALE;

                selectTargetByChance(player, desiredChance);
                return true;
            }

            if (valueCode < 120 || valueCode > 10_000) {
                return false;
            }

            double multiplier =
                    valueCode / (double) CUSTOM_MULTIPLIER_SCALE;

            selectTargetByMultiplier(player, multiplier);
            return true;
        }

        if (id >= SELECT_ITEM_QUANTITY_BUTTON_BASE) {
            int encoded = id - SELECT_ITEM_QUANTITY_BUTTON_BASE;

            int quantity = encoded / SELECT_ITEM_QUANTITY_MULTIPLIER;
            int rawId = encoded % SELECT_ITEM_QUANTITY_MULTIPLIER;

            if (quantity < 1 || quantity > 64
                    || rawId < 0 || rawId >= Registries.ITEM.size()) {
                return false;
            }

            Item selected = Registries.ITEM.get(rawId);

            if (selected == null || selected == Items.AIR
                    || !isAllowedItem(new ItemStack(selected))) {
                return false;
            }

            if (!player.getWorld().isClient) {
                ItemStack source = upgradeInventory.getStack(0);

                // Количество целевых предметов ограничено исходным стеком
                // и максимальным размером стака выбранного предмета.
                if ((!source.isEmpty() && quantity > source.getCount())
                        || quantity > selected.getMaxCount()) {
                    return false;
                }

                upgradeInventory.setStack(1, new ItemStack(selected, quantity));
                updateChanceProperty(player.getWorld());
                sendContentUpdates();
            }

            return true;
        }

        return false;
    }

    private void selectTargetByMultiplier(PlayerEntity player, double multiplier) {
        if (player.getWorld().isClient || pendingRoll
                || !Double.isFinite(multiplier)
                || multiplier < 1.2 || multiplier > 100.0) {
            return;
        }

        ItemStack source = upgradeInventory.getStack(0);
        if (source.isEmpty()) {
            return;
        }

        PricingContext pricing = createPricingContext(player.getWorld());
        int sourceValue = getItemValue(source, pricing);

        if (sourceValue <= 0) {
            return;
        }

        double desiredValue = sourceValue * multiplier;
        double minimumValue = desiredValue * (1.0 - MULTIPLIER_PRICE_TOLERANCE);
        double maximumValue = desiredValue * (1.0 + MULTIPLIER_PRICE_TOLERANCE);

        Item bestItem = null;
        double bestDifference = Double.MAX_VALUE;

        for (Item candidate : CATALOG) {
            if (candidate == source.getItem()) {
                continue;
            }

            ItemStack candidateStack = candidate.getDefaultStack();

            if (!isAllowedItem(candidateStack)) {
                continue;
            }

            int candidateValue = getItemValue(candidateStack, pricing);

            if (candidateValue < minimumValue || candidateValue > maximumValue) {
                continue;
            }

            double difference = Math.abs(candidateValue - desiredValue);

            if (difference < bestDifference
                    || (Double.compare(difference, bestDifference) == 0
                    && isIdBefore(candidate, bestItem))) {
                bestDifference = difference;
                bestItem = candidate;
            }
        }

        if (bestItem != null) {
            upgradeInventory.setStack(1, new ItemStack(bestItem));
            updateChanceProperty(player.getWorld());
            sendContentUpdates();
        }
    }

    private void selectTargetByChance(PlayerEntity player, double desiredChance) {
        if (player.getWorld().isClient || pendingRoll
                || !Double.isFinite(desiredChance)
                || desiredChance < 1.0 || desiredChance > 90.0) {
            return;
        }

        ItemStack source = upgradeInventory.getStack(0);
        if (source.isEmpty()) {
            return;
        }

        PricingContext pricing = createPricingContext(player.getWorld());

        Item bestWithinTolerance = null;
        double bestWithinDifference = Double.MAX_VALUE;

        Item bestOverall = null;
        double bestOverallDifference = Double.MAX_VALUE;

        for (Item candidate : CATALOG) {
            if (candidate == source.getItem()) {
                continue;
            }

            ItemStack candidateStack = candidate.getDefaultStack();
            if (!isAllowedItem(candidateStack)) {
                continue;
            }

            double candidateChance = calculateChance(source, candidateStack, pricing);
            if (candidateChance <= 0.0) {
                continue;
            }

            double difference = Math.abs(candidateChance - desiredChance);

            if (difference < bestOverallDifference
                    || (Double.compare(difference, bestOverallDifference) == 0
                    && isIdBefore(candidate, bestOverall))) {
                bestOverallDifference = difference;
                bestOverall = candidate;
            }

            if (difference <= PERCENT_CHANCE_TOLERANCE
                    && (difference < bestWithinDifference
                    || (Double.compare(difference, bestWithinDifference) == 0
                    && isIdBefore(candidate, bestWithinTolerance)))) {
                bestWithinDifference = difference;
                bestWithinTolerance = candidate;
            }
        }

        Item selected = bestWithinTolerance != null
                ? bestWithinTolerance
                : bestOverall;

        if (selected != null) {
            upgradeInventory.setStack(1, selected.getDefaultStack());
            updateChanceProperty(player.getWorld());
            sendContentUpdates();
        }
    }

    private boolean isIdBefore(Item candidate, Item current) {
        if (current == null) {
            return true;
        }

        return Registries.ITEM.getId(candidate).toString()
                .compareTo(Registries.ITEM.getId(current).toString()) < 0;
    }

    private boolean performUpgrade(PlayerEntity player) {
        if (player.getWorld().isClient || pendingRoll || isStreakActive()) {
            return false;
        }

        ItemStack source = upgradeInventory.getStack(0);
        ItemStack target = upgradeInventory.getStack(1);

        PricingContext pricing = createPricingContext(player.getWorld());

        if (!isUpgradeAllowed(source, target, pricing)) {
            updateChanceProperty(player.getWorld());
            sendContentUpdates();
            return false;
        }

        startPendingRoll(player);
        return pendingRoll;
    }

    /**
     * Запускает прокрутку, но НЕ удаляет исходный предмет из слота.
     * Слот блокируется от взаимодействия до завершения анимации.
     */
    private void startPendingRoll(PlayerEntity player) {
        if (player.getWorld().isClient || pendingRoll) {
            return;
        }

        ItemStack source = upgradeInventory.getStack(0);
        ItemStack target = upgradeInventory.getStack(1);

        if (!isAllowedItem(source) || !isAllowedItem(target)) {
            return;
        }

        PricingContext pricing = createPricingContext(player.getWorld());

        if (!isUpgradeAllowed(source, target, pricing)) {
            return;
        }

        double chance = calculateChance(source, target, pricing);

        double roll = player.getRandom().nextDouble() * 100.0;
        int result = RESULT_FAILURE;

        if (roll < chance) {
            result = roll < Math.min(GREEN_SECTOR_CHANCE, chance)
                    ? RESULT_GREEN
                    : RESULT_SUCCESS;
        }

        pendingSource = source.copy();

        // Исходный предмет остаётся в upgradeInventory.
        pendingRoll = true;

        properties.set(0, (int) Math.round(chance * 10.0));
        properties.set(1, result);
        properties.set(2, properties.get(2) + 1);
        properties.set(3, 1);

        upgradeInventory.markDirty();
        sendContentUpdates();
    }

    private Item findTargetByMultiplier(
            ItemStack source,
            double multiplier,
            World world
    ) {
        if (source.isEmpty() || world == null
                || !Double.isFinite(multiplier) || multiplier <= 1.0) {
            return null;
        }

        PricingContext pricing = createPricingContext(world);
        int sourceValue = getItemValue(source, pricing);

        if (sourceValue <= 0) {
            return null;
        }

        double desiredValue = sourceValue * multiplier;
        double minimumValue = desiredValue * (1.0 - MULTIPLIER_PRICE_TOLERANCE);
        double maximumValue = desiredValue * (1.0 + MULTIPLIER_PRICE_TOLERANCE);

        Item bestItem = null;
        double bestDifference = Double.MAX_VALUE;

        for (Item candidate : CATALOG) {
            if (candidate == source.getItem()) {
                continue;
            }

            ItemStack candidateStack = candidate.getDefaultStack();
            if (!isAllowedItem(candidateStack)) {
                continue;
            }

            int candidateValue = getItemValue(candidateStack, pricing);

            if (candidateValue < minimumValue || candidateValue > maximumValue) {
                continue;
            }

            double difference = Math.abs(candidateValue - desiredValue);

            if (difference < bestDifference
                    || (Double.compare(difference, bestDifference) == 0
                    && isIdBefore(candidate, bestItem))) {
                bestDifference = difference;
                bestItem = candidate;
            }
        }

        return bestItem;
    }

    private void giveItem(PlayerEntity player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }

        ItemStack reward = stack.copy();

        if (!player.getInventory().insertStack(reward) && !reward.isEmpty()) {
            player.dropItem(reward, false);
        }
    }

    /**
     * Завершение стрика, когда достигнут лимит или больше нет подходящей цели.
     * Выигранный предмет остаётся в исходном слоте.
     */
    private void endStreak(PlayerEntity player, ItemStack current) {
        upgradeInventory.setStack(0,
                current == null ? ItemStack.EMPTY : current.copy());

        upgradeInventory.setStack(1, ItemStack.EMPTY);

        properties.set(4, 0);
        properties.set(5, 0);
        properties.set(6, 0);

        pendingSource = ItemStack.EMPTY;

        updateChanceProperty(player.getWorld());
        upgradeInventory.markDirty();
        sendContentUpdates();
    }

    /**
     * Для стрика сначала ищем цель в обычном диапазоне 2x ±5%.
     * Если такой цели нет, выбираем ближайший предмет дороже текущего,
     * но с шансом не выше 75%.
     */
    private Item findStreakTarget(ItemStack source, World world) {
        if (source.isEmpty() || world == null) {
            return null;
        }

        PricingContext pricing = createPricingContext(world);
        int sourceValue = getItemValue(source, pricing);

        if (sourceValue <= 0) {
            return null;
        }

        // Сначала проверяем стандартную цель около 2x, но не допускаем
        // стоимость выше 2x: это означало бы шанс ниже 50%.
        Item exactTarget = findTargetByMultiplier(source, 2.0, world);
        if (exactTarget != null) {
            int exactValue = getItemValue(exactTarget.getDefaultStack(), pricing);
            double exactChance = sourceValue * 100.0 / exactValue;
            if (exactChance > 50.0 && exactChance <= MAX_UPGRADE_CHANCE) {
                return exactTarget;
            }
        }

        double minimumTargetValue = sourceValue / (MAX_UPGRADE_CHANCE / 100.0);
        double maximumTargetValueExclusive = sourceValue * 2.0;

        Item bestItem = null;
        double bestDifference = Double.MAX_VALUE;

        for (Item candidate : CATALOG) {
            if (candidate == source.getItem()) {
                continue;
            }

            ItemStack candidateStack = candidate.getDefaultStack();
            if (!isAllowedItem(candidateStack)) {
                continue;
            }

            int candidateValue = getItemValue(candidateStack, pricing);

            // Запасной предмет допускается только при шансе строго выше 50%
            // и не выше 75%: стоимость цели строго меньше 2x, но не меньше
            // стоимости исходного предмета / 0.75.
            if (candidateValue <= sourceValue
                    || candidateValue < minimumTargetValue
                    || candidateValue >= maximumTargetValueExclusive) {
                continue;
            }

            double difference = Math.abs(candidateValue - maximumTargetValueExclusive);

            if (difference < bestDifference
                    || (Double.compare(difference, bestDifference) == 0
                    && isIdBefore(candidate, bestItem))) {
                bestDifference = difference;
                bestItem = candidate;
            }
        }

        return bestItem;
    }

    private boolean prepareNextStreakRound(PlayerEntity player, ItemStack wonItem) {
        Item nextTarget = findStreakTarget(wonItem, player.getWorld());

        if (nextTarget == null) {
            return false;
        }

        upgradeInventory.setStack(0, wonItem.copy());
        upgradeInventory.setStack(1, nextTarget.getDefaultStack());

        updateChanceProperty(player.getWorld());
        return true;
    }

    /**
     * Применяет результат только после окончания анимации.
     *
     * FAILURE: исходный предмет теряется в обычном режиме.
     * SUCCESS: исходный предмет заменяется целевым.
     * GREEN: предмет заменяется выигрышным и начинается стрик.
     */
    private void completePendingRoll(PlayerEntity player) {
        if (!pendingRoll) {
            return;
        }

        pendingRoll = false;
        properties.set(3, 0);

        int result = properties.get(1);

        ItemStack sourceBeforeRoll = upgradeInventory.getStack(0).copy();
        ItemStack target = upgradeInventory.getStack(1).copy();

        pendingSource = ItemStack.EMPTY;

        if (sourceBeforeRoll.isEmpty() || target.isEmpty()) {
            upgradeInventory.setStack(0, ItemStack.EMPTY);
            upgradeInventory.setStack(1, ItemStack.EMPTY);
            resetStreakProperties();
            updateChanceProperty(player.getWorld());
            sendContentUpdates();
            return;
        }

        if (isStreakActive()) {
            completeStreakRound(player, result, sourceBeforeRoll, target);

        } else if (result == RESULT_GREEN) {
            // Зелёный сектор: исходный предмет заменяется выигрышным.
            upgradeInventory.setStack(0, target.copy());

            properties.set(4, 1);
            properties.set(5, 1);
            properties.set(6, 0);

            if (properties.get(5) >= MAX_STREAK_LEVEL
                    || !prepareNextStreakRound(player, target)) {
                endStreak(player, target);
            } else {
                startPendingRoll(player);
            }

        } else if (result == RESULT_SUCCESS) {
            // Обычная победа: предмет заменяется выигрышным.
            upgradeInventory.setStack(0, target.copy());
            upgradeInventory.setStack(1, ItemStack.EMPTY);

        } else {
            // Обычный проигрыш: исходный предмет теряется.
            upgradeInventory.setStack(0, ItemStack.EMPTY);
            upgradeInventory.setStack(1, ItemStack.EMPTY);
        }

        upgradeInventory.markDirty();

        if (!pendingRoll) {
            updateChanceProperty(player.getWorld());
        }

        sendContentUpdates();
    }

    private void completeStreakRound(
            PlayerEntity player,
            int result,
            ItemStack sourceBeforeRoll,
            ItemStack target
    ) {
        if (result == RESULT_GREEN) {
            // Зелёный сектор в стрике: предмет остаётся прежним.
            properties.set(6, properties.get(6) + 1);

            upgradeInventory.setStack(0, sourceBeforeRoll.copy());

            // Цель остаётся прежней — следующий раунд продолжается.
            startPendingRoll(player);
            return;
        }

        if (result == RESULT_SUCCESS) {
            // Успех: текущий предмет заменяется выигрышным.
            int nextLevel = properties.get(5) + 1;

            upgradeInventory.setStack(0, target.copy());
            properties.set(5, nextLevel);

            if (nextLevel >= MAX_STREAK_LEVEL
                    || !prepareNextStreakRound(player, target)) {
                endStreak(player, target);
            } else {
                startPendingRoll(player);
            }

            return;
        }

        // Проигрыш: используем Defuse Kit, если он есть.
        if (properties.get(6) > 0) {
            properties.set(6, properties.get(6) - 1);

            // Предмет остаётся в исходном слоте.
            upgradeInventory.setStack(0, sourceBeforeRoll.copy());

            // Продолжаем попытку с прежней целью.
            startPendingRoll(player);

        } else {
            // Стрик закончился проигрышем без Defuse Kit.
            // Последний выигранный предмет выдаётся игроку.
            giveItem(player, sourceBeforeRoll);

            upgradeInventory.setStack(0, ItemStack.EMPTY);
            upgradeInventory.setStack(1, ItemStack.EMPTY);

            resetStreakProperties();
            pendingSource = ItemStack.EMPTY;
        }
    }

    private void resetStreakProperties() {
        properties.set(4, 0);
        properties.set(5, 0);
        properties.set(6, 0);
    }

    private void updateChanceProperty(World world) {
        PricingContext pricing = createPricingContext(world);

        properties.set(
                0,
                (int) Math.round(calculateChance(
                        upgradeInventory.getStack(0),
                        upgradeInventory.getStack(1),
                        pricing
                ) * 10.0)
        );
    }

    @Override
    public void onSlotClick(
            int slotIndex,
            int button,
            SlotActionType actionType,
            PlayerEntity player
    ) {
        if (pendingRoll || isRollPending() || isStreakActive()) {
            return;
        }

        super.onSlotClick(slotIndex, button, actionType, player);

        updateChanceProperty(player.getWorld());
        sendContentUpdates();
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        if (pendingRoll || isRollPending() || isStreakActive()
                || index < 0 || index >= slots.size() || index == 1) {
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
            if (!isAllowedItem(stack) || !insertItem(stack, 0, 1, false)) {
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
        updateChanceProperty(player.getWorld());

        return original;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return true;
    }

    @Override
    public void onClosed(PlayerEntity player) {
        if (!player.getWorld().isClient) {
            ItemStack itemToReturn = ItemStack.EMPTY;

            if (pendingRoll || isRollPending()) {
                int result = properties.get(1);

                ItemStack source = upgradeInventory.getStack(0).copy();
                ItemStack target = upgradeInventory.getStack(1).copy();

                if (isStreakActive()) {
                    if (result == RESULT_SUCCESS) {
                        // Успех в стрике: возвращаем выигранную цель.
                        itemToReturn = target;

                    } else {
                        // При зелёном результате, проигрыше с Defuse Kit
                        // и проигрыше без него возвращаем текущий выигранный
                        // предмет из исходного слота.
                        itemToReturn = source;
                    }

                } else if (result == RESULT_SUCCESS || result == RESULT_GREEN) {
                    // Обычная победа или запуск стрика:
                    // возвращаем целевой предмет.
                    itemToReturn = target;
                }

                // Обычный проигрыш без стрика ничего не возвращает.
                pendingRoll = false;
                properties.set(3, 0);
                pendingSource = ItemStack.EMPTY;

            } else if (isStreakActive()) {
                // Если меню закрыто между раундами стрика,
                // сохраняем текущий исходный предмет.
                itemToReturn = upgradeInventory.getStack(0).copy();

            } else {
                // Обычный предмет, лежащий в исходном слоте,
                // возвращается игроку при закрытии меню.
                ItemStack input = upgradeInventory.getStack(0).copy();

                if (!input.isEmpty()) {
                    player.getInventory().offerOrDrop(input);
                }
            }

            if (!itemToReturn.isEmpty()) {
                giveItem(player, itemToReturn);
            }

            upgradeInventory.setStack(0, ItemStack.EMPTY);
            upgradeInventory.setStack(1, ItemStack.EMPTY);

            resetStreakProperties();
        }

        super.onClosed(player);
    }
}
