package com.retroconsolemedia.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.retroconsolemedia.PhoneItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class PhoneHeldItemLayerMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void retroconsoleMedia$renderBetweenHands(ArmedEntityRenderState state, ItemStackRenderState heldModel,
                                                      ItemStack stack, HumanoidArm arm, PoseStack pose,
                                                      SubmitNodeCollector submits, int light, CallbackInfo info) {
        if (!(state instanceof AvatarRenderState avatar) || !(stack.getItem() instanceof PhoneItem)
                || arm != avatar.mainArm || !avatar.getUseItemStackForArm(avatar.mainArm.getOpposite()).isEmpty()
                || avatar.isVisuallySwimming || avatar.isFallFlying
                || !(((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof PlayerModel model)) return;
        var game = Minecraft.getInstance();
        if (game.level == null || !(game.level.getEntity(avatar.id) instanceof Player player)) return;
        Vector3f centre = retroconsoleMedia$palm(model.leftArm).lerp(retroconsoleMedia$palm(model.rightArm), .5f);
        boolean landscape = PhoneItem.isLandscape(stack);
        float scale = landscape ? .57f : .60f;
        pose.pushPose();
        try {
            pose.translate(centre.x, centre.y - (landscape ? .055 : .09), centre.z - .025);
            pose.mulPose(Axis.XP.rotationDegrees(24));
            pose.mulPose(Axis.ZP.rotationDegrees(landscape ? 90 : 180));
            pose.scale(scale, scale, scale);
            game.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, stack, ItemDisplayContext.NONE,
                    pose, submits, light);
        } finally {
            pose.popPose();
        }
        info.cancel();
    }

    @Unique
    private static Vector3f retroconsoleMedia$palm(ModelPart arm) {
        var local = new PoseStack();
        arm.translateAndRotate(local);
        local.translate(0, 9.5f / 16, 0);
        return local.last().pose().getTranslation(new Vector3f());
    }
}
