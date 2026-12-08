package com.retroconsolemedia.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/** Counts on-foot movement during the current world session without counting teleports or vehicles. */
final class PhoneActivity {
    private ClientLevel world;
    private Vec3 previous;
    private double walk;
    private double run;
    private double swim;

    void tick(Minecraft game) {
        var player = game.player;
        if (player == null || game.level != world) {
            world = game.level;
            previous = null;
            walk = run = swim = 0;
            return;
        }

        Vec3 position = player.position();
        Vec3 last = previous;
        previous = position;
        if (last == null || player.isPassenger() || player.isSpectator() || player.getAbilities().flying
                || player.isFallFlying()) return;
        double distance = player.isSwimming() ? position.distanceTo(last) : position.subtract(last).horizontalDistance();
        if (distance > 4 || distance < .001) return;
        if (player.isSwimming()) swim += distance;
        else if (player.isSprinting()) run += distance;
        else walk += distance;
    }

    Map<String, Long> distances() {
        return Map.of("walk", Math.round(walk), "run", Math.round(run), "swim", Math.round(swim));
    }
}
