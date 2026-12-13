package com.flashbackanimator.mixin;

import com.flashbackanimator.client.AnimatedRenderState;
import com.flashbackanimator.client.BodyPartController;
import com.flashbackanimator.core.BodyPart;
import com.flashbackanimator.core.PartOverride;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Purpose: pose the six base parts and the hat. Targets HumanoidModel so worn armour follows the player.
 * States without a pose (every non-player and every unanimated player) are untouched.
 */
@Mixin(HumanoidModel.class)
public class HumanoidModelMixin {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart hat;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Unique
    private boolean flashbackAnimator$modified;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("HEAD"))
    private void flashbackAnimator$restore(HumanoidRenderState state, CallbackInfo ci) {
        // The model is shared between players. Undo our last changes so nothing stacks or leaks.
        if (!flashbackAnimator$modified) return;
        flashbackAnimator$modified = false;
        head.resetPose();
        hat.resetPose();
        body.resetPose();
        rightArm.resetPose();
        leftArm.resetPose();
        rightLeg.resetPose();
        leftLeg.resetPose();
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void flashbackAnimator$apply(HumanoidRenderState state, CallbackInfo ci) {
        if (!(state instanceof AnimatedRenderState animated)) return;
        Map<BodyPart, PartOverride> pose = animated.flashbackAnimator$pose();
        if (pose == null) return;
        boolean changed = BodyPartController.apply(head, pose.get(BodyPart.HEAD));
        changed |= BodyPartController.apply(hat, pose.get(BodyPart.HAT));
        changed |= BodyPartController.apply(body, pose.get(BodyPart.BODY));
        changed |= BodyPartController.apply(rightArm, pose.get(BodyPart.RIGHT_ARM));
        changed |= BodyPartController.apply(leftArm, pose.get(BodyPart.LEFT_ARM));
        changed |= BodyPartController.apply(rightLeg, pose.get(BodyPart.RIGHT_LEG));
        changed |= BodyPartController.apply(leftLeg, pose.get(BodyPart.LEFT_LEG));
        flashbackAnimator$modified = changed;
    }
}
