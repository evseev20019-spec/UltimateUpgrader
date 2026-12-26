package com.example.ultimateupgrader;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.screenhandler.v1.ScreenHandlerRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Identifier;

public class UltimateUpgrader implements ModInitializer {

    public static final String MOD_ID = "ultimate_upgrader";

    public static final ScreenHandlerType<UpgradeScreenHandler> UPGRADE_SCREEN_HANDLER =
            ScreenHandlerRegistry.registerSimple(
                    new Identifier(MOD_ID, "upgrade"),
                    UpgradeScreenHandler::new
            );

    public static final Block UPGRADE_STATION = Registry.register(
            Registries.BLOCK,
            new Identifier(MOD_ID, "upgrade_station"),
            new UpgradeStationBlock(
                    AbstractBlock.Settings.copy(Blocks.ANVIL).strength(3.5f)
            )
    );

    public static final Item UPGRADE_STATION_ITEM = Registry.register(
            Registries.ITEM,
            new Identifier(MOD_ID, "upgrade_station"),
            new BlockItem(UPGRADE_STATION, new Item.Settings())
    );

    public static final Item UPGRADE_TOKEN = Registry.register(
            Registries.ITEM,
            new Identifier(MOD_ID, "upgrade_token"),
            new UpgradeTokenItem(new Item.Settings().maxCount(1))
    );

    @Override
    public void onInitialize() {
        // Регистрация выполняется при инициализации статических полей.
    }
}
