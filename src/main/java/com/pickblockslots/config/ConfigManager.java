// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Loads and saves {@link PickBlockConfig} as JSON in the Fabric config dir
 * ({@code config/pickblock-slots.json}). Gson serializes the plain fields
 * directly -- {@code int[]} arrays and the {@link OrderingPolicy} enum both
 * round-trip natively, so no custom adapters are needed.
 *
 * <p>All failures are non-fatal: a missing or unreadable file yields defaults,
 * and a save error is logged to stderr rather than thrown, so a config problem
 * never breaks the game.
 */
public final class ConfigManager {

    private static final String FILE_NAME = "pickblock-slots.json";
    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().create();

    private ConfigManager() {
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    /** Load config from disk, or return defaults if absent/unreadable. */
    public static PickBlockConfig load() {
        Path path = configPath();
        if (!Files.exists(path)) {
            return new PickBlockConfig();
        }
        try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            PickBlockConfig cfg = GSON.fromJson(json, PickBlockConfig.class);
            return cfg == null ? new PickBlockConfig() : cfg;
        } catch (Exception e) {
            System.err.println(
                    "[pickblock-slots] failed to read config, using "
                            + "defaults: " + e);
            return new PickBlockConfig();
        }
    }

    /** Write config to disk. Errors are logged, not thrown. */
    public static void save(PickBlockConfig config) {
        Path path = configPath();
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(config),
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println(
                    "[pickblock-slots] failed to write config: " + e);
        }
    }
}
