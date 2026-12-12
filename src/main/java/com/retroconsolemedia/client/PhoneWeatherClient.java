package com.retroconsolemedia.client;

import com.retroconsolemedia.weather.PhoneWeather.Cycle;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.biome.Biome;

import java.util.Locale;

public final class PhoneWeatherClient {
    private static Cycle cycle;
    private static long receivedAt;

    private PhoneWeatherClient() {}

    public static void receive(Cycle payload) {
        cycle = payload;
        receivedAt = Util.getMillis();
    }

    public static void disconnect() {
        cycle = null;
    }

    static Report read(Minecraft game) {
        if (game.level == null || game.player == null) {
            return message(Condition.UNAVAILABLE, Component.empty(), "waiting");
        }

        var position = game.player.blockPosition();
        var biome = game.level.getBiome(position);
        Component location = biome.unwrapKey().map(key -> Component.translatableWithFallback(
                Util.makeDescriptionId("biome", key.identifier()), key.identifier().getPath().replace('_', ' ')))
                .orElse(Component.empty());
        if (!game.level.dimensionType().hasSkyLight()) {
            return message(Condition.NO_WEATHER, location, "dimension");
        }

        var precipitation = biome.value().getPrecipitationAt(position, game.level.getSeaLevel());
        if (precipitation == Biome.Precipitation.NONE) {
            return message(Condition.DRY, location, "dry");
        }

        var snapshot = cycle;
        boolean snow = precipitation == Biome.Precipitation.SNOW;
        if (snapshot == null || !snapshot.dimension().equals(game.level.dimension().identifier())
                || Util.getMillis() - receivedAt > 5000) {
            return message(condition(game.level.isRaining(), game.level.isThundering(), snow), location, "no_forecast");
        }

        var now = condition(snapshot.raining(), snapshot.thundering(), snow);
        if (!snapshot.cycling()) return message(now, location, "fixed");
        if (snapshot.frozen()) return message(now, location, "paused");
        if (snapshot.clearTicks() > 0) {
            return transition(Condition.CLEAR, location, text("clear_period_end"), snapshot.clearTicks(), snapshot.tickRate());
        }
        if (snapshot.rainTicks() <= 0 || !snow && snapshot.raining() && snapshot.thunderTicks() <= 0) {
            return message(now, location, "waiting");
        }

        int rainTicks = snapshot.rainTicks();
        int thunderTicks = snapshot.thunderTicks();
        if (snow) {
            return transition(now, location, label(snapshot.raining() ? Condition.CLEAR : Condition.SNOW),
                    rainTicks, snapshot.tickRate());
        }
        if (snapshot.raining()) {
            if (thunderTicks < rainTicks) {
                return transition(now, location, label(snapshot.thundering() ? Condition.RAIN : Condition.THUNDER),
                        thunderTicks, snapshot.tickRate());
            }
            return transition(now, location, label(Condition.CLEAR), rainTicks, snapshot.tickRate());
        }

        // If thunder changes before the onset of rain, a later thunder interval has yet to be picked.
        if (thunderTicks <= 0 || thunderTicks < rainTicks) {
            return transition(now, location, text("rain_onset"), rainTicks, snapshot.tickRate());
        }
        boolean stormAtOnset = snapshot.thundering() != (thunderTicks == rainTicks);
        return transition(now, location, label(stormAtOnset ? Condition.THUNDER : Condition.RAIN),
                rainTicks, snapshot.tickRate());
    }

    private static Condition condition(boolean raining, boolean thundering, boolean snow) {
        if (!raining) return Condition.CLEAR;
        if (snow) return Condition.SNOW;
        return thundering ? Condition.THUNDER : Condition.RAIN;
    }

    private static Report message(Condition condition, Component location, String key) {
        return new Report(condition, location, text(key), Component.empty());
    }

    private static Report transition(Condition condition, Component location, Component next, int ticks, float tickRate) {
        double seconds = ticks / (double) Math.max(1f, tickRate);
        Component remaining = seconds < 60 ? text("seconds", (int) Math.ceil(seconds))
                : text("minutes", (int) Math.ceil(seconds / 60));
        return new Report(condition, location, next, remaining);
    }

    private static Component label(Condition condition) {
        return text("condition." + condition.key());
    }

    private static Component text(String key, Object... args) {
        return PhoneAppScreen.text("weather." + key, args);
    }

    enum Condition {
        CLEAR, RAIN, SNOW, THUNDER, DRY, NO_WEATHER, UNAVAILABLE;

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    record Report(Condition condition, Component biome, Component next, Component remaining) {
        Component current() {
            return label(condition);
        }
    }
}
