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
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Лом (3 використання): ламає забиті дошки (ПКМ) і оглушує маньяка (удар). */
public class CrowbarItem extends Item {
    private static final int STUN_COOLDOWN_TICKS = 20 * 10; // 10 секунд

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
                PlayerEntity player = ctx.getPlayer();
                if (player != null) {
                    ctx.getStack().damage(1, player, ManiacGame.slotFor(ctx.getHand()));
                }
            }
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

    /** ПКМ у повітря або по землі: зняти капкан поблизу. */
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient && user instanceof ServerPlayerEntity sp && TrapManager.crowbarUse(sp)) {
            stack.damage(1, user, ManiacGame.slotFor(hand));
            return TypedActionResult.success(stack);
        }
        return TypedActionResult.pass(stack);
    }

    @Override
    public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.getWorld().isClient
                && attacker instanceof PlayerEntity player
                && target instanceof ServerPlayerEntity victim
                && ManiacGame.isManiac(victim)
                && !ManiacGame.isStunned()) {
            ManiacGame.stun(victim);
            player.getItemCooldownManager().set(this, STUN_COOLDOWN_TICKS);
            stack.damage(1, attacker, net.minecraft.entity.EquipmentSlot.MAINHAND);
        }
        return true;
    }
}
