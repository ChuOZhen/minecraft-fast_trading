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
 * Small divider inside the vanilla trade list that marks which future level
 * the following grey locked rows belong to.
 */
public final class PreviewLevelHeader extends AbstractWidget {
	public static final int HEADER_WIDTH = 88;
	public static final int HEADER_HEIGHT = 13;

	public PreviewLevelHeader(final int unlockLevel) {
		super(0, 0, HEADER_WIDTH, HEADER_HEIGHT, Component.translatable("fast_trading.preview.level_locked", unlockLevel));
		this.active = false;
	}

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		Font font = Minecraft.getInstance().font;
		int x = this.getX();
		int y = this.getY();
		graphics.fill(x + 2, y, x + this.width - 2, y + 1, 0xFFB0B0B0);
		graphics.fill(x + 2, y + 1, x + this.width - 2, y + this.height, 0x66000000);
		String text = UiText.fit(font, this.getMessage().getString(), this.width - 6);
		graphics.text(font, text, x + (this.width - font.width(text)) / 2, y + 2, 0xFFC8C8C8, true);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, this.getMessage());
	}
}
