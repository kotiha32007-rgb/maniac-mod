package com.maniac;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

/**
 * Ножиці: якщо тебе схопила петля-мотузка, утримуй ПКМ 4 секунди, щоб зрізати її самому.
 * Інакше ПКМ перерізає розтяжку (бляшанки чи електричну) поруч. Кожна дія -1 міцності.
 */
public class ScissorsItem extends Item {
    public ScissorsItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!(user instanceof ServerPlayerEntity sp)) {
            // клієнт: не знає, чи висиш, тож починаємо використання, а сервер вирішить
            return ItemUsage.consumeHeldItem(world, user, hand);
        }
        if (!ManiacGame.isRunning() || !ManiacGame.isSurvivor(sp) && !TrapManager.isRoped(sp)) {
            sp.sendMessage(Text.literal("§7Ножиці працюють лише у виживших у раунді."), true);
            return TypedActionResult.fail(stack);
        }
        if (TrapManager.isRoped(sp)) {
            return ItemUsage.consumeHeldItem(world, user, hand); // 4 с, зрізаємо себе
        }
        if (TrapManager.scissorsElectric(sp)) {
            stack.damage(1, user, ManiacGame.slotFor(hand));
            return TypedActionResult.success(stack);
        }
        sp.sendMessage(Text.literal("§7Поруч немає розтяжки, і ти не висиш у мотузці."), true);
        return TypedActionResult.fail(stack);
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return 80; // 4 секунди
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.BOW;
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!world.isClient && user instanceof ServerPlayerEntity sp && TrapManager.isRoped(sp)) {
            TrapManager.cutSelf(sp);
            stack.damage(1, user, EquipmentSlot.MAINHAND);
        }
        return stack;
    }
}
