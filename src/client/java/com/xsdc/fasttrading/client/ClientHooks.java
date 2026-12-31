package com.xsdc.fasttrading.client;

import com.xsdc.fasttrading.mixin.client.MerchantScreenAccessor;
import com.xsdc.fasttrading.network.PreviewPayload;
import com.xsdc.fasttrading.network.RefreshStatePayload;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.input.KeyEvent;
import org.jspecify.annotations.Nullable;

/**
 * Glue between screen mixins, the widget controller and network handlers.
 */
public final class ClientHooks {
	private static final Map<MerchantScreen, MerchantController> CONTROLLERS = new WeakHashMap<>();

	private ClientHooks() {
	}

	public static void ensureAttached(final MerchantScreen screen) {
		MerchantController controller = CONTROLLERS.get(screen);
		if (controller == null) {
			controller = new MerchantController(screen);
			CONTROLLERS.put(screen, controller);
		}

		controller.attachIfNeeded(screen);
	}

	public static @Nullable MerchantController controllerFor(final MerchantScreen screen) {
		return CONTROLLERS.get(screen);
	}

	public static void onScreenLayout(final MerchantScreen screen) {
		MerchantController controller = CONTROLLERS.get(screen);
		if (controller != null) {
			controller.onScreenLayoutChanged(screen);
		}
	}

	/**
	 * Re-runs vanilla's trade-list builder. It is only called from the client
	 * tick after the controller state changed, never from Screen's mouse/key
	 * dispatch, so mutating the Screen widget lists here is safe.
	 */
	public static void refreshTradeList(final MerchantScreen screen) {
		((MerchantScreenAccessor)screen).fasttrading$tradesChanged();
	}

	public static boolean handleModalKey(final MerchantScreen screen, final KeyEvent event) {
		MerchantController controller = CONTROLLERS.get(screen);
		return controller != null && controller.handleModalKey(event);
	}

	public static void renderTopLayer(final MerchantScreen screen, final GuiGraphicsExtractor graphics) {
		MerchantController controller = CONTROLLERS.get(screen);
		if (controller != null) {
			controller.renderTopLayer(graphics);
		}
	}

	public static void handleState(final RefreshStatePayload payload) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.gui.screen() instanceof MerchantScreen screen && screen.getMenu().containerId == payload.containerId()) {
			MerchantController controller = CONTROLLERS.get(screen);
			if (controller == null) {
				ensureAttached(screen);
				controller = CONTROLLERS.get(screen);
			}

			if (controller != null) {
				controller.onState(payload);
			}
		}
	}

	public static void handlePreview(final PreviewPayload payload) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.gui.screen() instanceof MerchantScreen screen && screen.getMenu().containerId == payload.containerId()) {
			MerchantController controller = CONTROLLERS.get(screen);
			if (controller != null) {
				controller.onPreview(payload);
			}
		}
	}

	public static void tick() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.gui.screen() instanceof MerchantScreen screen) {
			MerchantController controller = CONTROLLERS.get(screen);
			if (controller != null) {
				controller.tick();
			}
		}
	}
}
