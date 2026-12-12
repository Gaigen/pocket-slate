package com.retroconsolemedia.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.api.client.PhoneAppView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class PhoneHandRendererMixin {
    @Shadow
    private void renderPlayerArm(PoseStack pose, SubmitNodeCollector buffers, int light,
                                 float equipProgress, float swingProgress, HumanoidArm arm) {
        throw new AssertionError();
    }

    @Shadow
    public abstract void renderItem(LivingEntity entity, ItemStack stack, ItemDisplayContext display,
                                    PoseStack pose, SubmitNodeCollector buffers, int light);

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void retroconsoleMedia$renderPhoneArms(AbstractClientPlayer player, float partialTick, float pitch,
                                                   InteractionHand hand, float swingProgress, ItemStack item,
                                                   float equipProgress, PoseStack pose, SubmitNodeCollector buffers,
                                                   int light, CallbackInfo info) {
        if (Minecraft.getInstance().screen instanceof PhoneAppView phone && phone.hidesHandsAndHud()) {
            info.cancel();
            return;
        }

        if (!(item.getItem() instanceof PhoneItem) || player.isInvisible() || player.isScoping()) {
            return;
        }

        boolean landscape = PhoneItem.isLandscape(item);
        if (hand == InteractionHand.MAIN_HAND && PhoneItem.usesBothHands(player)) {
            retroconsoleMedia$renderCentred(player, item, landscape, pose, buffers, light, equipProgress, swingProgress);
            info.cancel();
            return;
        }

        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.pushPose();
        // Keep the tip of the arm tucked under the outside edge of the held model.
        pose.translate(side * (landscape ? 0.19 : 0.11), landscape ? -0.07 : -0.10, -0.04);
        renderPlayerArm(pose, buffers, light, equipProgress, swingProgress, arm);
        pose.popPose();
    }

    @Unique
    private void retroconsoleMedia$renderCentred(AbstractClientPlayer player, ItemStack item, boolean landscape,
                                                 PoseStack pose, SubmitNodeCollector buffers, int light,
                                                 float equipProgress, float swingProgress) {
        for (HumanoidArm arm : HumanoidArm.values()) {
            float side = arm == HumanoidArm.RIGHT ? 1 : -1;
            pose.pushPose();
            pose.translate(side * (landscape ? -0.19 : -0.47), landscape ? -0.12 : -0.20, -0.15);
            renderPlayerArm(pose, buffers, light, equipProgress, swingProgress, arm);
            pose.popPose();
        }

        float sway = Mth.sin(Mth.sqrt(swingProgress) * Mth.PI);
        var game = Minecraft.getInstance();
        boolean interacting = game.screen instanceof PhoneAppView screen && screen.heldPointer() != null;
        float scale = landscape ? 0.76f : 0.61f;
        if (interacting) {
            float max = landscape ? 1.48f : 1.32f;
            scale *= Math.clamp(840f / Math.max(1, game.getWindow().getHeight()), 1.12f, max);
        }
        pose.pushPose();
        float height = landscape ? -0.255f : -0.286f;
        if (interacting) height += landscape ? 0.10f : 0.13f;
        pose.translate(0, height - 0.60 * equipProgress + 0.10 * sway, -0.94 - 0.17 * sway);
        pose.mulPose(Axis.XP.rotationDegrees(8 + 14 * sway));
        if (landscape) {
            pose.mulPose(Axis.ZP.rotationDegrees(-90));
        }
        pose.scale(scale, scale, scale);
        renderItem(player, item, ItemDisplayContext.NONE, pose, buffers, light);
        pose.popPose();
    }
}
