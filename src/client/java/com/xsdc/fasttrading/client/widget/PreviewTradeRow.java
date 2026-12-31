package com.xsdc.fasttrading.client.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * A future-level trade drawn in the vanilla trade-list row layout, intentionally
 * greyed out and non-interactive. It is a visual preview only; actual trading
 * uses the normal MerchantScreen buttons for offers that are currently
 * unlocked.
 */
public final class PreviewTradeRow extends AbstractWidget {
	public static final int ROW_WIDTH = 88;
	public static final int ROW_HEIGHT = 20;
	private static final Identifier TRADE_ARROW = Identifier.withDefaultNamespace("container/villager/trade_arrow");

	private final MerchantOffer offer;

	public PreviewTradeRow(final MerchantOffer offer, final int unlockLevel) {
		super(0, 0, ROW_WIDTH, ROW_HEIGHT, Component.translatable("fast_trading.preview.row_narration", unlockLevel));
		this.offer = offer;
		this.active = false;
	}

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		Font font = Minecraft.getInstance().font;
		int x = this.getX();
		int y = this.getY();

		// Faint recessed band so the rows read as locked rather than as normal
		// clickable offers.
		graphics.fill(x + 3, y, x + 85, y + 20, 0x66000000);

		this.drawItem(graphics, font, this.offer.getCostA(), x + 5, y + 1);
		ItemStack costB = this.offer.getCostB();
		if (!costB.isEmpty()) {
			this.drawItem(graphics, font, costB, x + 35, y + 1);
		}

		graphics.blitSprite(GuiPipeline.TEXTURED, TRADE_ARROW, x + 55, y + 4, 10, 9);
		this.drawItem(graphics, font, this.offer.getResult(), x + 68, y + 1);

		// A neutral grey wash over the whole row mutes the item colours and the
		// count text, producing the familiar "disabled" look without changing
		// the vanilla row geometry.
		graphics.fill(x + 3, y, x + 85, y + 20, 0x80787878);
	}

	private void drawItem(final GuiGraphicsExtractor graphics, final Font font, final ItemStack stack, final int x, final int y) {
		if (stack.isEmpty()) {
			return;
		}

		graphics.fakeItem(stack, x, y);
		graphics.itemDecorations(font, stack, x, y);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, this.getMessage());
	}
}
