package com.xsdc.fasttrading.mixin.client;

import com.xsdc.fasttrading.client.ClientHooks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
	@Inject(method = "init", at = @At("TAIL"))
	private void fasttrading$afterInit(CallbackInfo ci) {
		if ((Object)this instanceof MerchantScreen screen) {
			ClientHooks.ensureAttached(screen);
		}
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void fasttrading$afterExtract(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if ((Object)this instanceof MerchantScreen screen) {
			ClientHooks.renderTopLayer(screen, graphics);
		}
	}
}
