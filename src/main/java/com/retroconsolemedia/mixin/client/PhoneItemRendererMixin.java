package com.retroconsolemedia.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.client.PhoneHeldDisplay;
import com.retroconsolemedia.client.PhoneScreenShareClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
abstract class PhoneItemRendererMixin {
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void retroconsoleMedia$renderHeldScreen(ItemStack stack, ItemDisplayContext display, boolean leftHand,
                                                    PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                                    BakedModel model, CallbackInfo info) {
        if (!(stack.getItem() instanceof PhoneItem)) return;
        var game = Minecraft.getInstance();
        var owner = PhoneScreenShareClient.renderOwner();
        boolean centred = owner != null && display == ItemDisplayContext.NONE && PhoneItem.usesBothHands(owner);
        boolean thirdPerson = display == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || display == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || centred && (owner != game.player || !game.options.getCameraType().isFirstPerson());
        if (thirdPerson) {
            if (owner == game.player) {
                PhoneHeldDisplay.render(game, stack, pose, buffers, leftHand, false);
            } else if (owner != null) {
                PhoneHeldDisplay.renderOther(game, owner, stack, pose, buffers, leftHand);
            }
        } else if (display.firstPerson() || centred) {
            PhoneHeldDisplay.render(game, stack, pose, buffers, leftHand, true);
        }
    }
}
