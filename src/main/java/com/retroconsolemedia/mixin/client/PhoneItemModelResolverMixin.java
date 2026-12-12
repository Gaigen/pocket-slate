package com.retroconsolemedia.mixin.client;

import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.client.PhoneItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
abstract class PhoneItemModelResolverMixin {
    @Inject(method = "updateForTopItem", at = @At("TAIL"))
    private void pocketSlate$trackHandset(ItemStackRenderState state, ItemStack stack, ItemDisplayContext display,
                                         Level level, ItemOwner owner, int seed, CallbackInfo info) {
        if (owner instanceof Player player && stack.getItem() instanceof PhoneItem) {
            ((PhoneItemRenderState) state).setPhone(stack, player);
        }
    }
}
