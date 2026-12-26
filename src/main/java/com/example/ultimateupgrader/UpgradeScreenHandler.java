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

    private static final double[] MULTIPLIERS = {
            1.5, 2.0, 3.0, 4.0, 8.0
    };

    private static final double MULTIPLIER_PRICE_TOLERANCE = 0.05;
    private static final double PERCENT_CHANCE_TOLERANCE = 5.0;

    private static final List<Item> CATALOG = buildCatalog();

    private final Inventory upgradeInventory;
    private final PropertyDelegate properties = new ArrayPropertyDelegate(4);

    private ItemStack pendingReward = ItemStack.EMPTY;
    private boolean pendingRoll = false;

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

        // Координаты инвентаря не изменять.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(
                        playerInventory,
                        col + row * 9 + 9,
                        135 + col * 18,
                        168 + row * 18
                ));
            }
        }

        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(
                    playerInventory,
                    col,
                    135 + col * 18,
                    226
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

        return (int) Math.min(
                Integer.MAX_VALUE,
                Math.max(1L, total)
        );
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
        PricingContext context = createPricingContext(world);
        return getItemValue(stack, context);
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

        return Math.max(1, value);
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

        ItemStack defaultStack = item.getDefaultStack();

        int baseValue = getBaseValue(
                defaultStack,
                Registries.ITEM.getId(item).getPath()
        );

        if (depth > 24 || !visiting.add(item)) {
            return baseValue;
        }

        int cheapestRecipeValue = Integer.MAX_VALUE;
        boolean hasRecipe = false;

        for (Recipe<?> recipe : context.recipes) {
            ItemStack output;

            try {
                output = recipe.getOutput(context.world.getRegistryManager());
            } catch (Exception ignored) {
                continue;
            }

            if (output.isEmpty() || !output.isOf(item)) {
                continue;
            }

            int totalCost = 0;
            int ingredientCount = 0;
            boolean validRecipe = true;

            for (Ingredient ingredient : recipe.getIngredients()) {
                ItemStack[] matchingStacks = ingredient.getMatchingStacks();

                if (matchingStacks.length == 0) {
                    continue;
                }

                int cheapestIngredient = Integer.MAX_VALUE;

                for (ItemStack option : matchingStacks) {
                    if (option.isEmpty()) {
                        continue;
                    }

                    int optionValue = getRecipeValue(
                            option.getItem(),
                            context,
                            visiting,
                            depth + 1
                    );

                    cheapestIngredient = Math.min(
                            cheapestIngredient,
                            optionValue
                    );
                }

                if (cheapestIngredient == Integer.MAX_VALUE) {
                    validRecipe = false;
                    break;
                }

                totalCost += cheapestIngredient;
                ingredientCount++;
            }

            if (!validRecipe || ingredientCount == 0) {
                continue;
            }

            int outputCount = Math.max(1, output.getCount());

            int costPerItem = (int) Math.ceil(
                    (double) totalCost / outputCount
            );

            cheapestRecipeValue = Math.min(
                    cheapestRecipeValue,
                    Math.max(1, costPerItem)
            );

            hasRecipe = true;
        }

        visiting.remove(item);

        int result = hasRecipe ? cheapestRecipeValue : baseValue;
        context.cache.put(item, result);

        return result;
    }

    private static int getBaseValue(ItemStack stack, String id) {
        int value = switch (id) {
            case "dirt", "coarse_dirt", "rooted_dirt",
                    "sand", "red_sand", "gravel",
                    "clay_ball", "wheat_seeds", "beetroot_seeds" -> 1;

            case "grass_block", "cobblestone", "stone", "netherrack",
                    "end_stone", "deepslate", "tuff", "calcite",
                    "andesite", "diorite", "granite" -> 2;

            case "oak_log", "spruce_log", "birch_log", "jungle_log",
                    "acacia_log", "dark_oak_log", "mangrove_log",
                    "cherry_log", "bamboo_block" -> 4;

            case "coal" -> 8;
            case "raw_iron", "raw_copper" -> 15;
            case "raw_gold" -> 25;

            case "copper_ingot" -> 10;
            case "iron_ingot" -> 35;
            case "gold_ingot" -> 80;

            case "redstone" -> 6;
            case "lapis_lazuli" -> 20;
            case "quartz" -> 15;
            case "amethyst_shard" -> 25;

            case "iron_block" -> 315;
            case "gold_block" -> 720;
            case "copper_block" -> 90;

            case "diamond" -> 400;
            case "emerald" -> 250;
            case "diamond_block" -> 3600;
            case "emerald_block" -> 2250;

            case "netherite_scrap" -> 300;
            case "netherite_ingot" -> 1200;
            case "netherite_block" -> 10800;

            case "nether_star" -> 5000;
            case "elytra" -> 6000;
            case "dragon_egg" -> 10000;
            case "totem_of_undying" -> 1500;
            case "trident" -> 2500;
            case "heart_of_the_sea" -> 1200;
            case "shulker_box" -> 800;
            case "beacon" -> 7000;
            case "conduit" -> 1000;
            case "enchanted_golden_apple" -> 3000;
            case "golden_apple" -> 180;
            case "end_crystal" -> 400;
            case "sponge", "wet_sponge" -> 200;
            case "ancient_debris" -> 300;

            case "obsidian" -> 12;
            case "ender_pearl" -> 35;
            case "blaze_rod" -> 45;
            case "ghast_tear" -> 90;
            case "slime_ball" -> 12;
            case "prismarine_shard" -> 15;
            case "prismarine_crystals" -> 25;
            case "experience_bottle" -> 60;

            default -> valueFromRarityAndMaterial(stack, id);
        };

        return Math.max(1, value);
    }

    private static int valueFromRarityAndMaterial(ItemStack stack, String id) {
        int value = switch (stack.getRarity()) {
            case COMMON -> 5;
            case UNCOMMON -> 25;
            case RARE -> 120;
            case EPIC -> 600;
        };

        if (id.startsWith("wooden_")) {
            value = 8;
        } else if (id.startsWith("stone_")) {
            value = 20;
        } else if (id.startsWith("golden_")) {
            value = 60;
        } else if (id.startsWith("iron_")) {
            value = 100;
        } else if (id.startsWith("diamond_")) {
            value = 650;
        } else if (id.startsWith("netherite_")) {
            value = 1800;
        } else if (id.startsWith("leather_")) {
            value = 45;
        } else if (id.startsWith("chainmail_")) {
            value = 180;
        } else if (id.endsWith("_ore")) {
            value = 35;
        } else if (id.endsWith("_block")) {
            value = Math.max(value, 40);
        } else if (id.endsWith("_ingot")) {
            value = Math.max(value, 30);
        } else if (id.endsWith("_sword")) {
            value = Math.max(value, 35);
        } else if (id.endsWith("_pickaxe")) {
            value = Math.max(value, 45);
        } else if (id.endsWith("_axe")) {
            value = Math.max(value, 35);
        } else if (id.endsWith("_shovel") || id.endsWith("_hoe")) {
            value = Math.max(value, 20);
        } else if (id.endsWith("_helmet")) {
            value = Math.max(value, 35);
        } else if (id.endsWith("_chestplate")) {
            value = Math.max(value, 60);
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

    public static double calculateChance(ItemStack source, ItemStack target) {
        int sourceValue = getItemValue(source);
        int targetValue = getItemValue(target);

        if (sourceValue <= 0 || targetValue <= 0) {
            return 0.0;
        }

        return Math.max(
                0.1,
                Math.min(90.0, 90.0 * sourceValue / targetValue)
        );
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
        if (id == FINISH_ROLL_BUTTON_ID) {
            if (!player.getWorld().isClient) {
                completePendingRoll(player);
            }
            return true;
        }

        if (pendingRoll || isRollPending()) {
            return false;
        }

        if (id == 0) {
            performUpgrade(player);
            return true;
        }

        // Старые фиксированные кнопки.
        if (id >= MULTIPLIER_BUTTON_BASE
                && id < MULTIPLIER_BUTTON_BASE + MULTIPLIERS.length) {
            selectTargetByMultiplier(
                    player,
                    MULTIPLIERS[id - MULTIPLIER_BUTTON_BASE]
            );
            return true;
        }

        // Настраиваемые кнопки: множитель или процент.
        int customButtonEnd = CUSTOM_MULTIPLIER_BUTTON_BASE
                + 5 * CUSTOM_MULTIPLIER_BUTTON_STRIDE;

        if (id >= CUSTOM_MULTIPLIER_BUTTON_BASE
                && id < customButtonEnd) {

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

        // Выбор предмета из каталога с учётом количества.
        if (id >= SELECT_ITEM_QUANTITY_BUTTON_BASE) {
            int encoded = id - SELECT_ITEM_QUANTITY_BUTTON_BASE;

            int quantity = encoded / SELECT_ITEM_QUANTITY_MULTIPLIER;
            int rawId = encoded % SELECT_ITEM_QUANTITY_MULTIPLIER;

            if (quantity < 1 || quantity > 64) {
                return false;
            }

            if (rawId < 0 || rawId >= Registries.ITEM.size()) {
                return false;
            }

            Item selected = Registries.ITEM.get(rawId);

            if (selected == null || selected == Items.AIR
                    || !isAllowedItem(new ItemStack(selected))) {
                return false;
            }

            if (!player.getWorld().isClient) {
                upgradeInventory.setStack(
                        1,
                        new ItemStack(selected, quantity)
                );

                updateChanceProperty(player.getWorld());
                sendContentUpdates();
            }

            return true;
        }

        return false;
    }

    private void selectTargetByMultiplier(
            PlayerEntity player,
            double multiplier
    ) {
        if (player.getWorld().isClient || pendingRoll
                || !Double.isFinite(multiplier)
                || multiplier < 1.2
                || multiplier > 100.0) {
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
        double minimumValue = desiredValue
                * (1.0 - MULTIPLIER_PRICE_TOLERANCE);
        double maximumValue = desiredValue
                * (1.0 + MULTIPLIER_PRICE_TOLERANCE);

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

            if (candidateValue < minimumValue
                    || candidateValue > maximumValue) {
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

        if (bestItem == null) {
            return;
        }

        upgradeInventory.setStack(1, new ItemStack(bestItem));
        updateChanceProperty(player.getWorld());
        sendContentUpdates();
    }

    /**
     * Подбирает предмет с шансом, максимально близким к заданному.
     * Сначала ищет предметы в пределах ±5 процентных пунктов.
     * Если таких предметов нет, выбирает ближайший доступный вариант.
     */
    private void selectTargetByChance(
            PlayerEntity player,
            double desiredChance
    ) {
        if (player.getWorld().isClient || pendingRoll
                || !Double.isFinite(desiredChance)
                || desiredChance < 1.0
                || desiredChance > 90.0) {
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

            double candidateChance = calculateChance(
                    source,
                    candidateStack,
                    pricing
            );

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

        if (selected == null) {
            return;
        }

        upgradeInventory.setStack(1, selected.getDefaultStack());
        updateChanceProperty(player.getWorld());
        sendContentUpdates();
    }

    private boolean isIdBefore(Item candidate, Item current) {
        if (current == null) {
            return true;
        }

        return Registries.ITEM.getId(candidate).toString()
                .compareTo(Registries.ITEM.getId(current).toString()) < 0;
    }

    private void performUpgrade(PlayerEntity player) {
        if (player.getWorld().isClient || pendingRoll) {
            return;
        }

        ItemStack source = upgradeInventory.getStack(0);
        ItemStack target = upgradeInventory.getStack(1);

        if (source.isEmpty() || target.isEmpty()) {
            return;
        }

        if (!isAllowedItem(source) || !isAllowedItem(target)) {
            return;
        }

        if (source.isOf(target.getItem())) {
            return;
        }

        PricingContext pricing = createPricingContext(player.getWorld());

        // Используется фактический шанс выбранной пары предметов.
        double chance = calculateChance(source, target, pricing);

        if (chance <= 0.0) {
            return;
        }

        boolean success = player.getRandom().nextDouble() * 100.0 < chance;

        upgradeInventory.setStack(0, ItemStack.EMPTY);

        pendingReward = success ? target.copy() : ItemStack.EMPTY;
        pendingRoll = true;

        properties.set(0, (int) Math.round(chance * 10.0));
        properties.set(1, success ? 1 : 0);
        properties.set(2, properties.get(2) + 1);
        properties.set(3, 1);

        upgradeInventory.markDirty();
        sendContentUpdates();
    }

    private void completePendingRoll(PlayerEntity player) {
        if (!pendingRoll) {
            return;
        }

        pendingRoll = false;
        properties.set(3, 0);

        if (!pendingReward.isEmpty()) {
            ItemStack reward = pendingReward.copy();
            pendingReward = ItemStack.EMPTY;

            if (!player.getInventory().insertStack(reward)
                    && !reward.isEmpty()) {
                player.dropItem(reward, false);
            }
        }

        sendContentUpdates();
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
        if (pendingRoll || isRollPending()) {
            return;
        }

        super.onSlotClick(slotIndex, button, actionType, player);
        updateChanceProperty(player.getWorld());
        sendContentUpdates();
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        if (pendingRoll || isRollPending()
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
            completePendingRoll(player);

            ItemStack input = upgradeInventory.removeStack(0);

            if (!input.isEmpty()) {
                player.getInventory().offerOrDrop(input);
            }

            upgradeInventory.removeStack(1);
        }

        super.onClosed(player);
    }
}
