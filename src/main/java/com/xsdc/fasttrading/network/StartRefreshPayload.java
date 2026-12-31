package com.xsdc.fasttrading.network;

import com.xsdc.fasttrading.FastTrading;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record StartRefreshPayload(int containerId, Identifier enchantmentId, int enchantmentLevel, int maxEmeralds) implements CustomPacketPayload {
	public static final Type<StartRefreshPayload> TYPE = new Type<>(FastTrading.id("start_refresh"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StartRefreshPayload> STREAM_CODEC = StreamCodec.of(
		(buf, payload) -> {
			buf.writeVarInt(payload.containerId);
			buf.writeIdentifier(payload.enchantmentId);
			buf.writeVarInt(payload.enchantmentLevel);
			buf.writeVarInt(payload.maxEmeralds);
		},
		buf -> new StartRefreshPayload(buf.readVarInt(), buf.readIdentifier(), buf.readVarInt(), buf.readVarInt())
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
