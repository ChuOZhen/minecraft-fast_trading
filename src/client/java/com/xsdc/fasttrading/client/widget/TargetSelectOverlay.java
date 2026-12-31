package com.xsdc.fasttrading.client.widget;

import com.mojang.blaze3d.platform.InputConstants;
import com.xsdc.fasttrading.client.MerchantController;
import com.xsdc.fasttrading.client.UiText;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * In-place modal picker for tradeable enchantments. It is inserted into the
 * MerchantScreen widget lists instead of opening another Screen, because
 * replacing a container screen would close the villager trade menu.
 */
public final class TargetSelectOverlay extends AbstractWidget {
	private static final int ROW_HEIGHT = 14;
	private static final int COLUMN_GAP = 6;
	private static final int PADDING = 10;

	private final MerchantController controller;
	private int topRow;
	private int highlighted;

	public TargetSelectOverlay(final MerchantController controller, final int width, final int height) {
		super(0, 0, width, height, Component.translatable("fast_trading.target.title"));
		this.controller = controller;
		this.highlighted = Math.max(0, controller.selectedTargetIndex());
		this.topRow = this.highlighted / 2;
		this.clampTopRow();
	}

	public void setScreenSize(final int width, final int height) {
		this.setX(0);
		this.setY(0);
		this.setWidth(width);
		this.setHeight(height);
		this.clampTopRow();
	}

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		Font font = Minecraft.getInstance().font;
		this.clampTopRow();

		graphics.fill(0, 0, this.width, this.height, 0xA8000000);

		int panelX = this.panelX();
		int panelY = this.panelY();
		int panelW = this.panelWidth();
		int panelH = this.panelHeight();
		graphics.fill(panelX + 3, panelY + 3, panelX + panelW + 3, panelY + panelH + 3, 0x55000000);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xFF16110D);
		graphics.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + panelH - 1, 0xFF241C16);
		graphics.outline(panelX + 1, panelY + 1, panelW - 2, panelH - 2, 0xFFB99B72);

		graphics.text(font, Component.translatable("fast_trading.target.title"), panelX + 12, panelY + 9, 0xFFFFE29B, false);
		graphics.text(font, Component.translatable("fast_trading.target.hint"), panelX + 12, panelY + 21, 0xFFB8AD9A, false);
		this.drawCloseButton(graphics, font, panelX, panelY, panelW);

		int listX = this.listX();
		int listY = this.listY();
		int listW = this.listWidth();
		int listH = this.listHeight();
		graphics.fill(listX, listY, listX + listW, listY + listH, 0x66000000);

		List<MerchantController.TargetEntry> targets = this.controller.targets();
		int hovered = this.indexAt(graphics.mouseX(), graphics.mouseY());
		int columnW = this.columnWidth();
		int visibleRows = this.visibleRows();
		int count = targets.size();

		for (int row = 0; row < visibleRows; row++) {
			int actualRow = this.topRow + row;
			for (int column = 0; column < 2; column++) {
				int index = actualRow * 2 + column;
				if (index >= count) {
					break;
				}

				int cellX = listX + column * (columnW + COLUMN_GAP);
				int cellY = listY + row * ROW_HEIGHT + 1;
				boolean current = index == this.controller.selectedTargetIndex();
				boolean active = index == this.highlighted;
				if (current) {
					graphics.fill(cellX, cellY, cellX + columnW, cellY + ROW_HEIGHT - 2, 0xFF59451F);
					graphics.outline(cellX, cellY, columnW, ROW_HEIGHT - 2, 0xFFB99B62);
				} else if (active || index == hovered) {
					graphics.fill(cellX, cellY, cellX + columnW, cellY + ROW_HEIGHT - 2, 0xFF423326);
				}

				String name = UiText.fit(font, targets.get(index).name().getString(), columnW - 8);
				int color = current ? 0xFFFFE7B0 : index == hovered || active ? 0xFFFFFFFF : 0xFFE2D6C4;
				graphics.text(font, name, cellX + 4, cellY + 3, color, false);
			}
		}

		if (count == 0) {
			String empty = Component.translatable("fast_trading.target.empty").getString();
			graphics.text(font, empty, listX + (listW - font.width(empty)) / 2, listY + 10, 0xFFB8AD9A, false);
		}

		int maxTopRow = this.maxTopRow();
		if (maxTopRow > 0) {
			int trackX = panelX + panelW - 9;
			int trackY = listY + 2;
			int trackH = listH - 4;
			graphics.fill(trackX, trackY, trackX + 3, trackY + trackH, 0x55000000);
			int thumbH = Math.max(14, trackH * this.visibleRows() / Math.max(1, this.totalRows()));
			int thumbY = trackY + (trackH - thumbH) * this.topRow / maxTopRow;
			graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xFFB99B72);
		}
	}

	private void drawCloseButton(final GuiGraphicsExtractor graphics, final Font font, final int panelX, final int panelY, final int panelW) {
		int x = panelX + panelW - 19;
		int y = panelY + 5;
		boolean hovered = graphics.mouseX() >= x && graphics.mouseX() < x + 14 && graphics.mouseY() >= y && graphics.mouseY() < y + 14;
		graphics.fill(x, y, x + 14, y + 14, hovered ? 0xFF6A332C : 0xFF3A2921);
		graphics.outline(x, y, 14, 14, 0xFF8C7356);
		String close = "\u00d7";
		graphics.text(font, close, x + (14 - font.width(close)) / 2, y + 3, 0xFFFFFFFF, false);
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (!this.isActive()) {
			return false;
		}

		if (event.isLeftMouse()) {
			if (this.inCloseButton(event.x(), event.y())) {
				this.click();
				this.controller.closeModal();
				return true;
			}

			if (!this.inPanel(event.x(), event.y())) {
				this.click();
				this.controller.closeModal();
				return true;
			}

			int index = this.indexAt(event.x(), event.y());
			if (index >= 0) {
				this.click();
				this.controller.selectTarget(index);
				this.controller.closeModal();
			}
		}

		return true;
	}

	@Override
	public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
		if (!this.isActive()) {
			return false;
		}

		if (scrollY > 0.0) {
			this.topRow--;
		} else if (scrollY < 0.0) {
			this.topRow++;
		}

		this.clampTopRow();
		return true;
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (event.isEscape()) {
			this.click();
			this.controller.closeModal();
			return true;
		}

		int count = this.controller.targets().size();
		if (count == 0) {
			return true;
		}

		if (event.isLeft()) {
			this.moveHighlight(-1, count);
		} else if (event.isRight()) {
			this.moveHighlight(1, count);
		} else if (event.isUp()) {
			this.moveHighlight(-2, count);
		} else if (event.isDown()) {
			this.moveHighlight(2, count);
		} else if (event.key() == InputConstants.KEY_PAGEUP) {
			this.moveHighlight(-this.visibleRows() * 2, count);
		} else if (event.key() == InputConstants.KEY_PAGEDOWN) {
			this.moveHighlight(this.visibleRows() * 2, count);
		} else if (event.key() == InputConstants.KEY_HOME) {
			this.highlighted = 0;
			this.ensureHighlightedVisible();
		} else if (event.key() == InputConstants.KEY_END) {
			this.highlighted = count - 1;
			this.ensureHighlightedVisible();
		} else if (event.isSelection() && this.highlighted >= 0 && this.highlighted < count) {
			playButtonClickSound(Minecraft.getInstance().getSoundManager());
			this.controller.selectTarget(this.highlighted);
			this.controller.closeModal();
		}

		return true;
	}

	private void moveHighlight(final int delta, final int count) {
		int next = Math.max(0, Math.min(count - 1, this.highlighted + delta));
		if (next != this.highlighted) {
			this.highlighted = next;
			this.ensureHighlightedVisible();
		}
	}

	private void ensureHighlightedVisible() {
		int row = this.highlighted / 2;
		if (row < this.topRow) {
			this.topRow = row;
		}

		int visibleRows = this.visibleRows();
		if (row >= this.topRow + visibleRows) {
			this.topRow = row - visibleRows + 1;
		}

		this.clampTopRow();
	}

	private void click() {
		playButtonClickSound(Minecraft.getInstance().getSoundManager());
	}

	private void clampTopRow() {
		this.topRow = Math.max(0, Math.min(this.maxTopRow(), this.topRow));
	}

	private int panelWidth() {
		return Math.min(420, this.width - 24);
	}

	private int panelHeight() {
		return Math.min(260, this.height - 24);
	}

	private int panelX() {
		return (this.width - this.panelWidth()) / 2;
	}

	private int panelY() {
		return (this.height - this.panelHeight()) / 2;
	}

	private int listX() {
		return this.panelX() + PADDING;
	}

	private int listY() {
		return this.panelY() + 34;
	}

	private int listWidth() {
		return this.panelWidth() - PADDING * 2;
	}

	private int listHeight() {
		return Math.max(ROW_HEIGHT, this.panelHeight() - 44);
	}

	private int columnWidth() {
		return (this.listWidth() - COLUMN_GAP) / 2;
	}

	private int visibleRows() {
		return Math.max(1, this.listHeight() / ROW_HEIGHT);
	}

	private int totalRows() {
		return (this.controller.targets().size() + 1) / 2;
	}

	private int maxTopRow() {
		return Math.max(0, this.totalRows() - this.visibleRows());
	}

	private boolean inPanel(final double x, final double y) {
		return x >= this.panelX() && x < this.panelX() + this.panelWidth() && y >= this.panelY() && y < this.panelY() + this.panelHeight();
	}

	private boolean inCloseButton(final double x, final double y) {
		int closeX = this.panelX() + this.panelWidth() - 19;
		int closeY = this.panelY() + 5;
		return x >= closeX && x < closeX + 14 && y >= closeY && y < closeY + 14;
	}

	private int indexAt(final double mouseX, final double mouseY) {
		int listX = this.listX();
		int listY = this.listY();
		if (mouseX < listX || mouseX >= listX + this.listWidth() || mouseY < listY || mouseY >= listY + this.listHeight()) {
			return -1;
		}

		int row = (int)((mouseY - listY) / ROW_HEIGHT);
		int actualRow = this.topRow + row;
		int column = mouseX < listX + this.columnWidth() + COLUMN_GAP / 2.0 ? 0 : 1;
		int index = actualRow * 2 + column;
		return actualRow >= 0 && index < this.controller.targets().size() ? index : -1;
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, this.getMessage());
		output.add(NarratedElementType.HINT, Component.translatable("fast_trading.target.hint"));
	}
}
