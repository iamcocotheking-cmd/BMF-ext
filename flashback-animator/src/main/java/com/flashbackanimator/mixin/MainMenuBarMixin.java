package com.flashbackanimator.mixin;

import com.flashbackanimator.client.FlashbackAnimatorClient;
import com.moulberry.flashback.editor.ui.windows.MainMenuBar;
import imgui.moulberry90.ImGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Purpose: add one "Animator" entry at the end of Flashback's menu bar. */
@Mixin(value = MainMenuBar.class, remap = false)
public class MainMenuBarMixin {
    @Inject(method = "renderInner", at = @At("TAIL"))
    private static void flashbackAnimator$menuEntry(CallbackInfo ci) {
        if (FlashbackAnimatorClient.panel() == null) return;
        ImGui.separator();
        if (ImGui.menuItem("Animator##FlashbackAnimator", null, FlashbackAnimatorClient.panel().isOpen())) {
            FlashbackAnimatorClient.panel().toggle();
        }
    }
}
