package com.retroconsolemedia;

import com.retroconsolemedia.remote.PhoneRemote;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.UUID;

public final class PhoneItem extends Item {
    private static final CustomModelData LANDSCAPE = new CustomModelData(1);
    private static final String HANDSET_ID = "retroconsole_media_handset";

    public PhoneItem(Properties properties) {
        super(properties);
    }

    public static UUID handsetId(ItemStack phone) {
        var data = phone.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        var tag = data.copyTag();
        return tag.hasUUID(HANDSET_ID) ? tag.getUUID(HANDSET_ID) : null;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide() && handsetId(stack) == null) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putUUID(HANDSET_ID, UUID.randomUUID()));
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
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack phone = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(phone);
        }

        if (!level.isClientSide()) {
            if (isLandscape(phone)) {
                phone.remove(DataComponents.CUSTOM_MODEL_DATA);
            } else {
                phone.set(DataComponents.CUSTOM_MODEL_DATA, LANDSCAPE);
            }
        }
        return InteractionResultHolder.sidedSuccess(phone, level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!level.getBlockState(pos).is(PhoneRemote.receiverBlock())) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) PhoneRemote.pair(player, context.getItemInHand(), pos);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.retroconsole_media.phone.open"));
        tooltip.add(Component.translatable("item.retroconsole_media.phone.rotate"));
    }
}
