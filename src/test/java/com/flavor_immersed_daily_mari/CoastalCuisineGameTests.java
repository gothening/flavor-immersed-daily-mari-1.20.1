package com.flavor_immersed_daily_mari;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemStackHandler;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder(Mari.ID)
@PrefixGameTestTemplate(false)
public final class CoastalCuisineGameTests {
    @GameTest(template = "shore", batch = "cuisine")
    @SuppressWarnings("unchecked")
    public static void prepareEveryDish(GameTestHelper test) throws Exception {
        var level = test.getLevel();
        var cookware = test.absolutePos(new BlockPos(2, 2, 2));
        var placement = test.absolutePos(new BlockPos(4, 2, 2));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "CoastalCook"));
        if (player.connection.connection.channel() == null) new EmbeddedChannel(player.connection.connection);
        player.moveTo(placement.getX() + 2.5, placement.getY(), placement.getZ() + 0.5, 0, 0);
        level.setBlockAndUpdate(placement.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(cookware.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        var inputFactory = Class.forName("com.fidtest.recipe.CookingRecipeInput").getConstructor(List.class);
        try (var reader = new InputStreamReader(
                CoastalCuisineGameTests.class.getResourceAsStream("/coastal_cuisine_recipes.json"), StandardCharsets.UTF_8)) {
            var tests = JsonParser.parseReader(reader).getAsJsonArray();
            test.assertTrue(tests.size() == 48, "Expected 44 dishes and four component recipes");
            for (var element : tests) {
                var record = element.getAsJsonObject();
                var recipeId = new ResourceLocation(record.get("id").getAsString());
                var outputId = new ResourceLocation(record.get("item").getAsString());
                var recipe = (Recipe<net.minecraft.world.Container>) level.getRecipeManager().byKey(recipeId).orElseThrow();
                String serializer = record.get("type").getAsString();
                String type = serializer.equals("minecraft:crafting_shapeless") ? "minecraft:crafting" : serializer;
                String station = record.get("station").getAsString();
                test.assertTrue(type.equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()).toString()),
                        "Wrong recipe type for " + recipeId);
                var stacks = new ArrayList<ItemStack>();
                for (var ingredient : recipe.getIngredients()) {
                    test.assertTrue(ingredient.getItems().length > 0, "Empty ingredient for " + recipeId);
                    stacks.add(ingredient.getItems()[0].copy());
                }
                var input = switch (type) {
                    case "minecraft:crafting" -> craftingInput(stacks);
                    case "fidworkblock:cooking" -> (net.minecraft.world.Container) inputFactory.newInstance(stacks);
                    default -> new net.minecraft.world.SimpleContainer(stacks.get(0));
                };
                if (type.equals("fidworkblock:cooking")) {
                    test.assertTrue(station.equals(recipe.getClass().getMethod("getAppliance").invoke(recipe)),
                            "Wrong appliance for " + recipeId);
                }
                test.assertTrue(recipe.matches(input, level), "Recipe input does not match " + recipeId);
                var output = recipe.assemble(input, level.registryAccess());
                int count = record.get("count").getAsInt();
                test.assertTrue(output.is(BuiltInRegistries.ITEM.get(outputId)) && output.getCount() == count,
                        "Wrong assembled dish for " + recipeId);

                if (type.equals("fidworkblock:cooking") && outputId.getNamespace().equals(Mari.ID)) {
                    int duration = (Integer) recipe.getClass().getMethod("getCookingTime").invoke(recipe);
                    verifyAppliance(test, cookware, station, stacks, output, duration);
                }
                if (record.has("nutrition") && !record.get("nutrition").isJsonNull()) {
                    verifyServing(test, player, placement, output, record, outputId);
                }
            }
        }
        test.succeed();
    }

    static net.minecraft.world.inventory.CraftingContainer craftingInput(List<ItemStack> stacks) {
        var grid = new ArrayList<>(stacks);
        while (grid.size() < 9) grid.add(ItemStack.EMPTY);
        var inventory = new net.minecraft.world.inventory.TransientCraftingContainer(new net.minecraft.world.inventory.AbstractContainerMenu(null, 0) {
            public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int index) { return ItemStack.EMPTY; }
            public boolean stillValid(net.minecraft.world.entity.player.Player player) { return true; }
        }, 3, 3);
        for (int i=0; i<grid.size(); i++) inventory.setItem(i, grid.get(i));
        return inventory;
    }

    private static void verifyServing(GameTestHelper test, net.minecraft.server.level.ServerPlayer player,
                                      BlockPos pos, ItemStack cooked, JsonObject record, ResourceLocation id) {
        var level = test.getLevel();
        var food = cooked.getFoodProperties(null);
        int nutrition = record.get("nutrition").getAsInt();
        boolean bowl = record.get("bowl").getAsBoolean();
        boolean placeable = GeneratedContent.PLACED_FOODS.contains(id.getPath());
        test.assertTrue((cooked.getItem() instanceof BlockItem) == placeable && food != null && food.getNutrition() == nutrition,
                "Food component or placement classification failed for " + id);

        player.getFoodData().setFoodLevel(0);
        var remainder = cooked.copy().finishUsingItem(level, player);
        test.assertTrue(player.getFoodData().getFoodLevel() == nutrition && (bowl ? remainder.is(Items.BOWL) : remainder.isEmpty()),
                "Wrong eaten portion or container for " + id);

        test.assertTrue(BuiltInRegistries.BLOCK.containsKey(id) == placeable, "Dish block classification: " + id);
        player.setItemInHand(InteractionHand.MAIN_HAND, cooked.copy());
        var support = pos.below();
        var hit = new BlockHitResult(Vec3.atCenterOf(support).add(0, 0.5, 0), Direction.UP, support, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        boolean placed = cooked.getItem().useOn(context).consumesAction();
        test.assertTrue(placed == placeable && (placeable ? level.getBlockState(pos).is(BuiltInRegistries.BLOCK.get(id)) : level.getBlockState(pos).isAir()),
                "Food placement behavior failed: " + id);
        level.removeBlock(pos, false);
    }

    static void verifyAppliance(GameTestHelper test, BlockPos pos, String station,
                                        List<ItemStack> stacks, ItemStack expected, int duration) throws Exception {
        var level = test.getLevel();
        var block = BuiltInRegistries.BLOCK.get(new ResourceLocation("fidworkblock", station));
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        var appliance = level.getBlockEntity(pos);
        test.assertTrue(appliance != null, "Appliance is absent: " + station);
        var implementation = appliance.getClass();
        ItemStack cooked;
        switch (station) {
            case "wok" -> {
                var state = level.getBlockState(pos);
                var oiled = (BooleanProperty) state.getBlock().getStateDefinition().getProperty("oiled");
                level.setBlockAndUpdate(pos, state.setValue(oiled, true));
                var add = implementation.getMethod("addItem", ItemStack.class);
                for (var stack : stacks) {
                    test.assertTrue((Boolean) implementation.getMethod("canAddItem").invoke(appliance), "Wok full");
                    add.invoke(appliance, stack.copy());
                }
                implementation.getMethod("stirFry", Player.class).invoke(appliance, new Object[]{null});
                implementation.getMethod("finishCooking", Level.class, BlockPos.class).invoke(appliance, level, pos);
                var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos), drop -> true);
                test.assertTrue(drops.size() == 1, "Wok output for " + expected + ": "
                        + drops.stream().map(ItemEntity::getItem).toList());
                cooked = drops.get(0).getItem().copy();
                drops.get(0).discard();
            }
            case "steambox", "jar" -> {
                var inventory = (ItemStackHandler) implementation.getMethod("getInventory").invoke(appliance);
                for (int i = 0; i < stacks.size(); i++) inventory.setStackInSlot(i, stacks.get(i).copy());
                if (station.equals("steambox")) {
                    test.assertTrue((Boolean) implementation.getMethod("startProcessing").invoke(appliance),
                            "Steam box rejected " + expected);
                } else {
                    implementation.getMethod("seal").invoke(appliance);
                }
                var step = implementation.getMethod("serverTick", implementation);
                for (int i = 0; i <= duration; i++) step.invoke(null, appliance);
                cooked = (ItemStack) implementation.getMethod("collectOutput").invoke(appliance);
                if (cooked.isEmpty() && station.equals("jar")) {
                    cooked = (ItemStack) implementation.getMethod("getOutputItem").invoke(appliance);
                }
            }
            case "pot", "dryer", "pressurecooker" -> {
                var container = (WorldlyContainer) appliance;
                for (int i = 0; i < stacks.size(); i++) container.setItem(i, stacks.get(i).copy());
                boolean needsBowl = station.equals("pot") && BuiltInRegistries.ITEM.getKey(expected.getItem()).getNamespace().equals(Mari.ID) && expected.isEdible()
                        && MariDisplays.isBowl(BuiltInRegistries.ITEM.getKey(expected.getItem()).getPath());
                if (station.equals("dryer")) {
                    implementation.getMethod("setDryerMode", int.class).invoke(appliance, 1);
                }
                var abstractType = implementation.getSuperclass();
                var step = abstractType.getMethod("serverTick", Level.class, BlockPos.class, BlockState.class, abstractType);
                int output = container.getSlotsForFace(Direction.DOWN)[0];
                if (needsBowl) {
                    step.invoke(null, level, pos, level.getBlockState(pos), appliance);
                    test.assertTrue(container.getItem(output).isEmpty() && (Integer)implementation.getMethod("getCookingProgress").invoke(appliance)==0,
                            "Pot accepted a soup without a bowl");
                    container.setItem(6, new ItemStack(Items.BOWL));
                }
                for (int i=0; i<Math.max(1,duration); i++) {
                    test.assertTrue(container.getItem(output).isEmpty(), "Early output " + expected);
                    step.invoke(null, level, pos, level.getBlockState(pos), appliance);
                }
                cooked = container.removeItemNoUpdate(container.getSlotsForFace(Direction.DOWN)[0]).copy();
                for (int i = 0; i < stacks.size(); i++) {
                    test.assertTrue(container.getItem(i).isEmpty(), "Unused input or bowl for " + expected + " slot=" + i + " left=" + container.getItem(i) + " actual=" + cooked);
                }
                if (needsBowl) test.assertTrue(container.getItem(6).isEmpty(), "Pot did not consume the serving bowl");
            }
            default -> throw new IllegalArgumentException("No appliance verification for " + station);
        }
        test.assertTrue(ItemStack.isSameItemSameTags(cooked, expected) && cooked.getCount() == expected.getCount(),
                "Unexpected actual output from " + station + " for " + expected + ": " + cooked);
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }
}
