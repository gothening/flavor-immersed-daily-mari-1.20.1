package com.flavor_immersed_daily_mari;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;

final class FrozenTilapia extends SwordItem {
    FrozenTilapia() {
        super(Tiers.IRON, 17, -2.4F, new Item.Properties());
    }

    @Override public boolean isDamageable(ItemStack stack) { return false; }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide) {
            BuiltInRegistries.MOB_EFFECT.getOptional(ResourceLocation.parse("primogemcraft:persistent_freeze"))
                    .ifPresent(effect -> target.addEffect(new MobEffectInstance(effect, 40, 0)));
        }
        return super.hurtEnemy(stack, target, attacker);
    }
}
