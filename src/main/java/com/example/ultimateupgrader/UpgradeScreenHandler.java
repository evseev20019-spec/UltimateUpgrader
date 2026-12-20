
package com.example.ultimateupgrader;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;

public class UpgradeScreenHandler extends ScreenHandler {

    private final Inventory upgradeInventory;

    private int chance = 50;
    private int multiplier = 1;

    public UpgradeScreenHandler(int syncId, PlayerInventory inventory) {
        super(UltimateUpgrader.UPGRADE_SCREEN_HANDLER, syncId);

        upgradeInventory = new SimpleInventory(2);

        // Input slot
        addSlot(new Slot(upgradeInventory, 0, 42, 67));

        // Target slot
        addSlot(new Slot(upgradeInventory, 1, 278, 67));

        // Inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(
                        inventory,
                        col + row * 9 + 9,
                        79 + col * 18,
                        168 + row * 18
                ));
            }
        }

        // Hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(
                    inventory,
                    col,
                    79 + col * 18,
                    226
            ));
        }
    }

    public int getChance() {
        return chance;
    }

    public int getMultiplier() {
        return multiplier;
    }

    @Override
    public boolean onButtonClick(PlayerEntity player, int id) {

        switch (id) {
            case 0:
                multiplier = 2;
                return true;

            case 1:
                multiplier = 4;
                return true;

            case 2:
                multiplier = 8;
                return true;

            case 3:
                chance = 30;
                return true;

            case 4:
                chance = 50;
                return true;

            case 5:
                chance = 70;
                return true;

            case 6:
                performUpgrade(player);
                return true;

            default:
                return false;
        }
    }

    private void performUpgrade(PlayerEntity player) {

        ItemStack source = upgradeInventory.getStack(0);
        ItemStack target = upgradeInventory.getStack(1);

        if (source.isEmpty() || target.isEmpty()) {
            player.sendMessage(
                    Text.translatable("message.ultimate_upgrader.fill_both"),
                    true
            );
            return;
        }

        if (source.getCount() < multiplier) {
            player.sendMessage(
                    Text.literal("Недостаточно исходных предметов!"),
                    true
            );
            return;
        }

        int sourceTier = getTier(source);
        int targetTier = getTier(target);

        String sourceName =
                Registries.ITEM.getId(source.getItem()).getPath();

        String targetName =
                Registries.ITEM.getId(target.getItem()).getPath();

        if (sourceTier < 0
                || targetTier <= sourceTier
                || !getBaseName(sourceName).equals(getBaseName(targetName))) {

            player.sendMessage(
                    Text.translatable("message.ultimate_upgrader.invalid_pair"),
                    true
            );
            return;
        }

        boolean success =
                player.getRandom().nextInt(100) < chance;

        source.decrement(multiplier);

        if (success) {
            for (int i = 0; i < multiplier; i++) {
                ItemStack result = target.copy();
                result.setCount(1);

                if (!player.getInventory().insertStack(result)) {
                    player.dropItem(result, false);
                }
            }

            player.sendMessage(
                    Text.literal("УСПЕХ! Шанс: " + chance + "%"),
                    true
            );

        } else {
            player.sendMessage(
                    Text.literal("НЕУДАЧА! Предметы потеряны."),
                    true
            );
        }

        upgradeInventory.markDirty();
        sendContentUpdates();
    }

    private static int getTier(ItemStack stack) {

        if (stack.isEmpty()) return -1;

        String name =
                Registries.ITEM.getId(stack.getItem()).getPath();

        if (name.startsWith("wooden_")) return 0;
        if (name.startsWith("stone_")) return 1;
        if (name.startsWith("iron_")) return 2;
        if (name.startsWith("golden_")) return 2;
        if (name.startsWith("diamond_")) return 3;
        if (name.startsWith("netherite_")) return 4;

        return -1;
    }

    private static String getBaseName(String name) {

        String[] prefixes = {
                "wooden_",
                "stone_",
                "iron_",
                "golden_",
                "diamond_",
                "netherite_"
        };

        for (String prefix : prefixes) {
            if (name.startsWith(prefix)) {
                return name.substring(prefix.length());
            }
        }

        return name;
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {

        ItemStack empty = ItemStack.EMPTY;

        if (index < 0 || index >= slots.size()) {
            return empty;
        }

        Slot slot = slots.get(index);

        if (!slot.hasStack()) {
            return empty;
        }

        ItemStack original = slot.getStack();
        ItemStack copy = original.copy();

        if (index < 2) {
            if (!insertItem(original, 2, slots.size(), true)) {
                return empty;
            }
        } else {
            if (!insertItem(original, 0, 2, false)) {
                return empty;
            }
        }

        if (original.isEmpty()) {
            slot.setStack(ItemStack.EMPTY);
        } else {
            slot.markDirty();
        }

        if (original.getCount() == copy.getCount()) {
            return empty;
        }

        slot.onTakeItem(player, original);
        return copy;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return true;
    }

    @Override
    public void onClosed(PlayerEntity player) {

        super.onClosed(player);

        if (!player.getWorld().isClient) {
            for (int i = 0; i < upgradeInventory.size(); i++) {
                ItemStack stack = upgradeInventory.removeStack(i);

                if (!stack.isEmpty()) {
                    player.getInventory().offerOrDrop(stack);
                }
            }
        }
    }
}
