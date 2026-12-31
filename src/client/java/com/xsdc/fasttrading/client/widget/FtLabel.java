package com.xsdc.fasttrading.client.widget;

import com.xsdc.fasttrading.client.UiText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class FtLabel extends AbstractWidget {
	private final int color;

	public FtLabel(final int x, final int y, final int width, final int height, final Component message, final int color) {
		super(x, y, width, height, message);
		this.color = color;
		this.active = false;
	}

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		Font font = Minecraft.getInstance().font;
		String text = UiText.fit(font, this.getMessage().getString(), this.width - 2);
		graphics.text(
			font,
			text,
			UiText.centeredX(font, text, this.getX() + this.width / 2),
			this.getY() + (this.height - 8) / 2,
			this.color,
			true
		);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, this.getMessage());
	}
}
