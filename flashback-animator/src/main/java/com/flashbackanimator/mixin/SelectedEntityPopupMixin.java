package com.flashbackanimator.mixin;

import com.flashbackanimator.client.FlashbackAnimatorClient;
import com.moulberry.flashback.editor.ui.windows.SelectedEntityPopup;
import com.moulberry.flashback.state.EditorState;
import imgui.moulberry90.ImGui;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Purpose: offer "Animate this player" in the popup Flashback shows when a player is right-clicked. */
@Mixin(value = SelectedEntityPopup.class, remap = false)
public class SelectedEntityPopupMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private static void flashbackAnimator$animateButton(Entity entity, EditorState editorState, CallbackInfo ci) {
        if (!(entity instanceof Player)) return;
        ImGui.separator();
        if (ImGui.button("Animate this player")) {
            FlashbackAnimatorClient.animate(entity);
            ImGui.closeCurrentPopup();
        }
    }
}
