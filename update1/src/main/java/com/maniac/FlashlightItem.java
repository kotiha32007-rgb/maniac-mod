package com.maniac;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Ліхтарик (3 використання): ПКМ осліплює маньяка на 3 с, якщо він у полі зору до 10 блоків. */
public class FlashlightItem extends Item {
    private static final double RANGE = 10.0;
    private static final int BLIND_TICKS = 60;      // 3 секунди
    private static final int COOLDOWN_TICKS = 600;  // 30 секунд

    public FlashlightItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient || !(user instanceof ServerPlayerEntity sp)) {
            return TypedActionResult.success(stack);
        }
        if (!ManiacGame.isSurvivor(sp)) {
            sp.sendMessage(Text.literal("§7Ліхтарик працює лише для виживших у раунді."), true);
            return TypedActionResult.fail(stack);
        }
        ServerPlayerEntity maniac = ManiacGame.getManiac(sp.getServer());
        if (maniac != null && sp.distanceTo(maniac) <= RANGE && sp.canSee(maniac)) {
            Vec3d look = sp.getRotationVec(1.0f);
            Vec3d toManiac = maniac.getEyePos().subtract(sp.getEyePos()).normalize();
            if (look.dotProduct(toManiac) > 0.9) {
                maniac.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, BLIND_TICKS, 0, false, false));
                world.playSound(null, sp.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0f, 1.5f);
                sp.getItemCooldownManager().set(this, COOLDOWN_TICKS);
                stack.damage(1, sp, ManiacGame.slotFor(hand));
                sp.sendMessage(Text.literal("§eМаньяка осліплено!"), true);
                return TypedActionResult.success(stack);
            }
        }
        sp.sendMessage(Text.literal("§7Ліхтарик нікого не освітив."), true);
        return TypedActionResult.fail(stack);
    }
}
