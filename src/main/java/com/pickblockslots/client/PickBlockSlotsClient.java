package com.pickblockslots.client;

import com.pickblockslots.config.PickBlockConfig;
import com.pickblockslots.logic.SlotChooser;
import net.fabricmc.api.ClientModInitializer;

/**
 * Client entrypoint. Holds the shared {@link SlotChooser} and config so the
 * mixin layer can consult a single source of truth.
 */
public final class PickBlockSlotsClient implements ClientModInitializer {

    public static final String MOD_ID = "pickblock-slots";

    private static PickBlockConfig config = new PickBlockConfig();
    private static SlotChooser chooser =
            new SlotChooser(config.orderingPolicy, config.reservedSlots);

    @Override
    public void onInitializeClient() {
        // TODO: load persisted config here once persistence is wired.
        reload();
    }

    /** Re-sync the chooser after a config change. */
    public static void reload() {
        chooser.setPolicy(config.orderingPolicy);
        chooser.setReservedSlots(config.reservedSlots);
    }

    public static SlotChooser chooser() {
        return chooser;
    }

    public static PickBlockConfig config() {
        return config;
    }

    public static void setConfig(PickBlockConfig newConfig) {
        config = newConfig;
        reload();
    }
}
