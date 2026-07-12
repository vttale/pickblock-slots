package com.pickblockslots.logic;

/**
 * How {@link SlotChooser} picks which reserved slot to overwrite when a picked
 * item must be placed into the hotbar (case 3 in DESIGN.md).
 *
 * <p>For a single reserved slot the two policies are identical; they only
 * diverge once more than one slot is reserved.
 */
public enum OrderingPolicy {
    /**
     * Overwrite the least-recently-used reserved slot, so the freshest N picks
     * survive. Default.
     */
    LRU,

    /**
     * Rotate through reserved slots in ascending index order, wrapping around.
     */
    SLOT_ORDER
}
