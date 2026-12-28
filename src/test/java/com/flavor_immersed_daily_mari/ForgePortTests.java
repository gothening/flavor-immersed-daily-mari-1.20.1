package com.flavor_immersed_daily_mari;

import com.google.gson.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

@GameTestHolder("mari_port")
@PrefixGameTestTemplate(false)
public class ForgePortTests {
    @GameTest(template="shore")
    @SuppressWarnings("unchecked")
    public static void verifyPort(GameTestHelper test) throws Exception {
        var level = test.getLevel();
        var server = level.getServer();
        var errors = new ArrayList<String>();
        var ids = new JsonObject();
        for (var registry : List.of(BuiltInRegistries.ITEM, BuiltInRegistries.BLOCK, BuiltInRegistries.ENTITY_TYPE,
                BuiltInRegistries.BLOCK_ENTITY_TYPE, BuiltInRegistries.CREATIVE_MODE_TAB, BuiltInRegistries.RECIPE_TYPE,
                BuiltInRegistries.RECIPE_SERIALIZER, BuiltInRegistries.SOUND_EVENT, BuiltInRegistries.PARTICLE_TYPE)) {
            var list = new JsonArray();
            for (var id : registry.keySet().stream().filter(x -> x.getNamespace().equals(Mari.ID)).sorted().toList())
                list.add(id.toString());
            ids.add(registry.key().location().getPath(), list);
        }
        var data = JsonParser.parseReader(new InputStreamReader(ForgePortTests.class.getResourceAsStream("/port_ids.json"))).getAsJsonObject();
        var factory = Class.forName("com.fidtest.recipe.CookingRecipeInput").getConstructor(List.class);
        var pos = test.absolutePos(new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        for (var group : data.entrySet()) for (var value : group.getValue().getAsJsonArray()) {
            var id = ResourceLocation.parse(value.getAsString());
            try {
                switch (group.getKey()) {
                    case "recipes" -> {
                        if (id.equals(Mari.id("coastal_guide")) && !ForagingBook.enabled()) {
                            test.assertTrue(server.getRecipeManager().byKey(id).isEmpty(), "Book must require Patchouli");
                            continue;
                        }
                        var recipe = (Recipe<Container>)server.getRecipeManager().byKey(id).orElseThrow();
                        var stacks = new ArrayList<ItemStack>();
                        for (var ing : recipe.getIngredients()) {
                            if (!ing.isEmpty() && ing.getItems().length == 0) throw new AssertionError("empty ingredient");
                            stacks.add(ing.isEmpty() ? ItemStack.EMPTY : ing.getItems()[0].copy());
                        }
                        var file = "/data/" + id.getNamespace() + "/recipes/" + id.getPath() + ".json";
                        try (var reader = new InputStreamReader(ForgePortTests.class.getResourceAsStream(file))) {
                            var json = JsonParser.parseReader(reader).getAsJsonObject();
                            var type = json.get("type").getAsString();
                            var result = json.get("result");
                            var item = result.isJsonObject() ? result.getAsJsonObject().get("item").getAsString() : result.getAsString();
                            var count = result.isJsonObject() && result.getAsJsonObject().has("count") ? result.getAsJsonObject().get("count").getAsInt() : 1;
                            var expected = recipe.getResultItem(level.registryAccess());
                            if (expected.isEmpty() || !BuiltInRegistries.ITEM.getKey(expected.getItem()).toString().equals(item) || expected.getCount()!=count)
                                throw new AssertionError("result " + expected);
                            if (type.equals("minecraft:crafting_shaped")) {
                                var shaped = (net.minecraft.world.item.crafting.ShapedRecipe)(Recipe<?>)recipe;
                                var grid = new ArrayList<ItemStack>();
                                for (int i=0; i<9; i++)
                                    grid.add(i%3 < shaped.getWidth() && i/3 < shaped.getHeight()
                                        ? stacks.get(i/3*shaped.getWidth()+i%3) : ItemStack.EMPTY);
                                var craft = CoastalCuisineGameTests.craftingInput(grid);
                                test.assertTrue(recipe.matches(craft,level) && ItemStack.matches(recipe.assemble(craft,level.registryAccess()),expected), "Shaped crafting");
                                continue;
                            }
                            if (type.endsWith(":fridge_freezing")) {
                                var ingredient = (net.minecraft.world.item.crafting.Ingredient)recipe.getClass().getMethod("getIngredient").invoke(recipe);
                                stacks.add(ingredient.getItems()[0].copy());
                                test.assertTrue((Integer)recipe.getClass().getMethod("getCookingTime").invoke(recipe)==json.get("cookingTime").getAsInt(), "Fridge time");
                            }
                            boolean cooking = type.equals("fidworkblock:cooking");
                            Container input = cooking ? (Container)factory.newInstance(stacks) :
                                type.equals("minecraft:crafting_shapeless") ? CoastalCuisineGameTests.craftingInput(stacks) : new SimpleContainer(stacks.get(0));
                            if (!recipe.matches(input, level) || !ItemStack.matches(recipe.assemble(input, level.registryAccess()), expected))
                                throw new AssertionError("matching or assembly");
                            if (cooking) {
                                int time = (Integer)recipe.getClass().getMethod("getCookingTime").invoke(recipe);
                                if (time != json.get("cookingTime").getAsInt()) throw new AssertionError("time");
                                CoastalCuisineGameTests.verifyAppliance(test, pos, json.get("appliance").getAsString(), stacks, expected, time);
                            }
                        }
                    }
                    case "advancements" -> { if (server.getAdvancements().getAdvancement(id)==null) errors.add("adv "+id); }
                    case "loot_tables" -> { if (!server.getLootData().getKeys(net.minecraft.world.level.storage.loot.LootDataType.TABLE).contains(id)) errors.add("loot "+id); }
                    case "coastal_species" -> { if (Mari.SPECIES.snapshot().byType().values().stream().noneMatch(e->e.id().equals(id))) errors.add("species "+id); }
                    default -> {
                        var registry = switch(group.getKey()) {
                            case "tags/items" -> Registries.ITEM;
                            case "tags/blocks" -> Registries.BLOCK;
                            case "tags/entity_types" -> Registries.ENTITY_TYPE;
                            case "tags/worldgen/biome" -> Registries.BIOME;
                            default -> throw new AssertionError(group.getKey());
                        };
                        if (level.registryAccess().registryOrThrow((net.minecraft.resources.ResourceKey)registry).getTag(TagKey.create((net.minecraft.resources.ResourceKey)registry,id)).isEmpty())
                            errors.add("tag "+id);
                    }
                }
            } catch (Throwable e) { errors.add(id+" "+e+" "+e.getCause()); }
        }
        ids.add("errors", new Gson().toJsonTree(errors));
        Files.writeString(Path.of("port_results.json"), new GsonBuilder().setPrettyPrinting().create().toJson(ids));
        test.assertTrue(errors.isEmpty(), errors.toString());
        test.succeed();
    }

    @GameTest(template="shore", batch="forge_legacyNbtRoundTrip")
    public static void portlegacyNbtRoundTrip(GameTestHelper test) throws Exception {
        MariMigrationGameTests.legacyNbtRoundTrip(test);
    }

    @GameTest(template="shore", batch="forge_everyEggSpawnsItsRealEntity")
    public static void porteveryEggSpawnsItsRealEntity(GameTestHelper test) throws Exception {
        MariContentGameTests.everyEggSpawnsItsRealEntity(test);
    }

    @GameTest(template="shore", batch="forge_allSpecimensPlaceSaveRecover")
    public static void portallSpecimensPlaceSaveRecover(GameTestHelper test) throws Exception {
        MariContentGameTests.allSpecimensPlaceSaveRecover(test);
    }

    @GameTest(template="shore", batch="forge_componentsConsumptionAndToxicSeparation")
    public static void portcomponentsConsumptionAndToxicSeparation(GameTestHelper test) throws Exception {
        MariContentGameTests.componentsConsumptionAndToxicSeparation(test);
    }

    @GameTest(template="shore", batch="forge_placedFoodConsumptionAndRecovery")
    public static void portplacedFoodConsumptionAndRecovery(GameTestHelper test) throws Exception {
        MariContentGameTests.placedFoodConsumptionAndRecovery(test);
    }

    @GameTest(template="shore", batch="forge_sixFoodsStayEdibleWithoutPlacement")
    public static void portsixFoodsStayEdibleWithoutPlacement(GameTestHelper test) throws Exception {
        MariContentGameTests.sixFoodsStayEdibleWithoutPlacement(test);
    }

    @GameTest(template="shore", batch="forge_prepareEveryDish")
    public static void portprepareEveryDish(GameTestHelper test) throws Exception {
        CoastalCuisineGameTests.prepareEveryDish(test);
    }

    @GameTest(template="shore", batch="forge_allNewDishesUseRealCooking")
    public static void portallNewDishesUseRealCooking(GameTestHelper test) throws Exception {
        MariContentGameTests.allNewDishesUseRealCooking(test);
    }

    @GameTest(template="shore", batch="port_registry")
    public static void portRegistry(GameTestHelper test) throws Exception {
        MariMigrationGameTests.guideAndRegistryCoverage(test);
    }

    @GameTest(template="shore", batch="port_aquatic")
    public static void portAquatic(GameTestHelper test) throws Exception {
        FidaAquaticGameTests.upstreamAquaticRosterHasRealNativePaths(test);
    }
}
