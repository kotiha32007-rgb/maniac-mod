package com.maniac;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** Адреналін: ПКМ миттєво, швидкість ×2 на 8 секунд, стаміна не витрачається. Одноразовий. */
public class AdrenalineItem extends Item {
    public AdrenalineItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient || !(user instanceof ServerPlayerEntity sp)) {
            return TypedActionResult.success(stack);
        }
        if (!ManiacGame.isSurvivor(sp)) {
            sp.sendMessage(Text.literal("§7Адреналін діє лише на виживших у раунді."), true);
            return TypedActionResult.fail(stack);
        }
        ManiacGame.useAdrenaline(sp);
        if (!sp.isCreative()) {
            stack.decrement(1);
        }
        return TypedActionResult.success(stack);
    }
}
