package com.xsdc.fasttrading.network;

import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Offers that a librarian will add when it reaches {@code level}.
 */
public record PreviewLevel(int level, MerchantOffers offers) {
}
