package com.pickblockslots.config;

import com.pickblockslots.logic.OrderingPolicy;

/**
 * Plain config holder for pickblock-slots. Kept free of Cloth Config types so
 * the core mod can compile and run even when the optional config UI is absent;
 * the Cloth/Mod Menu integration (see {@code client} package) reads and writes
 * it.
 *
 * <p>Persistence is intentionally simple and not yet wired -- see STATUS.md.
 */
public final class PickBlockConfig {

    /**
     * Reserved hotbar slots, stored as 0-based indices (0-8). Default is a
     * single slot: index 8 (the rightmost, shown as "9" in the UI), matching
     * the primary use case.
     */
    public int[] reservedSlots = new int[] {8};

    /** How to choose which reserved slot to overwrite. Default LRU. */
    public OrderingPolicy orderingPolicy = OrderingPolicy.LRU;

    /**
     * When true and no slots are reserved, Pick Block falls back to vanilla
     * behavior. When false with no reserved slots, the mod does nothing
     * special.
     * Present mainly so an empty config is never a hard error.
     */
    public boolean fallBackToVanillaWhenUnset = true;
}
