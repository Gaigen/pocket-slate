package com.retroconsolemedia.weather;

import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.ServerPhonePackets;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;

public final class PhoneWeather {
    private PhoneWeather() {}

    public static void tick(MinecraftServer server, ServerPhonePackets packets) {
        if (server.getTickCount() % 20 != 0) return;
        var data = server.getWorldData().overworldData();
        var ticks = server.tickRateManager();
        boolean cycling = server.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE);
        for (var player : server.getPlayerList().getPlayers()) {
            if (!packets.canSend(player, Cycle.TYPE)) continue;
            if (!(player.getMainHandItem().getItem() instanceof PhoneItem)
                    && !(player.getOffhandItem().getItem() instanceof PhoneItem)) continue;

            packets.send(player, new Cycle(player.level().dimension().location(),
                    data.getClearWeatherTime(), data.getRainTime(), data.getThunderTime(),
                    data.isRaining(), data.isThundering(), cycling, ticks.isFrozen(), ticks.tickrate()));
        }
    }

    public record Cycle(ResourceLocation dimension, int clearTicks, int rainTicks, int thunderTicks,
                        boolean raining, boolean thundering, boolean cycling, boolean frozen,
                        float tickRate) implements CustomPacketPayload {
        public static final Type<Cycle> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, "weather_cycle"));
        public static final StreamCodec<FriendlyByteBuf, Cycle> CODEC = StreamCodec.ofMember(Cycle::write, Cycle::new);

        private Cycle(FriendlyByteBuf buffer) {
            this(buffer.readResourceLocation(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readFloat());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeResourceLocation(dimension);
            buffer.writeVarInt(clearTicks);
            buffer.writeVarInt(rainTicks);
            buffer.writeVarInt(thunderTicks);
            buffer.writeBoolean(raining);
            buffer.writeBoolean(thundering);
            buffer.writeBoolean(cycling);
            buffer.writeBoolean(frozen);
            buffer.writeFloat(tickRate);
        }

        @Override
        public Type<Cycle> type() {
            return TYPE;
        }
    }
}
