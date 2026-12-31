package com.xsdc.fasttrading.network;

import com.xsdc.fasttrading.FastTrading;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The complete UI state of one open merchant menu. It is intentionally small:
 * it is sent for every attempt while a search is running and once a second
 * while the screen is open.
 */
public record RefreshStatePayload(
	int containerId,
	boolean canUse,
	boolean librarian,
	boolean unlocked,
	boolean active,
	boolean found,
	int attempts,
	int level,
	RefreshStatus status
) implements CustomPacketPayload {
	public static final Type<RefreshStatePayload> TYPE = new Type<>(FastTrading.id("refresh_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RefreshStatePayload> STREAM_CODEC = StreamCodec.of(
		(buf, payload) -> {
			buf.writeVarInt(payload.containerId);
			buf.writeBoolean(payload.canUse);
			buf.writeBoolean(payload.librarian);
			buf.writeBoolean(payload.unlocked);
			buf.writeBoolean(payload.active);
			buf.writeBoolean(payload.found);
			buf.writeVarInt(payload.attempts);
			buf.writeVarInt(payload.level);
			buf.writeEnum(payload.status);
		},
		buf -> new RefreshStatePayload(
			buf.readVarInt(),
			buf.readBoolean(),
			buf.readBoolean(),
			buf.readBoolean(),
			buf.readBoolean(),
			buf.readBoolean(),
			buf.readVarInt(),
			buf.readVarInt(),
			buf.readEnum(RefreshStatus.class)
		)
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
