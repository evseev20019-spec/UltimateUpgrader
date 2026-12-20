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
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class UpgradeScreenHandler extends ScreenHandler {
    private static final String[] TYPES = {"sword", "pickaxe", "axe", "shovel", "hoe"};
    private static final String[] TIERS = {"wooden", "stone", "iron", "diamond", "netherite"};

    private final Inventory upgradeInventory;
    private int chance = 50;
    private int multiplier = 1;

    public UpgradeScreenHandler(int syncId, PlayerInventory playerInventory) {
        super(UltimateUpgrader.UPGRADE_SCREEN_HANDLER, syncId);
        upgradeInventory = new SimpleInventory(2);

        addSlot(new Slot(upgradeInventory, 0, 70, 58));
        addSlot(new Slot(upgradeInventory, 1, 370, 58) {
            @Override public boolean canInsert(ItemStack stack) { return false; }
            @Override public boolean canTakeItems(PlayerEntity player) { return false; }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9,
                        149 + col * 18, 218 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 149 + col * 18, 276));
        }
    }

    public int getChance() { return chance; }
    public int getMultiplier() { return multiplier; }

    public static Item getCatalogItem(int category, int tier) {
        if (category < 0 || category >= TYPES.length || tier < 0 || tier >= TIERS.length) {
