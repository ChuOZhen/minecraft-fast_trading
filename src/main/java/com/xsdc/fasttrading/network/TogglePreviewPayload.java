package com.xsdc.fasttrading.network;

import com.xsdc.fasttrading.FastTrading;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record TogglePreviewPayload(int containerId, boolean open) implements CustomPacketPayload {
	public static final Type<TogglePreviewPayload> TYPE = new Type<>(FastTrading.id("toggle_preview"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TogglePreviewPayload> STREAM_CODEC = StreamCodec.of(
		(buf, payload) -> {
			buf.writeVarInt(payload.containerId);
			buf.writeBoolean(payload.open);
		},
		buf -> new TogglePreviewPayload(buf.readVarInt(), buf.readBoolean())
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
