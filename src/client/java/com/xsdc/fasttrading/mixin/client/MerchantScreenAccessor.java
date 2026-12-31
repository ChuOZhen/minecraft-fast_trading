package com.xsdc.fasttrading.mixin.client;

import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MerchantScreen.class)
public interface MerchantScreenAccessor {
	@Accessor("tradeArea")
	@Nullable ScrollableLayout fasttrading$getTradeArea();

	@Invoker("tradesChanged")
	void fasttrading$tradesChanged();
}
