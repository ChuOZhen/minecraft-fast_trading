package com.xsdc.fasttrading.client;

import com.xsdc.fasttrading.network.PreviewPayload;
import com.xsdc.fasttrading.network.RefreshStatePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

@Environment(EnvType.CLIENT)
public class FastTradingClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(
			RefreshStatePayload.TYPE, (payload, context) -> context.client().execute(() -> ClientHooks.handleState(payload))
		);
		ClientPlayNetworking.registerGlobalReceiver(
			PreviewPayload.TYPE, (payload, context) -> context.client().execute(() -> ClientHooks.handlePreview(payload))
		);
		ClientTickEvents.END_CLIENT_TICK.register(client -> ClientHooks.tick());
	}
}
