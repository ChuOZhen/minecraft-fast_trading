package com.xsdc.fasttrading.mixin.client;

import com.xsdc.fasttrading.client.ClientHooks;
import com.xsdc.fasttrading.client.MerchantController;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin {
	@Inject(method = "tradesChanged", at = @At("TAIL"))
	private void fasttrading$afterTradesChanged(CallbackInfo ci) {
		MerchantScreen screen = (MerchantScreen)(Object)this;
		MerchantController controller = ClientHooks.controllerFor(screen);
		if (controller != null) {
			controller.onTradeListRebuilt(screen);
		}
	}

	@Inject(method = "repositionElements", at = @At("TAIL"))
	private void fasttrading$afterReposition(CallbackInfo ci) {
		ClientHooks.onScreenLayout((MerchantScreen)(Object)this);
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void fasttrading$beforeKeyPressed(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		MerchantScreen screen = (MerchantScreen)(Object)this;
		MerchantController controller = ClientHooks.controllerFor(screen);
		if (controller != null && controller.handleModalKey(event)) {
			cir.setReturnValue(true);
		}
	}
}
