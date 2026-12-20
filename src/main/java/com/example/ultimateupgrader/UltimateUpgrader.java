
package com.example.ultimateupgrader;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.screenhandler.v1.ScreenHandlerRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Identifier;

public class UltimateUpgrader implements ModInitializer {
    public static final String MOD_ID = "ultimate_upgrader";

    public static final ScreenHandlerType<UpgradeScreenHandler> UPGRADE_SCREEN_HANDLER =
            ScreenHandlerRegistry.registerSimple(
                    new Identifier(MOD_ID, "skin_upgrader"),
                    UpgradeScreenHandler::new
            );

    public static final Item UPGRADE_TOKEN =
            new UpgradeTokenItem(new FabricItemSettings().maxCount(1));

    @Override
    public void onInitialize() {
        Registry.register(
                Registries.ITEM,
                new Identifier(MOD_ID, "upgrade_token"),
                UPGRADE_TOKEN
        );

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS)
                .register(entries -> entries.add(UPGRADE_TOKEN));
    }
}
