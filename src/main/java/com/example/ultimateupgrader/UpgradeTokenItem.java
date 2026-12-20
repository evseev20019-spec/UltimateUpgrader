
package com.example.ultimateupgrader;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public class UpgradeTokenItem extends Item {

    public UpgradeTokenItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(
            World world,
            PlayerEntity user,
            Hand hand
    ) {
        ItemStack stack = user.getStackInHand(hand);

        if (!world.isClient) {
            user.openHandledScreen(
                    new SimpleNamedScreenHandlerFactory(
                            (syncId, inventory, player) ->
                                    new UpgradeScreenHandler(syncId, inventory),
                            Text.translatable("screen.ultimate_upgrader.title")
                    )
            );
        }

        return TypedActionResult.success(stack, world.isClient);
    }
}
