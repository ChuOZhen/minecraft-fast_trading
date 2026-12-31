package com.xsdc.fasttrading.client;

import net.minecraft.client.gui.Font;

public final class UiText {
	private static final String ELLIPSIS = "\u2026";

	private UiText() {
	}

	public static String fit(final Font font, final String text, final int maxWidth) {
		if (maxWidth <= 0) {
			return "";
		}

		if (font.width(text) <= maxWidth) {
			return text;
		}

		if (font.width(ELLIPSIS) > maxWidth) {
			return "";
		}

		int end = text.length();
		while (end > 0 && font.width(text.substring(0, end) + ELLIPSIS) > maxWidth) {
			end--;
		}

		return text.substring(0, end) + ELLIPSIS;
	}

	public static int centeredX(final Font font, final String text, final int centerX) {
		return centerX - font.width(text) / 2;
	}
}
