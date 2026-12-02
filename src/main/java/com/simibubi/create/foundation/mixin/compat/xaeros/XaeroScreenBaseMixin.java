package com.simibubi.create.foundation.mixin.compat.xaeros;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.Create;
import com.simibubi.create.compat.trainmap.XaeroTrainMap;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import xaero.lib.client.gui.ScreenBase;

@Mixin(value = ScreenBase.class, remap = false)
public abstract class XaeroScreenBaseMixin {
	@Unique
	private boolean create$failedToRenderTrainMap;

	// Keep the overlay below dropdowns without forcing ASM to recompute GuiMap's frames.
	@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At(value = "INVOKE",
		target = "Lxaero/lib/client/gui/ScreenBase;renderPreDropdown(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
		shift = At.Shift.AFTER), require = 0)
	private void create$xaeroMapFullscreenRender(GuiGraphicsExtractor guiGraphics, int scaledMouseX, int scaledMouseY, float partialTicks, CallbackInfo ci) {
		if (create$failedToRenderTrainMap)
			return;

		try {
			XaeroTrainMap.onRender(guiGraphics, (Screen) (Object) this, scaledMouseX, scaledMouseY);
		} catch (Exception | LinkageError e) {
			Create.LOGGER.error("Failed to render Xaero's World Map train map integration:", e);
			create$failedToRenderTrainMap = true;
		}
	}
}
