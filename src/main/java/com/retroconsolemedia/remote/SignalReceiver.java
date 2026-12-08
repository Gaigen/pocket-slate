package com.retroconsolemedia.remote;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.UUID;

final class SignalReceiver extends BlockEntity {
    private static final int PULSE_TICKS = 20;
    private static final int RADIUS = 8;
    private UUID id = UUID.randomUUID();
    private UUID owner;
    private PhoneRemote.Mode mode = PhoneRemote.Mode.TOGGLE;
    private long pulseEnds;

    SignalReceiver(BlockPos pos, BlockState state) {
        super(PhoneRemote.RECEIVER_ENTITY, pos, state);
    }

    void claim(ServerPlayer player) {
        if (owner == null) {
            owner = player.getUUID();
            setChanged();
        }
    }

    UUID id() {
        return id;
    }

    boolean ownedBy(ServerPlayer player) {
        return player.getUUID().equals(owner);
    }

    PhoneRemote.Mode mode() {
        return mode;
    }

    boolean powered() {
        return getBlockState().getValue(BlockStateProperties.POWERED);
    }

    void configure(ServerLevel world, PhoneRemote.Mode requested) {
        if (mode == requested) return;
        mode = requested;
        pulseEnds = 0;
        power(world, false);
        setChanged();
    }

    void activate(ServerLevel world) {
        switch (mode) {
            case TOGGLE -> power(world, !powered());
            case PULSE -> {
                pulseEnds = world.getGameTime() + PULSE_TICKS;
                power(world, true);
                setChanged();
            }
            case PROXIMITY -> {}
        }
    }

    void tick(ServerLevel world) {
        switch (mode) {
            case PULSE -> {
                if (powered() && world.getGameTime() >= pulseEnds) power(world, false);
            }
            case PROXIMITY -> {
                var player = owner == null ? null : world.getServer().getPlayerList().getPlayer(owner);
                boolean nearby = player != null && !player.isSpectator() && player.serverLevel() == world
                        && worldPosition.distToCenterSqr(player.getX(), player.getY(), player.getZ()) <= RADIUS * RADIUS
                        && world.mayInteract(player, worldPosition) && PhoneRemote.hasInHand(player, id, worldPosition);
                power(world, nearby);
            }
            case TOGGLE -> {}
        }
    }

    private void power(ServerLevel world, boolean enabled) {
        if (powered() == enabled || PhoneRemote.loadedChunk(world, worldPosition) == null) return;
        var state = getBlockState();
        // Synchronize this state without asking vanilla to probe every adjacent chunk.
        if (!world.setBlock(worldPosition, state.setValue(BlockStateProperties.POWERED, enabled),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return;
        Block block = state.getBlock();
        for (Direction side : Direction.values()) {
            var adjacent = worldPosition.relative(side);
            var chunk = PhoneRemote.loadedChunk(world, adjacent);
            if (chunk != null) world.neighborChanged(chunk.getBlockState(adjacent), adjacent, block, worldPosition, false);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookups) {
        super.saveAdditional(tag, lookups);
        tag.putUUID("ReceiverId", id);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putString("Mode", mode.name());
        tag.putLong("PulseEnds", pulseEnds);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookups) {
        super.loadAdditional(tag, lookups);
        if (tag.hasUUID("ReceiverId")) id = tag.getUUID("ReceiverId");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        mode = switch (tag.getString("Mode")) {
            case "PULSE" -> PhoneRemote.Mode.PULSE;
            case "PROXIMITY" -> PhoneRemote.Mode.PROXIMITY;
            default -> PhoneRemote.Mode.TOGGLE;
        };
        pulseEnds = tag.getLong("PulseEnds");
    }
}
