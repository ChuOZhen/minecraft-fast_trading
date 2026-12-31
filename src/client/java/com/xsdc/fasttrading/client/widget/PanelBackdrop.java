package com.xsdc.fasttrading.client.widget;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;

/**
 * Vanilla-style gray header attached above the merchant window. It is inserted
 * before the other Screen renderables; the original merchant texture, labels
 * and slots are left completely untouched.
 */
public final class PanelBackdrop implements Renderable {
	private int x;
	private int y;
	private int width;
	private int height;
	private boolean visible;

	public void setBounds(final int x, final int y, final int width, final int height) {
		this.x = x;
		this.y = y;
		this.width = width;
		this.height = height;
	}

	public void setVisible(final boolean visible) {
		this.visible = visible;
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		if (!this.visible) {
			return;
		}

		int right = this.x + this.width;
		int bottom = this.y + this.height;
		graphics.fill(this.x, this.y, right, bottom, 0xFF000000);
		graphics.fill(this.x + 1, this.y + 1, right - 1, bottom - 1, 0xFFC6C6C6);
		graphics.fill(this.x + 1, this.y + 1, right - 1, this.y + 2, 0xFFFFFFFF);
		graphics.fill(this.x + 1, this.y + 1, this.x + 2, bottom - 1, 0xFFFFFFFF);
		graphics.fill(this.x + 1, bottom - 2, right - 1, bottom - 1, 0xFF555555);
		graphics.fill(right - 2, this.y + 1, right - 1, bottom - 1, 0xFF555555);
	}
}
