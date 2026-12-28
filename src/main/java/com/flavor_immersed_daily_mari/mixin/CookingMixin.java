package com.flavor_immersed_daily_mari.mixin;

import com.fidtest.block.entity.AbstractCookingBlockEntity;
import com.fidtest.recipe.CookingRecipe;
import com.flavor_immersed_daily_mari.Mari;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Set;

@Mixin(value = AbstractCookingBlockEntity.class, remap = false)
abstract class CookingMixin {
    @Shadow private int cookingTotalTime;
    @Shadow public abstract ItemStack getStackInSlot(int slot);
    @Unique private static final Set<String> mari$argoRecipes = Set.of(
            "boiled_prawn_pot",
            "boiled_prawn_pressurecooker",
            "braised_abalone",
            "clam_chive_dough_drop_soup",
            "oyster_sauce",
            "sea_urchin_luffa_soup",
            "sea_urchin_steamed_egg",
            "steamed_lobster_pot",
            "steamed_lobster_pressurecooker",
            "steamed_swimming_crab_pot",
            "steamed_swimming_crab_pressurecooker");

    // The Forge pot consumes slot 6 on completion but does not check it before starting.
    @Inject(method = "canCook", at = @At("RETURN"), cancellable = true)
    private void mari$requirements(CookingRecipe recipe, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue()) return;
        var id = ((Recipe<?>)recipe).getId();
        if (!id.getNamespace().equals(Mari.ID) && !(id.getNamespace().equals("flavor_immersed_daily_argo")
                && mari$argoRecipes.contains(id.getPath()))) return;
        if (recipe.getAppliance().equals("pot") && recipe.getContainer().isPresent()) {
            var required = recipe.getContainer().get();
            var supplied = getStackInSlot(6);
            if (!ItemStack.isSameItem(supplied, required) || supplied.getCount() < required.getCount()) {
                result.setReturnValue(false);
                return;
            }
        }
        // Forge otherwise starts the first batch with zero ticks and reuses the last duration.
        cookingTotalTime = recipe.getCookingTime();
    }
}
