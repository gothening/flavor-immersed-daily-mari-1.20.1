package com.flavor_immersed_daily_mari.mixin;

import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Creative tabs use a vanilla registry without ForgeRegistry.addAlias.
@Mixin(MappedRegistry.class)
abstract class TabAliasMixin {
    @ModifyVariable(method = {"get(Lnet/minecraft/resources/ResourceLocation;)Ljava/lang/Object;",
            "containsKey(Lnet/minecraft/resources/ResourceLocation;)Z"}, at = @At("HEAD"), argsOnly = true)
    private ResourceLocation mari$legacyTab(ResourceLocation id) {
        if (id != null && id.getNamespace().equals("fid_coastal_life") && id.getPath().equals("main")
                && (Object)this == BuiltInRegistries.CREATIVE_MODE_TAB)
            return ResourceLocation.parse("flavor_immersed_daily_mari:main");
        return id;
    }
}
