package com.retroconsolemedia.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.retroconsolemedia.client.PhoneSelfieRender;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.PostChain;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class PhoneSelfieLevelRendererMixin {
    // Vanilla's post chains retain the primary framebuffer. Draw these layers directly in the phone pass.
    @WrapOperation(method = "renderLevel", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/renderer/LevelRenderer;transparencyChain:Lnet/minecraft/client/renderer/PostChain;"))
    private PostChain retroconsoleMedia$phoneTransparency(LevelRenderer renderer, Operation<PostChain> original) {
        return PhoneSelfieRender.activeTarget() == null ? original.call(renderer) : null;
    }

    @WrapOperation(method = "renderLevel", at = {
            @At(value = "FIELD", opcode = Opcodes.GETFIELD,
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;itemEntityTarget:Lcom/mojang/blaze3d/pipeline/RenderTarget;"),
            @At(value = "FIELD", opcode = Opcodes.GETFIELD,
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;weatherTarget:Lcom/mojang/blaze3d/pipeline/RenderTarget;")
    })
    private RenderTarget retroconsoleMedia$phoneLayerTarget(LevelRenderer renderer, Operation<RenderTarget> original) {
        return PhoneSelfieRender.activeTarget() == null ? original.call(renderer) : null;
    }

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;shouldShowEntityOutlines()Z"))
    private boolean retroconsoleMedia$phoneOutlines(LevelRenderer renderer, Operation<Boolean> original) {
        return PhoneSelfieRender.activeTarget() == null && original.call(renderer);
    }
}
