package com.example.ultimateupgrader;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Identifier;

public class UpgradeScreenHandler extends ScreenHandler {

    private static final String[] TYPES = {
            "sword", "pickaxe", "axe", "shovel", "hoe"
    };

    private static final String[] TIERS = {
            "wooden", "stone", "iron", "diamond", "netherite"
    };

    private final Inventory upgradeInventory;

    private int chance = 50;
    private int multiplier = 1;

    public UpgradeScreenHandler(int syncId, PlayerInventory playerInventory) {
        super(UltimateUpgrader.UPGRADE_SCREEN_HANDLER, syncId);

        upgradeInventory = new SimpleInventory(2);

        addSlot(new Slot(upgradeInventory, 0, 70, 58));

        addSlot(new Slot(upgradeInventory, 1, 370, 58) {
            @Override
            public boolean canInsert(ItemStack stack) {
                return false;
            }

            @Override
            public boolean canTakeItems(PlayerEntity player) {
                return false;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(
                        playerInventory,
                        col + row * 9 + 9,
                        149 + col * 18,
                        218 + row * 18
                ));
            }
        }

        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(
                    playerInventory,
                    col,
                    149 + col * 18,
                    276
            ));
        }
    }

    public int getChance() {
        return chance;
    }

    public int getMultiplier() {
        return multiplier;
    }

    public static Item getCatalogItem(int category, int tier) {
        if (category < 0 || category >= TYPES.length
                || tier < 0 || tier >= TIERS.length) {
            return null;
        }

        String itemId = TIERS[tier] + "_" + TYPES[category];
        Identifier identifier = new Identifier("minecraft", itemId);

        if (!Registries.ITEM.containsId(identifier)) {
            return null;
        }

        return Registries.ITEM.get(identifier);
    }

    public void setChance(int chance) {
        this.chance = Math.max(1, Math.min(100, chance));
    }

    public void setMultiplier(int multiplier) {
        if (multiplier == 2 || multiplier == 4 || multiplier == 8) {
            this.multiplier = multiplier;
        }
    }

    @Override
    public boolean onButtonClick(PlayerEntity player, int id) {
        switch (id) {
            case 0:
                setMultiplier(2);
                return true;

            case 1:
                setMultiplier(4);
                return true;

            case 2:
                setMultiplier(8);
                return true;

            case 3:
                setChance(30);
                return true;

            case 4:
                setChance(50);
                return true;

            case 5:
                setChance(70);
                return true;

            case 6:
                performUpgrade(player);
                return true;

            default:
                return false;
        }
    }

    private void performUpgrade(PlayerEntity player) {
        if (player.getWorld().isClient) {
            return;
        }

        ItemStack source = upgradeInventory.getStack(0);
        ItemStack target = upgradeInventory.getStack(1);

        if (source.isEmpty() || target.isEmpty()) {
            return;
        }

        if (source.getCount() < multiplier) {
            return;
        }

        if (source.getItem() == target.getItem()) {
            return;
        }

        if (Math.random() * 100 >= chance) {
            source.decrement(multiplier);

            if (source.isEmpty()) {
                upgradeInventory.setStack(0, ItemStack.EMPTY);
            }

            upgradeInventory.markDirty();
            return;
        }

        source.decrement(multiplier);

        if (source.isEmpty()) {
            upgradeInventory.setStack(0, ItemStack.EMPTY);
        }

        ItemStack result = target.copy();
        result.setCount(multiplier);

        if (!player.getInventory().insertStack(result)) {
            player.dropItem(result, false);
        }

        upgradeInventory.markDirty();
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int slotIndex) {
        ItemStack newStack = ItemStack.EMPTY;

        if (slotIndex < 0 || slotIndex >= this.slots.size()) {
            return ItemStack.EMPTY;
        }

        Slot slot = this.slots.get(slotIndex);

        if (slot == null || !slot.hasStack()) {
            return ItemStack.EMPTY;
        }

        ItemStack originalStack = slot.getStack();
        newStack = originalStack.copy();

        if (slotIndex < 2) {
            if (!this.insertItem(
                    originalStack,
                    2,
                    this.slots.size(),
                    true
            )) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!this.insertItem(
                    originalStack,
                    0,
                    1,
                    false
            )) {
                return ItemStack.EMPTY;
            }
        }

        if (originalStack.isEmpty()) {
            slot.setStack(ItemStack.EMPTY);
        } else {
            slot.markDirty();
        }

        return newStack;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return true;
    }

    @Override
    public void onClosed(PlayerEntity player) {
        super.onClosed(player);

        if (!player.getWorld().isClient) {
            ItemStack source = upgradeInventory.getStack(0);

            if (!source.isEmpty()) {
                if (!player.getInventory().insertStack(source)) {
                    player.dropItem(source, false);
                }
            }
        }
    }
}
