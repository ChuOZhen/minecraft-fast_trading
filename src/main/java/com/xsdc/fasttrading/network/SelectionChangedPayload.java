package com.xsdc.fasttrading.network;

import com.xsdc.fasttrading.FastTrading;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Tells the server that the local target/level/price selection changed. The
 * previous "found" result and attempt counter belong to the previous query.
 */
public record SelectionChangedPayload(int containerId) implements CustomPacketPayload {
	public static final Type<SelectionChangedPayload> TYPE = new Type<>(FastTrading.id("selection_changed"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SelectionChangedPayload> STREAM_CODEC = StreamCodec.of(
		(buf, payload) -> buf.writeVarInt(payload.containerId),
		buf -> new SelectionChangedPayload(buf.readVarInt())
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
