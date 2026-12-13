package com.flashbackanimator.mixin;

import com.flashbackanimator.client.AnimatedRenderState;
import com.flashbackanimator.core.BodyPart;
import com.flashbackanimator.core.PartOverride;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.Map;

/** Purpose: store the sampled pose on the render state of one player for one frame. */
@Mixin(AvatarRenderState.class)
public class AvatarRenderStateMixin implements AnimatedRenderState {
    @Unique
    private Map<BodyPart, PartOverride> flashbackAnimator$pose;

    @Override
    public Map<BodyPart, PartOverride> flashbackAnimator$pose() {
        return flashbackAnimator$pose;
    }

    @Override
    public void flashbackAnimator$setPose(Map<BodyPart, PartOverride> pose) {
        flashbackAnimator$pose = pose;
    }
}
