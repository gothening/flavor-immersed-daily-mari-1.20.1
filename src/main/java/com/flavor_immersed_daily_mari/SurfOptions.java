package com.flavor_immersed_daily_mari;

import net.minecraftforge.common.ForgeConfigSpec;

final class SurfOptions {
    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();
    static final ForgeConfigSpec.BooleanValue ON = B.comment("Render waves locally.").define("waves", true);
    static final ForgeConfigSpec.BooleanValue TIDES = B.comment("Show large tides.").define("largeTides", true);
    static final ForgeConfigSpec.BooleanValue LITE = B.comment("Use simplified waves.").define("simpleWaves", false);
    static final ForgeConfigSpec.IntValue RANGE = B.comment("Wave rendering range in blocks.").defineInRange("waveDistance", 32, 8, 80);
    static final ForgeConfigSpec.IntValue LIMIT = B.comment("Particle budget per tick.").defineInRange("particlesPerTick", 32, 0, 128);
    static final ForgeConfigSpec.IntValue DURATION = B.comment("Tide duration in ticks.").defineInRange("tideTicks", 600, 60, 3000);
    static final ForgeConfigSpec.DoubleValue DENSITY = B.comment("Wave density multiplier.").defineInRange("waveDensity", 1.0, 0, 2);
    static final ForgeConfigSpec SPEC = B.build();
    static java.util.function.BooleanSupplier bubble = () -> false;
}
