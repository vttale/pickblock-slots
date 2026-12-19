// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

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
    LRU("Least Recently Used"),

    /**
     * Rotate through reserved slots in ascending index order, wrapping around.
     */
    SLOT_ORDER("Slot Order");

    private final String displayName;

    OrderingPolicy(String displayName) {
        this.displayName = displayName;
    }

    /** Human-friendly label for the config UI (kept out of the enum name). */
    public String displayName() {
        return displayName;
    }
}
