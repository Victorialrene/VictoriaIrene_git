package com.heavyspear.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * A shield made from a heavy core and planks.  It keeps vanilla shield
 * blocking, but has more durability and a heavier slam when the holder lands.
 */
public class HeavyShieldItem extends ShieldItem {
    public HeavyShieldItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        // NeoForge's shield block check uses this item ability.  ShieldItem
        // usually gets it implicitly; declaring it explicitly keeps the
        // subclass working even if that implicit hook changes.
        return ability == ItemAbilities.SHIELD_BLOCK || super.canPerformAction(stack, ability);
    }
}
