// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.client;

import com.pickblockslots.config.ConfigManager;
import com.pickblockslots.config.ModeConfig;
import com.pickblockslots.config.PickBlockConfig;
import com.pickblockslots.logic.SlotChooser;
import net.fabricmc.api.ClientModInitializer;

/**
 * Client entrypoint. Holds the shared config and one {@link SlotChooser} per
 * game mode so the mixin layer can consult a single source of truth.
 *
 * <p>Survival and creative get separate choosers so each keeps its own LRU
 * history: the reserved sets differ per mode, so their rotation state must not
 * be shared. The mixin selects the right one via {@link #chooser(boolean)}.
 */
public final class PickBlockSlotsClient implements ClientModInitializer {

    public static final String MOD_ID = "pickblock-slots";

    private static PickBlockConfig config = new PickBlockConfig();
    private static SlotChooser survivalChooser =
            newChooser(config.survival);
    private static SlotChooser creativeChooser =
            newChooser(config.creative);

    @Override
    public void onInitializeClient() {
        config = ConfigManager.load();
        reload();
    }

    private static SlotChooser newChooser(ModeConfig mode) {
        return new SlotChooser(mode.orderingPolicy, mode.reservedSlots);
    }

    /** Re-sync both choosers after a config change. */
    public static void reload() {
        syncChooser(survivalChooser, config.survival);
        syncChooser(creativeChooser, config.creative);
    }

    private static void syncChooser(SlotChooser chooser, ModeConfig mode) {
        chooser.setPolicy(mode.orderingPolicy);
        chooser.setReservedSlots(mode.reservedSlots);
    }

    /** The chooser for the given mode. */
    public static SlotChooser chooser(boolean isCreative) {
        return isCreative ? creativeChooser : survivalChooser;
    }

    public static PickBlockConfig config() {
        return config;
    }

    public static void setConfig(PickBlockConfig newConfig) {
        config = newConfig;
        reload();
    }

    /**
     * Persist the current config to disk AND apply it to the live choosers.
     * The config screen mutates the {@link PickBlockConfig} fields in place,
     * so after saving we must {@link #reload()} to push the new reserved sets
     * and policies into the running {@link SlotChooser}s -- otherwise the
     * picks keep using the values from client startup.
     */
    public static void save() {
        ConfigManager.save(config);
        reload();
    }
}
