package com.flashbackanimator.client;

import com.flashbackanimator.core.BodyPart;
import com.flashbackanimator.core.PartOverride;

import java.util.Map;

/**
 * Added to AvatarRenderState by mixin. Rendering is deferred in 1.21.11, so the pose has to travel with the
 * render state rather than live on the shared player model.
 */
public interface AnimatedRenderState {
    Map<BodyPart, PartOverride> flashbackAnimator$pose();

    void flashbackAnimator$setPose(Map<BodyPart, PartOverride> pose);
}
