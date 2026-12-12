package com.retroconsolemedia.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

record PhoneNavigation(float angle, Component label, Status status) {
    boolean hasBearing() {
        return status == Status.BEARING;
    }

    boolean arrived() {
        return status == Status.ARRIVED;
    }

    static PhoneNavigation toward(PhoneJournal.Waypoint point, Minecraft game, float partialTick) {
        if (game.player == null || game.level == null || !point.world().equals(PhoneJournal.world(game))) {
            return new PhoneNavigation(0, PhoneAppScreen.text("waypoints.other_world"), Status.UNAVAILABLE);
        }
        if (!game.level.dimension().identifier().toString().equals(point.dimension())) {
            return new PhoneNavigation(0, point.dimensionName(), Status.UNAVAILABLE);
        }

        double dx = point.x() + 0.5 - Mth.lerp(partialTick, game.player.xo, game.player.getX());
        double dz = point.z() + 0.5 - Mth.lerp(partialTick, game.player.zo, game.player.getZ());
        long distance = Math.round(Math.hypot(dx, dz));
        if (distance == 0) return new PhoneNavigation(0, PhoneAppScreen.text("waypoints.arrived"), Status.ARRIVED);

        float yaw = Mth.rotLerp(partialTick, game.player.yRotO, game.player.getYRot());
        float angle = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - yaw);
        return new PhoneNavigation(angle, PhoneAppScreen.text("waypoints.distance_only", distance), Status.BEARING);
    }
    enum Status {
        BEARING, ARRIVED, UNAVAILABLE
    }
}
