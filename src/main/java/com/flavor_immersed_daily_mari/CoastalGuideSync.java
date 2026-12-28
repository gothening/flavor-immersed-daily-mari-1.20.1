package com.flavor_immersed_daily_mari;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.HashMap;
import java.util.List;

record CoastalGuideSync(List<String> rows) {
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Mari.id("item_guide"), () -> "1", "1"::equals, "1"::equals);

    static void register() {
        CHANNEL.messageBuilder(CoastalGuideSync.class, 0, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((packet, buf) -> buf.writeCollection(packet.rows(), (out, row) -> out.writeUtf(row)))
            .decoder(buf -> new CoastalGuideSync(buf.readList(in -> in.readUtf())))
            .consumerMainThread((payload, context) -> {
            var loaded = new HashMap<ResourceLocation, JsonObject>();
            for (String text : payload.rows()) {
                var row = JsonParser.parseString(text).getAsJsonObject();
                var id = ResourceLocation.tryParse(row.get("item").getAsString());
                if (id != null) loaded.put(id, row);
            }
            CoastalGuide.clientRows = java.util.Map.copyOf(loaded);
        }).add();
    }
}
