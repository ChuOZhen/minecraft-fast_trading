package com.xsdc.fasttrading.network;

import com.xsdc.fasttrading.FastTrading;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record RequestStatePayload(int containerId) implements CustomPacketPayload {
	public static final Type<RequestStatePayload> TYPE = new Type<>(FastTrading.id("request_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RequestStatePayload> STREAM_CODEC = StreamCodec.of(
		(buf, payload) -> buf.writeVarInt(payload.containerId),
		buf -> new RequestStatePayload(buf.readVarInt())
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
