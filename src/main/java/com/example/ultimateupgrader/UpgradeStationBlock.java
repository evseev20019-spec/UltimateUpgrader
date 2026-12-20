package com.example.ultimateupgrader;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class UpgradeStationBlock extends Block {
    public UpgradeStationBlock(Settings settings) { super(settings); }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos,
                              PlayerEntity player, Hand hand,
                              net.minecraft.util.hit.BlockHitResult hit) {
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;

        ItemStack held = player.getStackInHand(hand);
        Upgrade upgrade = getUpgrade(held);
        if (upgrade == null) {
            player.sendMessage(net.minecraft.text.Text.literal("§eПоложи в руку деревянный, каменный, железный или алмазный инструмент/меч."), true);
            return ActionResult.CONSUME;
        }
        if (!hasIngredients(player, upgrade)) {
            player.sendMessage(net.minecraft.text.Text.literal("§cНе хватает материалов: " + upgrade.description), true);
            return ActionResult.CONSUME;
        }

        removeIngredients(player, upgrade);
        ItemStack result = new ItemStack(upgrade.result);
        if (held.hasNbt()) result.setNbt(held.getNbt().copy());
        result.setDamage(Math.min(result.getMaxDamage() - 1, held.getDamage()));
        player.setStackInHand(hand, result);
        player.sendMessage(net.minecraft.text.Text.literal("§aУлучшение успешно! §f" + result.getName().getString()), true);
        return ActionResult.CONSUME;
    }

    private Upgrade getUpgrade(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Identifier id = Registries.ITEM.getId(stack.getItem());
        if (!"minecraft".equals(id.getNamespace())) return null;
        String path = id.getPath();
        String[] prefixes = {"wooden_", "stone_", "iron_", "diamond_"};
        String[] next = {"stone_", "iron_", "diamond_", "netherite_"};
        for (int i = 0; i < prefixes.length; i++) {
            if (!path.startsWith(prefixes[i])) continue;
            String suffix = path.substring(prefixes[i].length());
            if (!isSupported(suffix)) return null;
            Item result = Registries.ITEM.get(new Identifier("minecraft", next[i] + suffix));
            if (result == Items.AIR) return null;
            Item ingredient = switch (i) {
                case 0 -> Items.COBBLESTONE;
                case 1 -> Items.IRON_INGOT;
                case 2 -> Items.DIAMOND;
                default -> Items.NETHERITE_INGOT;
            };
            int count = i == 3 ? 1 : 3;
            return new Upgrade(result, ingredient, count, count + " × " + ingredient.getName().getString());
        }
        return null;
    }

    private boolean isSupported(String suffix) {
        return suffix.equals("sword") || suffix.equals("pickaxe") || suffix.equals("axe")
                || suffix.equals("shovel") || suffix.equals("hoe");
    }

    private boolean hasIngredients(PlayerEntity player, Upgrade upgrade) {
        int found = 0;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (stack.isOf(upgrade.ingredient)) found += stack.getCount();
        }
        return found >= upgrade.count;
    }

    private void removeIngredients(PlayerEntity player, Upgrade upgrade) {
        int remaining = upgrade.count;
        for (int i = 0; i < player.getInventory().size() && remaining > 0; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (!stack.isOf(upgrade.ingredient)) continue;
            int taken = Math.min(remaining, stack.getCount());
            stack.decrement(taken);
            remaining -= taken;
        }
    }

    private record Upgrade(Item result, Item ingredient, int count, String description) {}
}
