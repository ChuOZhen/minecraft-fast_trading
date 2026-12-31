package com.xsdc.fasttrading.client;

import com.xsdc.fasttrading.FastTrading;
import com.xsdc.fasttrading.client.widget.DigitEditBox;
import com.xsdc.fasttrading.client.widget.FtLabel;
import com.xsdc.fasttrading.client.widget.PanelBackdrop;
import com.xsdc.fasttrading.client.widget.PreviewLevelHeader;
import com.xsdc.fasttrading.client.widget.PreviewTradeRow;
import com.xsdc.fasttrading.client.widget.TargetSelectOverlay;
import com.xsdc.fasttrading.client.widget.TopBarStatusWidget;
import com.xsdc.fasttrading.mixin.client.AbstractContainerScreenAccessor;
import com.xsdc.fasttrading.mixin.client.MerchantScreenAccessor;
import com.xsdc.fasttrading.mixin.client.ScrollableLayoutAccessor;
import com.xsdc.fasttrading.mixin.client.ScreenListsAccessor;
import com.xsdc.fasttrading.network.PreviewLevel;
import com.xsdc.fasttrading.network.PreviewPayload;
import com.xsdc.fasttrading.network.RefreshStatePayload;
import com.xsdc.fasttrading.network.RefreshStatus;
import com.xsdc.fasttrading.network.RequestStatePayload;
import com.xsdc.fasttrading.network.SelectionChangedPayload;
import com.xsdc.fasttrading.network.StartRefreshPayload;
import com.xsdc.fasttrading.network.StopRefreshPayload;
import com.xsdc.fasttrading.network.TogglePreviewPayload;
import com.xsdc.fasttrading.server.FastTradingServer;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.trading.MerchantOffer;
import org.jspecify.annotations.Nullable;

/**
 * Client-side state and controls for one open MerchantScreen.
 *
 * <p>The controls form a vanilla-styled header attached directly above the
 * original merchant window. The original texture, trade list geometry, labels
 * and slots are not moved or resized. Upgrade preview rows are appended to the
 * vanilla ScrollableLayout as grey, non-interactive trades grouped by future
 * librarian level.</p>
 */
public final class MerchantController {
	public static final int TOP_BAR_WIDTH = 276;
	public static final int TOP_BAR_HEIGHT = 36;
	private static final int COLLAPSED_BAR_WIDTH = 108;
	private static final int COLLAPSED_BAR_HEIGHT = 26;

	private final WeakReference<MerchantScreen> screenRef;
	private final List<AbstractWidget> widgets = new ArrayList<>();
	private final Button collapseButton;
	private final Button targetButton;
	private final Button levelDown;
	private final FtLabel levelLabel;
	private final Button levelUp;
	private final DigitEditBox priceBox;
	private final Button startButton;
	private final Button previewButton;
	private final TopBarStatusWidget barStatus;
	private final PanelBackdrop backdrop = new PanelBackdrop();

	private final List<TargetEntry> targetEntries = new ArrayList<>();
	private List<TargetEntry> targetsView = List.of();
	private @Nullable TargetEntry selectedTarget;
	private int selectedLevel;
	private String lastSelectionSignature = "";

	private @Nullable TargetSelectOverlay modal;
	private boolean previewExpanded;
	private @Nullable PreviewPayload preview;
	private boolean previewListRefreshPending;
	private boolean scrollToPreviewPending;

	private boolean stateKnown;
	private boolean canUse;
	private boolean librarian;
	private boolean unlocked;
	private boolean active;
	private boolean found;
	private int attempts;
	private RefreshStatus serverStatus = RefreshStatus.IDLE;
	private @Nullable RefreshStatus localStatus;
	private boolean pendingStart;
	private int pendingStartTicks;
	private int pollTicks;
	private boolean barCollapsed;

	public MerchantController(final MerchantScreen screen) {
		this.screenRef = new WeakReference<>(screen);
		Font font = screen.getFont();

		this.collapseButton = Button.builder(Component.literal("\u00ab"), button -> this.onCollapseButton()).bounds(0, 0, 16, 20).build();
		this.collapseButton.setTooltip(Tooltip.create(Component.translatable("fast_trading.tooltip.bar_collapse")));
		this.targetButton = Button.builder(Component.empty(), button -> this.onTargetButton()).bounds(0, 0, 70, 20).build();
		this.targetButton.setTooltip(Tooltip.create(Component.translatable("fast_trading.tooltip.target")));
		this.levelDown = Button.builder(Component.literal("<"), button -> this.onLevelDown()).bounds(0, 0, 18, 20).build();
		this.levelDown.setTooltip(Tooltip.create(Component.translatable("fast_trading.tooltip.level_down")));
		this.levelLabel = new FtLabel(0, 0, 22, 20, Component.empty(), 0xFFFFFFFF);
		this.levelLabel.setTooltip(Tooltip.create(Component.translatable("fast_trading.tooltip.level")));
		this.levelUp = Button.builder(Component.literal(">"), button -> this.onLevelUp()).bounds(0, 0, 18, 20).build();
		this.levelUp.setTooltip(Tooltip.create(Component.translatable("fast_trading.tooltip.level_up")));
		this.priceBox = new DigitEditBox(font, 0, 0, 30, 20, Component.translatable("fast_trading.price.narration"));
		this.priceBox.setMaxLength(2);
		this.priceBox.setBordered(true);
		this.priceBox.setValue("64");
		this.priceBox.setHint(Component.translatable("fast_trading.price.hint"));
		this.priceBox.setTooltip(Tooltip.create(Component.translatable("fast_trading.tooltip.price")));
		this.startButton = Button.builder(Component.translatable("fast_trading.start"), button -> this.onStartButton()).bounds(0, 0, 40, 20).build();
		this.startButton.setTooltip(Tooltip.create(Component.translatable("fast_trading.tooltip.start")));
		this.previewButton = Button.builder(Component.translatable("fast_trading.preview"), button -> this.onPreviewButton()).bounds(0, 0, 44, 20).build();
		this.previewButton.setTooltip(Tooltip.create(Component.translatable("fast_trading.tooltip.preview")));
		this.barStatus = new TopBarStatusWidget(0, 0, 264, 9);

		this.widgets.add(this.targetButton);
		this.widgets.add(this.levelDown);
		this.widgets.add(this.levelLabel);
		this.widgets.add(this.levelUp);
		this.widgets.add(this.priceBox);
		this.widgets.add(this.startButton);
		this.widgets.add(this.previewButton);
		this.widgets.add(this.barStatus);

		this.buildTargets();
		this.updateSelectionMessages();
		this.lastSelectionSignature = this.selectionSignature();
		this.priceBox.setResponder(this::onPriceChanged);
		this.refreshWidgets();
	}

	public List<TargetEntry> targets() {
		return this.targetsView;
	}

	public int selectedTargetIndex() {
		if (this.selectedTarget == null) {
			return -1;
		}

		for (int i = 0; i < this.targetEntries.size(); i++) {
			if (this.targetEntries.get(i).key().equals(this.selectedTarget.key())) {
				return i;
			}
		}

		return -1;
	}

	public void attachIfNeeded(final MerchantScreen screen) {
		ScreenListsAccessor lists = (ScreenListsAccessor)screen;
		if (!lists.fasttrading$children().contains(this.targetButton)) {
			this.addWidget(lists, this.collapseButton);
			for (AbstractWidget widget : this.widgets) {
				this.addWidget(lists, widget);
			}

			lists.fasttrading$renderables().add(0, this.backdrop);
		}

		int left = ((AbstractContainerScreenAccessor)screen).fasttrading$leftPos();
		int top = ((AbstractContainerScreenAccessor)screen).fasttrading$topPos();
		this.updatePositions(screen, left, top);
		this.applyVisibility();
	}

	public void onScreenLayoutChanged(final MerchantScreen screen) {
		int left = ((AbstractContainerScreenAccessor)screen).fasttrading$leftPos();
		int top = ((AbstractContainerScreenAccessor)screen).fasttrading$topPos();
		this.updatePositions(screen, left, top);
	}

	/**
	 * Called after vanilla MerchantScreen#tradesChanged has rebuilt the normal
	 * current-offer buttons. The preview rows are appended to that same
	 * ScrollableLayout content so they scroll and clip like vanilla trades.
	 */
	public void onTradeListRebuilt(final MerchantScreen screen) {
		this.onScreenLayoutChanged(screen);
		this.appendPreviewRows(screen);
	}

	public void tick() {
		MerchantScreen screen = this.screenRef.get();
		if (screen == null) {
			return;
		}

		if (this.pendingStart && --this.pendingStartTicks <= 0) {
			this.pendingStart = false;
			this.refreshWidgets();
		}

		if (++this.pollTicks >= 20) {
			this.pollTicks = 0;
			if (Minecraft.getInstance().gui.screen() == screen) {
				this.send(new RequestStatePayload(screen.getMenu().containerId));
			}
		}

		if (this.targetEntries.isEmpty()) {
			this.buildTargets();
			this.updateSelectionMessages();
			this.lastSelectionSignature = this.selectionSignature();
			this.refreshWidgets();
		}

		if (this.previewListRefreshPending) {
			this.previewListRefreshPending = false;
			if (Minecraft.getInstance().gui.screen() == screen) {
				ClientHooks.refreshTradeList(screen);
			}
		}
	}

	public void onState(final RefreshStatePayload payload) {
		MerchantScreen screen = this.screenRef.get();
		if (screen == null || screen.getMenu().containerId != payload.containerId()) {
			return;
		}

		this.stateKnown = true;
		this.canUse = payload.canUse();
		this.librarian = payload.librarian();
		this.unlocked = payload.unlocked();
		this.active = payload.active();
		this.found = payload.found();
		this.attempts = payload.attempts();
		this.serverStatus = payload.status();
		this.pendingStart = false;
		this.pendingStartTicks = 0;

		if (this.modal != null && (!payload.canUse() || !payload.librarian())) {
			this.closeModal();
		} else if (this.modal != null && payload.active()) {
			this.closeModal();
		}

		if (this.previewExpanded && (!payload.canUse() || !payload.librarian())) {
			this.previewExpanded = false;
			this.preview = null;
			this.scrollToPreviewPending = false;
			this.requestTradeListRefresh();
		}

		this.refreshWidgets();
	}

	public void onPreview(final PreviewPayload payload) {
		MerchantScreen screen = this.screenRef.get();
		if (screen == null || screen.getMenu().containerId != payload.containerId() || !this.previewExpanded) {
			return;
		}

		this.preview = payload;
		// During an active search the server sends the new preview immediately
		// before the merchant-offers packet. That packet makes vanilla rebuild
		// the list, so no separate rebuild is needed here.
		if (!this.active) {
			this.requestTradeListRefresh();
		}
	}

	public boolean handleModalKey(final KeyEvent event) {
		if (this.modal == null) {
			return false;
		}

		this.modal.keyPressed(event);
		return true;
	}

	/**
	 * Draws the target-picker modal after labels, slots and the carried item.
	 * Those vanilla layers are emitted after Screen's normal renderables in
	 * 26.4.1, so an ordinary widget would be drawn underneath them.
	 */
	public void renderTopLayer(final GuiGraphicsExtractor graphics) {
		if (this.modal != null) {
			this.modal.extractRenderState(graphics);
		}
	}

	public void selectTarget(final int index) {
		if (index < 0 || index >= this.targetEntries.size()) {
			return;
		}

		this.selectedTarget = this.targetEntries.get(index);
		this.selectedLevel = this.selectedTarget.maxLevel();
		this.localStatus = this.priceStatus();
		this.updateSelectionMessages();
		this.recordSelectionChange();
	}

	public void closeModal() {
		TargetSelectOverlay old = this.modal;
		if (old == null) {
			return;
		}

		this.modal = null;
		MerchantScreen screen = this.screenRef.get();
		if (screen != null) {
			ScreenListsAccessor lists = (ScreenListsAccessor)screen;
			lists.fasttrading$children().remove(old);
			lists.fasttrading$narratables().remove(old);
			if (screen.getFocused() == old) {
				screen.clearFocus();
			}
		}

		this.applyVisibility();
	}

	public boolean isExpanded() {
		return this.stateKnown && this.librarian;
	}

	private boolean canEditSelection() {
		return this.stateKnown && this.canUse && this.librarian && this.unlocked && !this.active && !this.pendingStart && this.modal == null;
	}

	private boolean canStartNow() {
		return this.stateKnown && this.canUse && this.librarian && this.unlocked && !this.active && !this.pendingStart && this.modal == null
			&& this.selectedTarget != null && this.priceStatus() == null;
	}

	private @Nullable RefreshStatus priceStatus() {
		int price = parseInt(this.priceBox.getValue());
		return price >= FastTradingServer.MIN_PRICE && price <= FastTradingServer.MAX_PRICE ? null : RefreshStatus.INVALID_PRICE;
	}

	private static int parseInt(final String value) {
		if (value == null || value.isEmpty() || value.length() > 2) {
			return -1;
		}

		try {
			return Integer.parseInt(value);
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private void onTargetButton() {
		if (!this.canEditSelection() || this.targetEntries.isEmpty() || this.modal != null) {
			return;
		}

		MerchantScreen screen = this.screenRef.get();
		if (screen == null) {
			return;
		}

		this.modal = new TargetSelectOverlay(this, screen.width, screen.height);
		ScreenListsAccessor lists = (ScreenListsAccessor)screen;
		lists.fasttrading$children().add(0, this.modal);
		lists.fasttrading$narratables().add(this.modal);
		screen.setFocused(this.modal);
		this.applyVisibility();
	}

	private void onLevelDown() {
		if (!this.canEditSelection() || this.selectedTarget == null) {
			return;
		}

		this.selectedLevel = Math.max(1, this.selectedLevel - 1);
		this.localStatus = this.priceStatus();
		this.updateSelectionMessages();
		this.recordSelectionChange();
	}

	private void onLevelUp() {
		if (!this.canEditSelection() || this.selectedTarget == null) {
			return;
		}

		this.selectedLevel = Math.min(this.selectedTarget.maxLevel(), this.selectedLevel + 1);
		this.localStatus = this.priceStatus();
		this.updateSelectionMessages();
		this.recordSelectionChange();
	}

	private void onPriceChanged(final String value) {
		if (!this.stateKnown) {
			return;
		}

		this.localStatus = this.priceStatus();
		this.recordSelectionChange();
	}

	private void onStartButton() {
		MerchantScreen screen = this.screenRef.get();
		if (screen == null) {
			return;
		}

		if (this.active) {
			this.send(new StopRefreshPayload(screen.getMenu().containerId));
			return;
		}

		if (!this.canStartNow() || this.selectedTarget == null) {
			if (this.priceStatus() != null) {
				this.localStatus = RefreshStatus.INVALID_PRICE;
				this.refreshWidgets();
			}

			return;
		}

		int maxEmeralds = parseInt(this.priceBox.getValue());
		this.localStatus = null;
		this.pendingStart = true;
		this.pendingStartTicks = 20;
		this.found = false;
		this.attempts = 0;
		this.serverStatus = RefreshStatus.ACTIVE;
		this.refreshWidgets();
		this.send(
			new StartRefreshPayload(
				screen.getMenu().containerId,
				this.selectedTarget.key().identifier(),
				Math.clamp(this.selectedLevel, 1, this.selectedTarget.maxLevel()),
				maxEmeralds
			)
		);
	}

	private void onPreviewButton() {
		if (!this.stateKnown || !this.canUse || !this.librarian || this.modal != null) {
			return;
		}

		MerchantScreen screen = this.screenRef.get();
		if (screen == null) {
			return;
		}

		this.previewExpanded = !this.previewExpanded;
		if (this.previewExpanded) {
			this.preview = null;
			this.scrollToPreviewPending = true;
			this.send(new TogglePreviewPayload(screen.getMenu().containerId, true));
		} else {
			this.preview = null;
			this.scrollToPreviewPending = false;
			this.send(new TogglePreviewPayload(screen.getMenu().containerId, false));
			this.requestTradeListRefresh();
		}

		this.refreshWidgets();
	}

	private void onCollapseButton() {
		if (!this.isExpanded() || this.modal != null) {
			return;
		}

		MerchantScreen screen = this.screenRef.get();
		if (screen == null) {
			return;
		}

		if (this.barCollapsed) {
			this.barCollapsed = false;
		} else {
			int containerId = screen.getMenu().containerId;
			boolean hadPreview = this.previewExpanded;
			boolean shouldStop = this.active || this.pendingStart || this.serverStatus == RefreshStatus.ACTIVE;
			this.barCollapsed = true;
			this.previewExpanded = false;
			this.preview = null;
			this.scrollToPreviewPending = false;
			this.pendingStart = false;
			this.pendingStartTicks = 0;

			if (hadPreview) {
				this.send(new TogglePreviewPayload(containerId, false));
				this.requestTradeListRefresh();
			}

			// Do not keep an automatic refresh running while its Stop button is
			// hidden. A stop sent after an in-flight start is processed in order
			// by the server.
			if (shouldStop) {
				this.send(new StopRefreshPayload(containerId));
			}
		}

		int left = ((AbstractContainerScreenAccessor)screen).fasttrading$leftPos();
		int top = ((AbstractContainerScreenAccessor)screen).fasttrading$topPos();
		this.updatePositions(screen, left, top);
		this.refreshWidgets();
	}

	private void recordSelectionChange() {
		String signature = this.selectionSignature();
		if (signature.equals(this.lastSelectionSignature)) {
			this.refreshWidgets();
			return;
		}

		this.lastSelectionSignature = signature;
		if (!this.active) {
			this.found = false;
			this.attempts = 0;
			this.pendingStart = false;
			this.serverStatus = RefreshStatus.IDLE;
			MerchantScreen screen = this.screenRef.get();
			if (this.stateKnown && screen != null) {
				this.send(new SelectionChangedPayload(screen.getMenu().containerId));
			}
		}

		this.refreshWidgets();
	}

	private String selectionSignature() {
		String target = this.selectedTarget == null ? "<none>" : this.selectedTarget.key().identifier().toString();
		return target + "|" + this.selectedLevel + "|" + this.priceBox.getValue();
	}

	private void buildTargets() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return;
		}

		TargetEntry previous = this.selectedTarget;
		Identifier previousId = previous == null ? null : previous.key().identifier();
		List<TargetEntry> entries = new ArrayList<>();
		try {
			for (Holder<Enchantment> holder : minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(EnchantmentTags.TRADEABLE)) {
				Optional<ResourceKey<Enchantment>> key = holder.unwrapKey();
				if (key.isEmpty()) {
					continue;
				}

				Enchantment enchantment = holder.value();
				entries.add(new TargetEntry(key.get(), holder, enchantment.description(), Math.max(1, enchantment.getMaxLevel())));
			}
		} catch (RuntimeException e) {
			FastTrading.LOGGER.warn("Could not read tradeable enchantments for the Fast Trading UI", e);
			return;
		}

		entries.sort(Comparator.comparing(entry -> entry.name().getString(), String.CASE_INSENSITIVE_ORDER));
		this.targetEntries.clear();
		this.targetEntries.addAll(entries);
		this.targetsView = List.copyOf(entries);

		TargetEntry next = null;
		if (previousId != null) {
			for (TargetEntry entry : entries) {
				if (entry.key().identifier().equals(previousId)) {
					next = entry;
					break;
				}
			}
		}

		if (next == null) {
			for (TargetEntry entry : entries) {
				if (entry.key().identifier().equals(Identifier.withDefaultNamespace("mending"))) {
					next = entry;
					break;
				}
			}
		}

		if (next == null && !entries.isEmpty()) {
			next = entries.getFirst();
		}

		this.selectedTarget = next;
		if (next == null) {
			this.selectedLevel = 1;
		} else if (previous == null || !previous.key().equals(next.key())) {
			this.selectedLevel = next.maxLevel();
		} else {
			this.selectedLevel = Math.clamp(this.selectedLevel, 1, next.maxLevel());
		}
	}

	private void updateSelectionMessages() {
		if (this.selectedTarget == null) {
			this.targetButton.setMessage(Component.translatable("fast_trading.target.none"));
			this.levelLabel.setMessage(Component.literal("-"));
		} else {
			this.targetButton.setMessage(Component.translatable("fast_trading.target", this.selectedTarget.name()));
			this.levelLabel.setMessage(Component.literal("Lv." + this.selectedLevel));
		}
	}

	private void refreshWidgets() {
		this.applyVisibility();
		this.updateSelectionMessages();
		this.collapseButton.setMessage(this.barCollapsed ? Component.translatable("fast_trading.bar.tab") : Component.literal("\u00ab"));
		this.collapseButton.setTooltip(
			Tooltip.create(Component.translatable(this.barCollapsed ? "fast_trading.tooltip.bar_expand" : "fast_trading.tooltip.bar_collapse"))
		);

		boolean editable = this.canEditSelection();
		this.targetButton.active = editable && !this.targetEntries.isEmpty();
		this.levelDown.active = editable && this.selectedTarget != null && this.selectedLevel > 1;
		this.levelUp.active = editable && this.selectedTarget != null && this.selectedLevel < this.selectedTarget.maxLevel();
		this.priceBox.setEditable(editable);
		this.priceBox.active = editable;

		this.startButton.active = this.stateKnown && this.canUse && this.librarian && !this.pendingStart && (this.active || this.canStartNow());
		this.startButton.setMessage(Component.translatable(this.active ? "fast_trading.stop" : "fast_trading.start"));
		this.startButton.setTooltip(
			Tooltip.create(Component.translatable(this.active ? "fast_trading.tooltip.stop" : "fast_trading.tooltip.start"))
		);
		this.previewButton.active = this.stateKnown && this.canUse && this.librarian;
		this.previewButton.setMessage(Component.translatable(this.previewExpanded ? "fast_trading.preview.hide" : "fast_trading.preview"));
		this.previewButton.setTooltip(
			Tooltip.create(Component.translatable(this.previewExpanded ? "fast_trading.tooltip.preview_hide" : "fast_trading.tooltip.preview"))
		);

		StatusDisplay display = this.statusDisplay();
		this.barStatus.setLines(
			Component.translatable("fast_trading.count", this.stateKnown ? this.attempts : 0), display.message(), display.color()
		);
	}

	private void applyVisibility() {
		boolean uiVisible = this.isExpanded() && this.modal == null;
		this.collapseButton.setVisible(uiVisible);
		this.collapseButton.active = uiVisible;
		boolean contentVisible = uiVisible && !this.barCollapsed;
		for (AbstractWidget widget : this.widgets) {
			widget.setVisible(contentVisible);
		}

		this.backdrop.setVisible(uiVisible);
	}

	private StatusDisplay statusDisplay() {
		if (!this.stateKnown) {
			return new StatusDisplay(Component.translatable("fast_trading.status.loading"), 0xFF5A5A5A);
		}

		if (this.pendingStart && this.canUse && this.librarian && this.unlocked) {
			return new StatusDisplay(Component.translatable("fast_trading.status.pending"), 0xFF6B4A00);
		}

		RefreshStatus status = this.effectiveStatus();
		int color = switch (status) {
			case FOUND -> 0xFF1E6B1E;
			case ACTIVE -> 0xFF0B5570;
			case IDLE, STOPPED -> 0xFF404040;
			case NO_PERMISSION, NOT_LIBRARIAN, LOCKED_TRADED, MENU_UNAVAILABLE -> 0xFF6B3A08;
			case INVALID_TARGET, INVALID_PRICE, ERROR -> 0xFF9A1B1B;
		};
		return new StatusDisplay(
			Component.translatable("fast_trading.status." + status.name().toLowerCase(Locale.ROOT)), color
		);
	}

	private RefreshStatus effectiveStatus() {
		if (!this.stateKnown) {
			return RefreshStatus.IDLE;
		}

		if (!this.canUse) {
			return RefreshStatus.NO_PERMISSION;
		}

		if (!this.librarian) {
			return RefreshStatus.NOT_LIBRARIAN;
		}

		if (!this.unlocked) {
			return RefreshStatus.LOCKED_TRADED;
		}

		if (this.localStatus != null) {
			return this.localStatus;
		}

		if (this.active) {
			return RefreshStatus.ACTIVE;
		}

		if (this.found) {
			return RefreshStatus.FOUND;
		}

		return this.serverStatus;
	}

	private void requestTradeListRefresh() {
		this.previewListRefreshPending = true;
	}

	private void appendPreviewRows(final MerchantScreen screen) {
		if (!this.previewExpanded || this.preview == null) {
			return;
		}

		ScrollableLayout tradeArea = ((MerchantScreenAccessor)screen).fasttrading$getTradeArea();
		if (tradeArea == null) {
			return;
		}

		Layout content = ((ScrollableLayoutAccessor)tradeArea).fasttrading$getContent();
		if (!(content instanceof LinearLayout layout)) {
			return;
		}

		PreviewLevelHeader firstPreview = null;
		for (PreviewLevel previewLevel : this.preview.levels()) {
			if (previewLevel.level() <= this.preview.currentLevel() || previewLevel.offers().isEmpty()) {
				continue;
			}

			PreviewLevelHeader header = new PreviewLevelHeader(previewLevel.level());
			layout.addChild(header);
			if (firstPreview == null) {
				firstPreview = header;
			}

			for (MerchantOffer offer : previewLevel.offers()) {
				layout.addChild(new PreviewTradeRow(offer, previewLevel.level()));
			}
		}

		if (firstPreview == null) {
			if (this.scrollToPreviewPending) {
				this.scrollToPreviewPending = false;
			}

			return;
		}

		// Adding children changes the content height; arrange again so the
		// ScrollableLayout container refreshes its children, scissor extent,
		// scrollbar and maximum scroll amount.
		tradeArea.arrangeElements();
		if (this.scrollToPreviewPending) {
			double currentScroll = tradeArea.getScrollAmount();
			double targetScroll = currentScroll + (firstPreview.getY() - tradeArea.getY());
			tradeArea.setScrollAmount(Math.max(0.0, targetScroll));
			this.scrollToPreviewPending = false;
		}
	}

	private void updatePositions(final MerchantScreen screen, final int left, final int top) {
		if (this.barCollapsed) {
			int barY = Math.max(0, top - COLLAPSED_BAR_HEIGHT);
			this.collapseButton.setWidth(COLLAPSED_BAR_WIDTH - 8);
			this.collapseButton.setPosition(left + 4, barY + 3);
			this.backdrop.setBounds(left, barY, COLLAPSED_BAR_WIDTH, COLLAPSED_BAR_HEIGHT);
		} else {
			int barY = Math.max(0, top - TOP_BAR_HEIGHT);
			int rowY = barY + 3;
			this.collapseButton.setWidth(16);
			this.collapseButton.setPosition(left + 4, rowY);
			this.targetButton.setPosition(left + 22, rowY);
			this.levelDown.setPosition(left + 94, rowY);
			this.levelLabel.setPosition(left + 112, rowY);
			this.levelUp.setPosition(left + 134, rowY);
			this.priceBox.setPosition(left + 154, rowY);
			this.startButton.setPosition(left + 186, rowY);
			this.previewButton.setPosition(left + 228, rowY);
			this.barStatus.setPosition(left + 6, barY + 24);
			this.backdrop.setBounds(left, barY, TOP_BAR_WIDTH, TOP_BAR_HEIGHT);
		}

		if (this.modal != null) {
			this.modal.setScreenSize(screen.width, screen.height);
		}
	}

	private void addWidget(final ScreenListsAccessor lists, final AbstractWidget widget) {
		lists.fasttrading$children().add(widget);
		lists.fasttrading$narratables().add(widget);
		lists.fasttrading$renderables().add(widget);
	}

	private void send(final CustomPacketPayload payload) {
		MerchantScreen screen = this.screenRef.get();
		if (screen != null && Minecraft.getInstance().gui.screen() == screen) {
			ClientPlayNetworking.send(payload);
		}
	}

	public record TargetEntry(ResourceKey<Enchantment> key, Holder<Enchantment> holder, Component name, int maxLevel) {
	}

	private record StatusDisplay(Component message, int color) {
	}
}
