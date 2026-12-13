package com.flashbackanimator.mixin;

import com.flashbackanimator.client.FlashbackAnimatorClient;
import com.moulberry.flashback.editor.ui.ReplayUI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Purpose: draw the animator window inside Flashback's ImGui frame, after Flashback's own windows. */
@Mixin(value = ReplayUI.class, remap = false)
public class ReplayUIMixin {
    @Inject(method = "drawOverlayInternal", at = @At(value = "INVOKE",
            target = "Lcom/moulberry/flashback/editor/ui/windows/WindowType;renderAll()V", shift = At.Shift.AFTER))
    private static void flashbackAnimator$render(CallbackInfo ci) {
        FlashbackAnimatorClient.renderEditor();
    }
}
