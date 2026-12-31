package com.xsdc.fasttrading.server;

import com.mojang.brigadier.CommandDispatcher;
import com.xsdc.fasttrading.FastTrading;
import com.xsdc.fasttrading.config.FastTradingConfig;
import com.xsdc.fasttrading.mixin.AbstractVillagerInvoker;
import com.xsdc.fasttrading.mixin.MerchantMenuAccessor;
import com.xsdc.fasttrading.mixin.VillagerInvoker;
import com.xsdc.fasttrading.network.PreviewLevel;
import com.xsdc.fasttrading.network.PreviewPayload;
import com.xsdc.fasttrading.network.RefreshStatePayload;
import com.xsdc.fasttrading.network.RefreshStatus;
import com.xsdc.fasttrading.network.RequestStatePayload;
import com.xsdc.fasttrading.network.SelectionChangedPayload;
import com.xsdc.fasttrading.network.StartRefreshPayload;
import com.xsdc.fasttrading.network.StopRefreshPayload;
import com.xsdc.fasttrading.network.TogglePreviewPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.TradeSet;
import org.jspecify.annotations.Nullable;

/**
 * Server-side authority for Fast Trading.
 *
 * <p>One search session exists per player with an open merchant screen. Each
 * server tick an active session generates a fresh level trade set and replaces
 * the librarian's current offers. At the same time, the offers that each future
 * level will add are generated and pinned. The vanilla career-increase method
 * is redirected to those pinned offers, so what the player saw in the preview
 * is exactly what is unlocked later (prices are recalculated with the usual
 * reputation/Hero of the Village discounts at that moment).</p>
 *
 * <p>Pinned offers live in memory for the current server session. They are
 * dropped on a server restart, profession change or villager death; opening
 * the preview again generates a fresh set of pins.</p>
 */
public final class FastTradingServer {
	public static final int MAX_LEVEL = 5;
	public static final int MIN_PRICE = 1;
	public static final int MAX_PRICE = 64;

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	private static final Map<UUID, PinnedTrades> PINS = new HashMap<>();

	private FastTradingServer() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(RefreshStatePayload.TYPE, RefreshStatePayload.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PreviewPayload.TYPE, PreviewPayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RequestStatePayload.TYPE, RequestStatePayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StartRefreshPayload.TYPE, StartRefreshPayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StopRefreshPayload.TYPE, StopRefreshPayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TogglePreviewPayload.TYPE, TogglePreviewPayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SelectionChangedPayload.TYPE, SelectionChangedPayload.STREAM_CODEC);

		ServerPlayNetworking.registerGlobalReceiver(
			RequestStatePayload.TYPE, (payload, context) -> context.server().execute(() -> handleRequestState(context.player(), payload))
		);
		ServerPlayNetworking.registerGlobalReceiver(
			StartRefreshPayload.TYPE, (payload, context) -> context.server().execute(() -> handleStart(context.player(), payload))
		);
		ServerPlayNetworking.registerGlobalReceiver(
			StopRefreshPayload.TYPE, (payload, context) -> context.server().execute(() -> handleStop(context.player(), payload))
		);
		ServerPlayNetworking.registerGlobalReceiver(
			TogglePreviewPayload.TYPE, (payload, context) -> context.server().execute(() -> handleTogglePreview(context.player(), payload))
		);
		ServerPlayNetworking.registerGlobalReceiver(
			SelectionChangedPayload.TYPE, (payload, context) -> context.server().execute(() -> handleSelectionChanged(context.player(), payload))
		);

		ServerTickEvents.END_SERVER_TICK.register(FastTradingServer::onEndTick);
		ServerLifecycleEvents.SERVER_STARTING.register(server -> FastTradingConfig.load());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clearRuntimeState());
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
	}

	private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
			Commands.literal("fasttrading")
				.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
				.then(
					Commands.literal("reload")
						.executes(context -> {
							FastTradingConfig.load();
							context.getSource()
								.sendSuccess(
									() -> Component.translatable("commands.fast_trading.reloaded", Boolean.toString(FastTradingConfig.allowNonOp())),
									true
								);
							return 1;
						})
				)
		);

	}

	private static void handleRequestState(ServerPlayer player, RequestStatePayload payload) {
		int containerId = payload.containerId();
		UUID playerId = player.getUUID();
		Session session = SESSIONS.get(playerId);

		if (session != null && session.containerId != containerId) {
			SESSIONS.remove(playerId);
			session = null;
		}

		MerchantMenu menu = getMenu(player, containerId);
		Villager villager = menu == null ? null : getVillager(menu, player);
		if (villager == null || !isLibrarian(villager)) {
			if (session != null) {
				SESSIONS.remove(playerId);
			}

			sendState(player, containerId);
			return;
		}

		if (session == null) {
			session = getOrCreateSession(player, containerId, villager);
		}

		if (!isAllowed(player)) {
			session.active = false;
			session.found = false;
			session.previewOpen = false;
			session.attempts = 0;
			session.storedStatus = RefreshStatus.IDLE;
		}

		sendState(player, containerId);
	}

	private static void handleStart(ServerPlayer player, StartRefreshPayload payload) {
		int containerId = payload.containerId();
		UUID playerId = player.getUUID();

		if (!isAllowed(player)) {
			Session denied = SESSIONS.get(playerId);
			if (denied != null) {
				denied.active = false;
				denied.found = false;
				denied.previewOpen = false;
				denied.attempts = 0;
				denied.storedStatus = RefreshStatus.IDLE;
			}

			sendState(player, containerId);
			return;
		}

		MerchantMenu menu = getMenu(player, containerId);
		Villager villager = menu == null ? null : getVillager(menu, player);
		if (villager == null || !isLibrarian(villager)) {
			SESSIONS.remove(playerId);
			sendState(player, containerId);
			return;
		}

		Session session = getOrCreateSession(player, containerId, villager);
		if (session.active) {
			sendState(player, containerId);
			return;
		}

		session.found = false;
		session.attempts = 0;
		session.storedStatus = RefreshStatus.IDLE;

		if (!isNeverTraded(villager)) {
			sendState(player, containerId);
			return;
		}

		Holder.Reference<Enchantment> holder = villager.level()
			.registryAccess()
			.lookupOrThrow(Registries.ENCHANTMENT)
			.get(payload.enchantmentId())
			.orElse(null);
		if (holder == null
			|| !holder.is(EnchantmentTags.TRADEABLE)
			|| payload.enchantmentLevel() < 1
			|| payload.enchantmentLevel() > holder.value().getMaxLevel()) {
			session.storedStatus = RefreshStatus.INVALID_TARGET;
			sendState(player, containerId);
			return;
		}

		if (payload.maxEmeralds() < MIN_PRICE || payload.maxEmeralds() > MAX_PRICE) {
			session.storedStatus = RefreshStatus.INVALID_PRICE;
			sendState(player, containerId);
			return;
		}

		ResourceKey<Enchantment> enchantmentKey = holder.unwrapKey().orElseThrow();
		session.targetEnchantment = enchantmentKey;
		session.targetLevel = payload.enchantmentLevel();
		session.maxEmeralds = payload.maxEmeralds();

		// If the offers that are already on screen match, do not spend a reroll.
		if (matches(villager.getOffers(), enchantmentKey, session.targetLevel, session.maxEmeralds)) {
			session.active = false;
			session.found = true;
			session.attempts = 0;
			session.storedStatus = RefreshStatus.FOUND;
			sendState(player, containerId);
			return;
		}

		session.active = true;
		session.found = false;
		session.storedStatus = RefreshStatus.ACTIVE;
		sendState(player, containerId);
	}

	private static void handleStop(ServerPlayer player, StopRefreshPayload payload) {
		Session session = SESSIONS.get(player.getUUID());
		if (session != null && session.containerId == payload.containerId() && session.active) {
			session.active = false;
			session.storedStatus = RefreshStatus.STOPPED;
		}

		sendState(player, payload.containerId());
	}

	private static void handleSelectionChanged(ServerPlayer player, SelectionChangedPayload payload) {
		Session session = SESSIONS.get(player.getUUID());
		if (session != null && session.containerId == payload.containerId() && !session.active) {
			session.found = false;
			session.attempts = 0;
			session.storedStatus = RefreshStatus.IDLE;
		}

		sendState(player, payload.containerId());
	}

	private static void handleTogglePreview(ServerPlayer player, TogglePreviewPayload payload) {
		int containerId = payload.containerId();
		UUID playerId = player.getUUID();
		Session session = SESSIONS.get(playerId);

		if (!payload.open()) {
			if (session != null && session.containerId == containerId) {
				session.previewOpen = false;
			}

			return;
		}

		if (!isAllowed(player)) {
			if (session != null) {
				session.active = false;
				session.found = false;
				session.previewOpen = false;
				session.attempts = 0;
				session.storedStatus = RefreshStatus.IDLE;
			}

			sendState(player, containerId);
			return;
		}

		MerchantMenu menu = getMenu(player, containerId);
		Villager villager = menu == null ? null : getVillager(menu, player);
		if (villager == null || !isLibrarian(villager)) {
			if (session != null && session.containerId == containerId) {
				SESSIONS.remove(playerId);
			}

			sendState(player, containerId);
			return;
		}

		Session activeSession = getOrCreateSession(player, containerId, villager);
		activeSession.previewOpen = true;
		ensurePreviewPins(villager, player);
		sendPreview(player, activeSession, villager);
	}

	private static void onEndTick(MinecraftServer server) {
		if (SESSIONS.isEmpty()) {
			return;
		}

		Iterator<Map.Entry<UUID, Session>> iterator = SESSIONS.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<UUID, Session> entry = iterator.next();
			Session session = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(session.playerId);
			if (player == null) {
				iterator.remove();
				continue;
			}

			MerchantMenu menu = getMenu(player, session.containerId);
			Villager villager = menu == null ? null : getVillager(menu, player);
			if (villager == null || !session.villagerUuid.equals(villager.getUUID())) {
				iterator.remove();
				continue;
			}

			if (!isAllowed(player)) {
				if (session.active || session.found || session.previewOpen) {
					session.active = false;
					session.found = false;
					session.previewOpen = false;
					session.attempts = 0;
					session.storedStatus = RefreshStatus.IDLE;
					sendState(player, session.containerId);
				}

				continue;
			}

			if (!isLibrarian(villager)) {
				PINS.remove(villager.getUUID());
				iterator.remove();
				sendState(player, session.containerId);
				continue;
			}

			if (session.active) {
				if (!isNeverTraded(villager)) {
					session.active = false;
					session.found = false;
					session.storedStatus = RefreshStatus.IDLE;
					sendState(player, session.containerId);
					if (session.previewOpen) {
						ensurePreviewPins(villager, player);
						sendPreview(player, session, villager);
					}
					continue;
				}

				try {
					rollOnce(player, villager, session);
				} catch (RuntimeException e) {
					FastTrading.LOGGER.error("Fast Trading refresh failed for player {} and villager {}", player.getUUID(), villager.getUUID(), e);
					session.active = false;
					session.found = false;
					session.storedStatus = RefreshStatus.ERROR;
					sendState(player, session.containerId);
					if (session.previewOpen) {
						sendPreview(player, session, villager);
					}
				}

				continue;
			}

			if (!isNeverTraded(villager) && session.found) {
				session.found = false;
				session.attempts = 0;
				session.storedStatus = RefreshStatus.IDLE;
				sendState(player, session.containerId);
			}

			if (session.previewOpen && session.previewLevel != villager.getVillagerData().level()) {
				ensurePreviewPins(villager, player);
				sendPreview(player, session, villager);
				sendState(player, session.containerId);
			}
		}
	}

	private static void rollOnce(ServerPlayer player, Villager villager, Session session) {
		int level = villager.getVillagerData().level();
		MerchantOffers fresh = generateOffers(villager, level);

		// The current-level offers and all future-level previews are rerolled
		// together on every attempt.
		regeneratePins(villager, player);

		// Send the new preview before the merchant-offers packet. The client
		// rebuilds its trade list when that offer packet arrives, and this order
		// lets the same rebuild pick up the newly rolled preview rows.
		if (session.previewOpen) {
			sendPreview(player, session, villager);
		}

		villager.setOffers(fresh);
		((VillagerInvoker)villager).fasttrading$updateSpecialPrices(player);

		session.attempts = session.attempts == Integer.MAX_VALUE ? Integer.MAX_VALUE : session.attempts + 1;

		boolean found = matches(fresh, session.targetEnchantment, session.targetLevel, session.maxEmeralds);
		if (found) {
			session.active = false;
			session.found = true;
			session.storedStatus = RefreshStatus.FOUND;
		} else {
			session.storedStatus = RefreshStatus.ACTIVE;
		}

		sendState(player, session.containerId);
	}

	private static void ensurePreviewPins(Villager villager, ServerPlayer player) {
		int currentLevel = villager.getVillagerData().level();
		UUID villagerId = villager.getUUID();
		PinnedTrades pins = PINS.computeIfAbsent(villagerId, ignored -> new PinnedTrades());
		pins.offers.keySet().removeIf(level -> level <= currentLevel);

		for (int level = currentLevel + 1; level <= MAX_LEVEL; level++) {
			if (!pins.offers.containsKey(level)) {
				MerchantOffers offers = generateOffers(villager, level);
				applySpecialPrices(villager, player, offers);
				pins.offers.put(level, offers);
			}
		}

		if (pins.offers.isEmpty()) {
			PINS.remove(villagerId);
		}
	}

	private static void regeneratePins(Villager villager, ServerPlayer player) {
		int currentLevel = villager.getVillagerData().level();
		PinnedTrades pins = new PinnedTrades();

		for (int level = currentLevel + 1; level <= MAX_LEVEL; level++) {
			MerchantOffers offers = generateOffers(villager, level);
			applySpecialPrices(villager, player, offers);
			pins.offers.put(level, offers);
		}

		if (pins.offers.isEmpty()) {
			PINS.remove(villager.getUUID());
		} else {
			PINS.put(villager.getUUID(), pins);
		}
	}

	/**
	 * Called by the Villager mixin at the head of {@code increaseMerchantCareer}.
	 * If a pin exists for the next level, it becomes that level's unlocks exactly
	 * as the preview showed. Otherwise the vanilla path runs untouched.
	 */
	public static boolean tryApplyPinnedLevelUp(Villager villager) {
		if (!(villager.level() instanceof ServerLevel)) {
			return false;
		}

		int currentLevel = villager.getVillagerData().level();
		if (currentLevel >= MAX_LEVEL) {
			return false;
		}

		int nextLevel = currentLevel + 1;
		UUID villagerId = villager.getUUID();
		PinnedTrades pins = PINS.get(villagerId);
		if (pins == null) {
			return false;
		}

		MerchantOffers pinned = pins.offers.remove(nextLevel);
		if (pinned == null) {
			return false;
		}

		pins.offers.keySet().removeIf(level -> level <= nextLevel);
		if (pins.offers.isEmpty()) {
			PINS.remove(villagerId);
		}

		villager.setVillagerData(villager.getVillagerData().withLevel(nextLevel));
		// Vanilla appends the new level's trades to the existing list, keeping
		// lower-level offers (and their used counts) intact.
		villager.getOffers().addAll(pinned);

		Player tradingPlayer = villager.getTradingPlayer();
		if (tradingPlayer != null) {
			((VillagerInvoker)villager).fasttrading$updateSpecialPrices(tradingPlayer);
		}

		return true;
	}

	public static void onVillagerProfessionChange(Villager villager) {
		dropVillagerState(villager);
	}

	public static void onVillagerRemoved(Villager villager) {
		dropVillagerState(villager);
	}

	private static void dropVillagerState(Villager villager) {
		PINS.remove(villager.getUUID());
		UUID villagerUuid = villager.getUUID();
		SESSIONS.values().removeIf(session -> session.villagerUuid.equals(villagerUuid));
	}

	/**
	 * Called by the MerchantMenu mixin. The library is intentionally free of
	 * server-only types so that this is harmless on the integrated client.
	 */
	public static void onMerchantMenuClosed(Player player) {
		SESSIONS.remove(player.getUUID());
	}

	private static void clearRuntimeState() {
		SESSIONS.clear();
		PINS.clear();
	}

	private static @Nullable MerchantMenu getMenu(ServerPlayer player, int containerId) {
		return player.containerMenu instanceof MerchantMenu menu && menu.containerId == containerId ? menu : null;
	}

	private static @Nullable Villager getVillager(MerchantMenu menu, ServerPlayer player) {
		Merchant trader = ((MerchantMenuAccessor)menu).fasttrading$getTrader();
		if (trader instanceof Villager villager && villager.isAlive() && villager.getTradingPlayer() == player) {
			return villager;
		}

		return null;
	}

	private static boolean isAllowed(ServerPlayer player) {
		if (FastTradingConfig.allowNonOp()) {
			return true;
		}

		if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
			return true;
		}

		MinecraftServer server = ((ServerLevel)player.level()).getServer();
		return server != null && server.isSingleplayerOwner(player.nameAndId());
	}

	private static boolean isLibrarian(Villager villager) {
		return villager.getVillagerData().profession().is(VillagerProfession.LIBRARIAN);
	}

	/**
	 * The player-facing eligibility rule: the librarian must never have completed
	 * a trade with any player. The current offers are included so an admin-reset
	 * XP counter cannot bypass the check while used offers remain.
	 */
	private static boolean isNeverTraded(Villager villager) {
		if (!isLibrarian(villager) || villager.getVillagerData().level() != 1 || villager.getVillagerXp() != 0) {
			return false;
		}

		for (MerchantOffer offer : villager.getOffers()) {
			if (offer.getUses() > 0) {
				return false;
			}
		}

		return true;
	}

	private static MerchantOffers generateOffers(Villager villager, int tradeLevel) {
		VillagerProfession profession = villager.getVillagerData().profession().value();
		ResourceKey<TradeSet> tradeSet = profession.getTrades(tradeLevel);
		MerchantOffers offers = new MerchantOffers();
		if (tradeSet != null) {
			((AbstractVillagerInvoker)villager).fasttrading$addOffersFromTradeSet((ServerLevel)villager.level(), offers, tradeSet);
		}

		return offers;
	}

	/**
	 * Mirrors {@code Villager#updateSpecialPrices} for offers that are not yet on
	 * the villager. Used for preview prices.
	 */
	private static void applySpecialPrices(Villager villager, ServerPlayer player, MerchantOffers offers) {
		int reputation = villager.getPlayerReputation(player);
		MobEffectInstance heroOfTheVillage = player.getEffect(MobEffects.HERO_OF_THE_VILLAGE);
		double heroModifier = heroOfTheVillage == null ? 0.0 : 0.3F + 0.0625F * heroOfTheVillage.getAmplifier();

		for (MerchantOffer offer : offers) {
			offer.resetSpecialPriceDiff();
			if (reputation != 0) {
				offer.addToSpecialPriceDiff(-Mth.floor(reputation * offer.getPriceMultiplier()));
			}

			if (heroModifier > 0.0) {
				int costReduction = (int)Math.floor(heroModifier * offer.getBaseCostA().getCount());
				offer.addToSpecialPriceDiff(-Math.max(costReduction, 1));
			}
		}
	}

	private static boolean matches(MerchantOffers offers, ResourceKey<Enchantment> enchantment, int level, int maxEmeralds) {
		for (MerchantOffer offer : offers) {
			ItemStack costA = offer.getCostA();
			if (costA.isEmpty() || !costA.is(Items.EMERALD) || costA.getCount() > maxEmeralds) {
				continue;
			}

			ItemStack result = offer.getResult();
			if (!result.is(Items.ENCHANTED_BOOK)) {
				continue;
			}

			if (hasEnchantment(result.get(DataComponents.STORED_ENCHANTMENTS), enchantment, level)
				|| hasEnchantment(result.get(DataComponents.ENCHANTMENTS), enchantment, level)) {
				return true;
			}
		}

		return false;
	}

	private static boolean hasEnchantment(@Nullable ItemEnchantments enchantments, ResourceKey<Enchantment> enchantment, int level) {
		if (enchantments == null) {
			return false;
		}

		for (Map.Entry<Holder<Enchantment>, Integer> entry : enchantments.entrySet()) {
			if (entry.getKey().is(enchantment) && entry.getValue() == level) {
				return true;
			}
		}

		return false;
	}

	private static void sendPreview(ServerPlayer player, Session session, Villager villager) {
		int currentLevel = villager.getVillagerData().level();
		PinnedTrades pins = PINS.get(villager.getUUID());
		List<PreviewLevel> levels = new ArrayList<>();
		if (pins != null) {
			for (int level = currentLevel + 1; level <= MAX_LEVEL; level++) {
				MerchantOffers offers = pins.offers.get(level);
				levels.add(new PreviewLevel(level, offers == null ? new MerchantOffers() : offers.copy()));
			}
		}

		session.previewLevel = currentLevel;
		ServerPlayNetworking.send(player, new PreviewPayload(session.containerId, currentLevel, List.copyOf(levels)));
	}

	private static void sendState(ServerPlayer player, int containerId) {
		ServerPlayNetworking.send(player, snapshot(player, containerId, SESSIONS.get(player.getUUID())));
	}

	private static RefreshStatePayload snapshot(ServerPlayer player, int containerId, @Nullable Session candidate) {
		boolean allowed = isAllowed(player);
		MerchantMenu menu = getMenu(player, containerId);
		Villager villager = menu == null ? null : getVillager(menu, player);
		boolean librarian = villager != null && isLibrarian(villager);
		boolean unlocked = librarian && isNeverTraded(villager);

		Session session = candidate;
		if (session != null && (session.containerId != containerId || villager == null || !session.villagerUuid.equals(villager.getUUID()))) {
			session = null;
		}

		RefreshStatus status;
		if (menu == null) {
			status = RefreshStatus.MENU_UNAVAILABLE;
		} else if (!allowed) {
			status = RefreshStatus.NO_PERMISSION;
		} else if (!librarian) {
			status = RefreshStatus.NOT_LIBRARIAN;
		} else if (!unlocked) {
			status = RefreshStatus.LOCKED_TRADED;
		} else if (session == null) {
			status = RefreshStatus.IDLE;
		} else if (session.active) {
			status = RefreshStatus.ACTIVE;
		} else if (session.found) {
			status = RefreshStatus.FOUND;
		} else {
			status = switch (session.storedStatus) {
				case STOPPED, INVALID_TARGET, INVALID_PRICE, ERROR -> session.storedStatus;
				default -> RefreshStatus.IDLE;
			};
		}

		boolean eligible = allowed && librarian && unlocked;
		boolean active = eligible && session != null && session.active;
		boolean found = eligible && session != null && session.found;
		int attempts = eligible && session != null ? session.attempts : 0;
		int level = villager == null ? 0 : villager.getVillagerData().level();
		return new RefreshStatePayload(containerId, allowed, librarian, unlocked, active, found, attempts, level, status);
	}

	private static Session getOrCreateSession(ServerPlayer player, int containerId, Villager villager) {
		UUID playerId = player.getUUID();
		Session session = SESSIONS.get(playerId);
		if (session != null && (session.containerId != containerId || !session.villagerUuid.equals(villager.getUUID()))) {
			SESSIONS.remove(playerId);
			session = null;
		}

		if (session == null) {
			session = new Session(playerId, containerId, villager);
			SESSIONS.put(playerId, session);
		}

		return session;
	}

	private static final class PinnedTrades {
		private final Map<Integer, MerchantOffers> offers = new HashMap<>();
	}

	private static final class Session {
		private final UUID playerId;
		private final int containerId;
		private final UUID villagerUuid;
		private boolean active;
		private boolean found;
		private boolean previewOpen;
		private int attempts;
		private int previewLevel;
		private RefreshStatus storedStatus = RefreshStatus.IDLE;
		private ResourceKey<Enchantment> targetEnchantment;
		private int targetLevel;
		private int maxEmeralds;

		private Session(UUID playerId, int containerId, Villager villager) {
			this.playerId = playerId;
			this.containerId = containerId;
			this.villagerUuid = villager.getUUID();
		}
	}
}
