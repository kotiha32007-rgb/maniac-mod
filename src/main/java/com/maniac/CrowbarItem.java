package com.maniac;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Лом: ламає забиті дошки (ПКМ) і застанює маньяка (удар). */
public class CrowbarItem extends Item {
    private static final int STUN_COOLDOWN_TICKS = 20 * 30; // 30 секунд

    public CrowbarItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        World world = ctx.getWorld();
        BlockPos pos = ctx.getBlockPos();
        if (world.getBlockState(pos).isOf(ModBlocks.BOARDS)) {
            if (!world.isClient) {
                world.breakBlock(pos, false, ctx.getPlayer());
                world.playSound(null, pos, SoundEvents.BLOCK_WOOD_BREAK, SoundCategory.BLOCKS, 1.0f, 0.8f);
            }
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

    @Override
    public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.getWorld().isClient
                && attacker instanceof PlayerEntity player
                && target instanceof ServerPlayerEntity victim
                && ManiacGame.isManiac(victim)) {
            ManiacGame.stun(victim);
            player.getItemCooldownManager().set(this, STUN_COOLDOWN_TICKS);
        }
        return true;
    }
}
