package com.flashbackanimator.mixin;

import com.flashbackanimator.client.AnimatedRenderState;
import com.flashbackanimator.client.FlashbackAnimatorClient;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Purpose: sample the animation of this exact entity while its render state is extracted. */
@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("RETURN"))
    private void flashbackAnimator$extractPose(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        // Always assign, including null: render states are reused and must not keep an old pose.
        ((AnimatedRenderState) state).flashbackAnimator$setPose(
                FlashbackAnimatorClient.controller() == null ? null : FlashbackAnimatorClient.controller().poseFor(avatar));
    }
}
