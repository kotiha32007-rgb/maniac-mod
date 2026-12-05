package com.maniac;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** Енергетик: ПКМ миттєво, повністю відновлює стаміну. Одноразовий. */
public class EnergyDrinkItem extends Item {
    public EnergyDrinkItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient || !(user instanceof ServerPlayerEntity sp)) {
            return TypedActionResult.success(stack);
        }
        if (!ManiacGame.isSurvivor(sp)) {
            sp.sendMessage(Text.literal("§7Енергетик діє лише на виживших у раунді."), true);
            return TypedActionResult.fail(stack);
        }
        ManiacGame.refillStamina(sp);
        world.playSound(null, sp.getBlockPos(), SoundEvents.ENTITY_GENERIC_DRINK, SoundCategory.PLAYERS, 1.0f, 1.0f);
        sp.sendMessage(Text.literal("§aСтаміну відновлено!"), true);
        if (!sp.isCreative()) {
            stack.decrement(1);
        }
        return TypedActionResult.success(stack);
    }
}
