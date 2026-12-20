
package com.example.ultimateupgrader;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screenhandler.v1.ScreenRegistry;

public class UltimateUpgraderClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ScreenRegistry.register(
                UltimateUpgrader.UPGRADE_SCREEN_HANDLER,
                UpgradeScreen::new
        );
    }
}
