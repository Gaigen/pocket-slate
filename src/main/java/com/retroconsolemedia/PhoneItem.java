package com.retroconsolemedia;

import com.retroconsolemedia.remote.PhoneRemote;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.UUID;

public final class PhoneItem extends Item {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, "phone");
    private static final CustomModelData LANDSCAPE = new CustomModelData(java.util.List.of(1F), java.util.List.of(), java.util.List.of(), java.util.List.of());
    private static final String HANDSET_ID = "retroconsole_media_handset";

    public PhoneItem() {
        super(new Properties().setId(ResourceKey.create(Registries.ITEM, ID)).stacksTo(1));
    }

    public static UUID handsetId(ItemStack phone) {
        var data = phone.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        var tag = data.copyTag();
        return tag.read(HANDSET_ID, net.minecraft.core.UUIDUtil.CODEC).orElse(null);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        if (handsetId(stack) == null) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(HANDSET_ID, net.minecraft.core.UUIDUtil.CODEC, UUID.randomUUID()));
        }
    }

    public static boolean isLandscape(ItemStack phone) {
        return LANDSCAPE.equals(phone.get(DataComponents.CUSTOM_MODEL_DATA));
    }

    public static boolean usesBothHands(LivingEntity player) {
        return player.getMainHandItem().getItem() instanceof PhoneItem
                && player.getOffhandItem().isEmpty() && !player.isSwimming() && !player.isFallFlying();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack phone = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide()) {
            if (isLandscape(phone)) {
                phone.remove(DataComponents.CUSTOM_MODEL_DATA);
            } else {
                phone.set(DataComponents.CUSTOM_MODEL_DATA, LANDSCAPE);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!level.getBlockState(pos).is(PhoneRemote.receiverBlock())) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) PhoneRemote.pair(player, context.getItemInHand(), pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.retroconsole_media.phone.open"));
        tooltip.accept(Component.translatable("item.retroconsole_media.phone.rotate"));
    }
}
