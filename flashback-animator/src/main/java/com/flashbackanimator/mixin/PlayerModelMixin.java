package com.flashbackanimator.mixin;

import com.flashbackanimator.client.AnimatedRenderState;
import com.flashbackanimator.client.BodyPartController;
import com.flashbackanimator.core.BodyPart;
import com.flashbackanimator.core.PartOverride;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Purpose: pose the skin overlay parts, which only exist on the player model. */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {
    @Shadow @Final public ModelPart jacket;
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart leftPants;
    @Shadow @Final public ModelPart rightPants;

    @Unique
    private boolean flashbackAnimator$overlaysModified;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("HEAD"))
    private void flashbackAnimator$restoreOverlays(AvatarRenderState state, CallbackInfo ci) {
        if (!flashbackAnimator$overlaysModified) return;
        flashbackAnimator$overlaysModified = false;
        jacket.resetPose();
        leftSleeve.resetPose();
        rightSleeve.resetPose();
        leftPants.resetPose();
        rightPants.resetPose();
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void flashbackAnimator$applyOverlays(AvatarRenderState state, CallbackInfo ci) {
        Map<BodyPart, PartOverride> pose = ((AnimatedRenderState) state).flashbackAnimator$pose();
        if (pose == null) return;
        boolean changed = BodyPartController.apply(jacket, pose.get(BodyPart.JACKET));
        changed |= BodyPartController.apply(leftSleeve, pose.get(BodyPart.LEFT_SLEEVE));
        changed |= BodyPartController.apply(rightSleeve, pose.get(BodyPart.RIGHT_SLEEVE));
        changed |= BodyPartController.apply(leftPants, pose.get(BodyPart.LEFT_PANTS));
        changed |= BodyPartController.apply(rightPants, pose.get(BodyPart.RIGHT_PANTS));
        flashbackAnimator$overlaysModified = changed;
    }
}
