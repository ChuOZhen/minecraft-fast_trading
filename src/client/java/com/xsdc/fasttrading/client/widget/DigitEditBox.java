package com.xsdc.fasttrading.client.widget;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * EditBox whose filter API is gone in 26.4.1. Filtering insertText covers both
 * typed characters and pasted text while still allowing the empty insertion
 * that EditBox uses internally to delete a selection.
 */
public final class DigitEditBox extends EditBox {
	public DigitEditBox(final Font font, final int x, final int y, final int width, final int height, final Component narration) {
		super(font, x, y, width, height, narration);
	}

	@Override
	public void insertText(final String input) {
		String digits = input.replaceAll("[^0-9]", "");
		if (!digits.isEmpty() || input.isEmpty()) {
			super.insertText(digits);
		}
	}
}
