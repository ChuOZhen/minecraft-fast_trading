package com.xsdc.fasttrading.network;

import com.xsdc.fasttrading.FastTrading;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * The pinned offers for every future level of the currently open librarian.
 * Only sent while the client has the upgrade-preview panel open.
 */
public record PreviewPayload(int containerId, int currentLevel, List<PreviewLevel> levels) implements CustomPacketPayload {
	private static final int MAX_LEVELS = 8;

	public static final Type<PreviewPayload> TYPE = new Type<>(FastTrading.id("preview"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PreviewPayload> STREAM_CODEC = StreamCodec.of(
		(buf, payload) -> {
			buf.writeVarInt(payload.containerId);
			buf.writeVarInt(payload.currentLevel);
			buf.writeVarInt(payload.levels.size());
			for (PreviewLevel level : payload.levels) {
				buf.writeVarInt(level.level());
				MerchantOffers.STREAM_CODEC.encode(buf, level.offers());
			}
		},
		buf -> {
			int containerId = buf.readVarInt();
			int currentLevel = buf.readVarInt();
			int count = buf.readVarInt();
			if (count < 0 || count > MAX_LEVELS) {
				throw new IllegalArgumentException("Invalid Fast Trading preview level count: " + count);
			}

			List<PreviewLevel> levels = new ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				int level = buf.readVarInt();
				MerchantOffers offers = MerchantOffers.STREAM_CODEC.decode(buf);
				levels.add(new PreviewLevel(level, offers));
			}

			return new PreviewPayload(containerId, currentLevel, List.copyOf(levels));
		}
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
