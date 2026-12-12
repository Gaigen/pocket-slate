package com.retroconsolemedia.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ItemStackRenderState.LayerRenderState.class)
interface PhoneItemLayerTransform {
    @Invoker("applyTransform") void pocketSlate$apply(PoseStack.Pose pose);
}
