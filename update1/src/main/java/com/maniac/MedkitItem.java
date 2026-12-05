package com.maniac;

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

/** Аптечка: утримуй ПКМ 3 секунди, щоб відновити 1/3 здоров'я. Одноразова. */
public class MedkitItem extends Item {
    public MedkitItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient && user instanceof ServerPlayerEntity sp) {
            if (!ManiacGame.isSurvivor(sp)) {
                sp.sendMessage(Text.literal("§7Аптечка діє лише на виживших у раунді."), true);
                return TypedActionResult.fail(stack);
            }
            if (sp.getHealth() >= sp.getMaxHealth() - 0.01f) {
                sp.sendMessage(Text.literal("§7Здоров'я вже повне."), true);
                return TypedActionResult.fail(stack);
            }
        }
        return ItemUsage.consumeHeldItem(world, user, hand);
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return 60; // 3 секунди
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.BOW;
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!world.isClient && user instanceof ServerPlayerEntity sp && ManiacGame.isSurvivor(sp)) {
            ManiacGame.heal(sp);
            sp.sendMessage(Text.literal("§aТи підлікувався."), true);
        }
        if (!(user instanceof PlayerEntity p && p.isCreative())) {
            stack.decrement(1);
        }
        return stack;
    }
}
