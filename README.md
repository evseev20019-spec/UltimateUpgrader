# Ultimate Upgrader

A Fabric mod for **Minecraft Java 1.20.1** (Java 17).

## Features
- Adds the **Upgrade Station** block, shown in the Functional Blocks creative tab.
- Right-click the station while holding a vanilla sword, pickaxe, axe, shovel or hoe.
- Upgrades through: wood → stone → iron → diamond → netherite.
- Costs per upgrade: 3 cobblestone, 3 iron ingots, 3 diamonds, then 1 netherite ingot.
- Keeps the item's custom NBT data (including enchantments and custom name) and carries its current damage value over where possible.
- Includes block/item models, Russian and English names, and a block loot table.

## Build
1. Install JDK 17.
2. Install Gradle 8.x or generate a Gradle wrapper for your environment.
3. Run `gradle build` in this folder.
4. Copy `build/libs/ultimate-upgrader-1.0.0.jar` into your Minecraft `mods` folder.
5. Install Fabric Loader for Minecraft 1.20.1 and Fabric API.

You can also obtain the block with `/give @p ultimate_upgrader:upgrade_station`.

## Build automatically on GitHub
1. Create a GitHub repository and upload the contents of this project folder.
2. Open the repository's **Actions** tab.
3. The **Build mod** workflow runs on every push. You can also start it with **Run workflow**.
4. When it finishes successfully, open the workflow run and download the `UltimateUpgrader-1.0.0` artifact.
5. The downloaded ZIP contains the mod JAR. Put that JAR in your Minecraft `mods` folder.
