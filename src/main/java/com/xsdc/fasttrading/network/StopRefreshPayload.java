package com.xsdc.fasttrading.network;

import com.xsdc.fasttrading.FastTrading;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record StopRefreshPayload(int containerId) implements CustomPacketPayload {
	public static final Type<StopRefreshPayload> TYPE = new Type<>(FastTrading.id("stop_refresh"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StopRefreshPayload> STREAM_CODEC = StreamCodec.of(
		(buf, payload) -> buf.writeVarInt(payload.containerId),
		buf -> new StopRefreshPayload(buf.readVarInt())
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
