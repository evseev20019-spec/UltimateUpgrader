package com.example.ultimateupgrader;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.block.FabricBlockSettings;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.ItemGroups;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class UltimateUpgrader implements ModInitializer {
    public static final String MOD_ID = "ultimate_upgrader";
    public static final Block UPGRADE_STATION = new UpgradeStationBlock(
            FabricBlockSettings.create().mapColor(MapColor.IRON_GRAY).strength(3.5f, 6.0f).requiresTool()
    );

    @Override
    public void onInitialize() {
        Registry.register(Registries.BLOCK, new Identifier(MOD_ID, "upgrade_station"), UPGRADE_STATION);
        Item stationItem = Registry.register(Registries.ITEM, new Identifier(MOD_ID, "upgrade_station"),
                new BlockItem(UPGRADE_STATION, new FabricItemSettings()));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(entries -> entries.add(stationItem));
    }
}
