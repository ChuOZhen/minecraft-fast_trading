package com.xsdc.fasttrading.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.xsdc.fasttrading.FastTrading;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Server-side configuration. By default only operators (and the host of an
 * integrated single-player world) may use Fast Trading.
 */
public final class FastTradingConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fast_trading.json");
	private static volatile boolean allowNonOp = false;

	private FastTradingConfig() {
	}

	public static void load() {
		try {
			if (Files.notExists(FILE)) {
				Files.createDirectories(FILE.getParent());
				writeDefault();
				allowNonOp = false;
				return;
			}

			String text = Files.readString(FILE, StandardCharsets.UTF_8);
			JsonElement root = JsonParser.parseString(text);
			if (!root.isJsonObject()) {
				throw new JsonParseException("Root must be an object");
			}

			JsonObject object = root.getAsJsonObject();
			JsonElement allowNonOpElement = object.get("allowNonOp");
			if (allowNonOpElement != null) {
				if (!allowNonOpElement.isJsonPrimitive() || !allowNonOpElement.getAsJsonPrimitive().isBoolean()) {
					throw new JsonParseException("allowNonOp must be a boolean");
				}

				allowNonOp = allowNonOpElement.getAsBoolean();
			} else {
				allowNonOp = false;
				FastTrading.LOGGER.warn("Fast Trading config {} has no allowNonOp entry; using false", FILE);
			}
		} catch (IOException | RuntimeException e) {
			allowNonOp = false;
			FastTrading.LOGGER.error("Could not read Fast Trading config {}; denying non-operator use", FILE, e);
		}
	}

	public static boolean allowNonOp() {
		return allowNonOp;
	}

	private static void writeDefault() throws IOException {
		JsonObject object = new JsonObject();
		object.addProperty("allowNonOp", false);
		Files.writeString(FILE, GSON.toJson(object) + System.lineSeparator(), StandardCharsets.UTF_8);
		FastTrading.LOGGER.info("Created Fast Trading config at {} (allowNonOp=false)", FILE);
	}
}
