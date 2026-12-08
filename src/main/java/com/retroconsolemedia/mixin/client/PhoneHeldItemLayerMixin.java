package com.retroconsolemedia.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.retroconsolemedia.PhoneItem;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class PhoneHeldItemLayerMixin extends RenderLayer<LivingEntity, EntityModel<LivingEntity>> {
    @Shadow @Final private ItemInHandRenderer itemInHandRenderer;

    protected PhoneHeldItemLayerMixin(RenderLayerParent<LivingEntity, EntityModel<LivingEntity>> parent) {
        super(parent);
    }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void retroconsoleMedia$renderBetweenHands(LivingEntity entity, ItemStack stack, ItemDisplayContext display,
                                                       HumanoidArm arm, PoseStack pose, MultiBufferSource buffers,
                                                       int light, CallbackInfo info) {
        if (!(getParentModel() instanceof PlayerModel<?> model) || !(stack.getItem() instanceof PhoneItem)
                || arm != entity.getMainArm() || !PhoneItem.usesBothHands(entity)) {
            return;
        }

        Vector3f centre = retroconsoleMedia$palm(model.leftArm).lerp(retroconsoleMedia$palm(model.rightArm), 0.5f);
        boolean landscape = PhoneItem.isLandscape(stack);
        float scale = landscape ? 0.57f : 0.60f;
        pose.pushPose();
        pose.translate(centre.x, centre.y - (landscape ? 0.055 : 0.09), centre.z - 0.025);
        pose.mulPose(Axis.XP.rotationDegrees(24));
        pose.mulPose(Axis.ZP.rotationDegrees(landscape ? 90 : 180));
        pose.scale(scale, scale, scale);
        itemInHandRenderer.renderItem(entity, stack, ItemDisplayContext.NONE, false, pose, buffers, light);
        pose.popPose();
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
