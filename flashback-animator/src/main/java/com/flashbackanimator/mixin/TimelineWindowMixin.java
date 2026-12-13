package com.flashbackanimator.mixin;

import com.flashbackanimator.client.FlashbackAnimatorClient;
import com.moulberry.flashback.editor.ui.windows.TimelineWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Purpose: Flashback's timeline reacts to Delete, copy, paste, undo and arrows whichever window has focus.
 * Skip that only while the animator has focus, so one key press never edits camera and body keyframes at once.
 */
@Mixin(value = TimelineWindow.class, remap = false)
public class TimelineWindowMixin {
    @Inject(method = "handleKeyPresses", at = @At("HEAD"), cancellable = true)
    private static void flashbackAnimator$yieldKeys(CallbackInfo ci) {
        if (FlashbackAnimatorClient.panel() != null && FlashbackAnimatorClient.panel().hasKeyboardFocus()) {
            ci.cancel();
        }
    }
}
