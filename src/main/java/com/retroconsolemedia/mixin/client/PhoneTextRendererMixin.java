package com.retroconsolemedia.mixin.client;

import com.retroconsolemedia.client.PhoneTextRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GuiGraphicsExtractor.class)
abstract class PhoneTextRendererMixin {
    @ModifyVariable(method = {
            "text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V",
            "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V"
    }, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean retroconsoleMedia$phoneFieldShadow(boolean shadow) {
        return PhoneTextRenderer.shadow(shadow);
    }
}
