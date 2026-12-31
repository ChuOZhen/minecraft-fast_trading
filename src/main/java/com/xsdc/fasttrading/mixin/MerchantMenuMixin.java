package com.xsdc.fasttrading.mixin;

import com.xsdc.fasttrading.server.FastTradingServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantMenu.class)
public abstract class MerchantMenuMixin {
	@Inject(method = "removed", at = @At("HEAD"))
	private void fasttrading$onRemoved(Player player, CallbackInfo ci) {
		FastTradingServer.onMerchantMenuClosed(player);
	}
}
