package com.flavor_immersed_daily_mari;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class SpawnClamBalance implements BiomeModifier {
    private static final ResourceLocation CLAM = ResourceLocation.fromNamespaceAndPath("spawn", "clam");
    private static final Codec<SpawnClamBalance> CODEC = Codec.unit(new SpawnClamBalance());

    static void register(IEventBus bus) {
        var serializers = DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, Mari.ID);
        serializers.register("spawn_clam_balance", () -> CODEC);
        serializers.register(bus);
    }

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.AFTER_EVERYTHING) return;
        var clam = BuiltInRegistries.ENTITY_TYPE.getOptional(CLAM).orElse(null);
        if (clam == null) return;
        var entries = builder.getMobSpawnSettings().getSpawner(clam.getCategory());
        if (entries != null && entries.removeIf(entry -> entry.type == clam)) {
            entries.add(new SpawnerData(clam, 25, 2, 6));
        }
    }

    @Override
    public Codec<? extends BiomeModifier> codec() {
        return CODEC;
    }
}
