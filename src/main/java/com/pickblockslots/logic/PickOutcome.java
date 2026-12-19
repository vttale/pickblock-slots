// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.logic;

/**
 * The decision produced by {@link SlotChooser} for a single Pick Block action.
 *
 * <p>This is a plain data object with no Minecraft dependency so it can be
 * unit tested in isolation. The mixin layer translates it into the appropriate
 * game action (select a slot, creative-set a stack, or send a SWAP click).
 */
public final class PickOutcome {

    /** What the caller should do to satisfy the pick. */
    public enum Kind {
        /**
         * The item already lives in some hotbar slot; just make {@link #slot}
         * the active hand. Nothing is moved. Covers DESIGN.md cases 1 and 2.
         */
        SELECT_EXISTING,

        /**
         * The item must be placed into reserved {@link #slot}, which then
         * becomes the active hand. Covers DESIGN.md case 3
         * (inventory/creative).
         */
        PLACE_INTO_RESERVED
    }

    private final Kind kind;
    private final int slot;

    private PickOutcome(Kind kind, int slot) {
        this.kind = kind;
        this.slot = slot;
    }

    public static PickOutcome selectExisting(int slot) {
        return new PickOutcome(Kind.SELECT_EXISTING, slot);
    }

    public static PickOutcome placeIntoReserved(int slot) {
        return new PickOutcome(Kind.PLACE_INTO_RESERVED, slot);
    }

    public Kind kind() {
        return kind;
    }

    /** Hotbar slot index (0-8) this outcome targets. */
    public int slot() {
        return slot;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PickOutcome)) return false;
        PickOutcome other = (PickOutcome) o;
        return slot == other.slot && kind == other.kind;
    }

    @Override
    public int hashCode() {
        return 31 * kind.hashCode() + slot;
    }

    @Override
    public String toString() {
        return "PickOutcome{" + kind + ", slot=" + slot + '}';
    }
}
