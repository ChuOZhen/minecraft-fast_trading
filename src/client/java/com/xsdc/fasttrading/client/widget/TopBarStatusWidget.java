package com.xsdc.fasttrading.client.widget;

import com.xsdc.fasttrading.client.UiText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * One-line status strip for the header above the merchant window: refresh
 * counter on the left, live status on the right.
 */
public final class TopBarStatusWidget extends AbstractWidget {
	public TopBarStatusWidget(final int x, final int y, final int width, final int height) {
		super(x, y, width, height, Component.empty());
		this.active = false;
	}

	public void setLines(final Component count, final Component status, final int statusColor) {
		this.count = count;
		this.status = status;
		this.statusColor = statusColor;
		this.setMessage(status);
	}

	private Component count = Component.empty();
	private Component status = Component.empty();
	private int statusColor = 0xFF404040;

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		Font font = Minecraft.getInstance().font;
		int available = this.width - 4;
		String countText = UiText.fit(font, this.count.getString(), available / 2);
		int statusWidth = Math.max(0, available - font.width(countText) - 8);
		String statusText = UiText.fit(font, this.status.getString(), statusWidth);
		graphics.text(font, countText, this.getX() + 2, this.getY(), 0xFF404040, false);
		graphics.text(
			font,
			statusText,
			this.getX() + this.width - 2 - font.width(statusText),
			this.getY(),
			this.statusColor,
			false
		);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, this.count.copy().append(" ").append(this.status));
	}
}
