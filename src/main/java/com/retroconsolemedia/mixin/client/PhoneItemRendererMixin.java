package com.retroconsolemedia.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.client.PhoneHeldDisplay;
import com.retroconsolemedia.client.PhoneItemRenderState;
import com.retroconsolemedia.client.PhoneSelfieRender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStackRenderState.class)
abstract class PhoneItemRendererMixin implements PhoneItemRenderState {
    @Shadow private ItemStackRenderState.LayerRenderState[] layers;
    @Shadow private int activeLayerCount;
    @Shadow ItemDisplayContext displayContext;
    @Unique private ItemStack pocketSlate$phone = ItemStack.EMPTY;
    @Unique private Player pocketSlate$owner;

    @Override public void setPhone(ItemStack stack, Player owner) {
        pocketSlate$phone = stack;
        pocketSlate$owner = owner;
    }

    @Inject(method = "clear", at = @At("TAIL"))
    private void pocketSlate$clear(CallbackInfo info) {
        setPhone(ItemStack.EMPTY, null);
    }

    @Inject(method = "submit", at = @At("TAIL"))
    private void pocketSlate$draw(PoseStack pose, SubmitNodeCollector submits, int light, int overlay, int outline, CallbackInfo info) {
        var owner = pocketSlate$owner;
        var stack = pocketSlate$phone;
        if (owner == null || stack.isEmpty() || activeLayerCount == 0) return;
        var game = Minecraft.getInstance();
        boolean centred = displayContext == ItemDisplayContext.NONE && PhoneItem.usesBothHands(owner);
        boolean thirdPerson = displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || centred && (owner != game.player || !game.options.getCameraType().isFirstPerson()
                || PhoneSelfieRender.activeTarget() != null);
        if (!thirdPerson && !displayContext.firstPerson() && !centred) return;
        pose.pushPose();
        try {
            ((PhoneItemLayerTransform) (Object) layers[0]).pocketSlate$apply(pose.last());
            if (owner == game.player) PhoneHeldDisplay.render(game, stack, pose, submits, displayContext.leftHand(), !thirdPerson);
            else if (thirdPerson) PhoneHeldDisplay.renderOther(game, owner, stack, pose, submits, displayContext.leftHand());
        } finally {
            pose.popPose();
        }
    }
}
