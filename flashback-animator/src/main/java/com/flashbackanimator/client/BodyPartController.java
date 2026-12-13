package com.flashbackanimator.client;

import com.flashbackanimator.core.BlendMode;
import com.flashbackanimator.core.PartOverride;
import com.flashbackanimator.core.Transform;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;

/** Writes one override onto one model part. Vanilla setupAnim restores the part before the next use. */
public final class BodyPartController {
    private BodyPartController() {}

    private static final float RADIANS = (float) (Math.PI / 180.0);

    public static boolean apply(ModelPart part, PartOverride override) {
        if (override == null) return false;
        Transform t = override.transform();
        if (override.blendMode() == BlendMode.REPLACE) {
            PartPose initial = part.getInitialPose();
            part.x = initial.x();
            part.y = initial.y();
            part.z = initial.z();
            part.xRot = initial.xRot();
            part.yRot = initial.yRot();
            part.zRot = initial.zRot();
        }
        part.x += t.get(0);
        part.y -= t.get(1); // model space points down
        part.z += t.get(2);
        part.xRot += t.get(3) * RADIANS;
        part.yRot += t.get(4) * RADIANS;
        part.zRot += t.get(5) * RADIANS;
        part.xScale *= t.get(6);
        part.yScale *= t.get(7);
        part.zScale *= t.get(8);
        return true;
    }
}
