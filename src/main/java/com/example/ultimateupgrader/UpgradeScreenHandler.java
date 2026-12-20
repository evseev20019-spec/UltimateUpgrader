        upgradeInventory.markDirty();
        sendContentUpdates();
    }

    private static int getTier(ItemStack stack) {
        String name = Registries.ITEM.getId(stack.getItem()).getPath();
        for (int i = 0; i < TIERS.length; i++) if (name.startsWith(TIERS[i] + "_")) return i;
        return -1;
    }

    private static String getBaseName(ItemStack stack) {
        String name = Registries.ITEM.getId(stack.getItem()).getPath();
        for (String tier : TIERS) if (name.startsWith(tier + "_")) return name.substring(tier.length() + 1);
        return name;
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        if (index < 0 || index >= slots.size() || index == 1) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasStack()) return ItemStack.EMPTY;
        ItemStack stack = slot.getStack();
        ItemStack copy = stack.copy();
        if (index < 2) {
            if (!insertItem(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!insertItem(stack, 0, 2, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY); else slot.markDirty();
        if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTakeItem(player, stack);
        return copy;
    }

    @Override
    public boolean canUse(PlayerEntity player) { return true; }

    @Override
    public void onClosed(PlayerEntity player) {
        super.onClosed(player);
        if (!player.getWorld().isClient) {
            ItemStack source = upgradeInventory.removeStack(0);
            if (!source.isEmpty()) player.getInventory().offerOrDrop(source);
            upgradeInventory.removeStack(1);
        }
    }
}
