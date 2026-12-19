// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.config;

import com.pickblockslots.logic.OrderingPolicy;

/**
 * Pick Block settings for a single game mode (survival or creative). Kept free
 * of Cloth Config types so the core mod compiles without the optional config
 * UI; the Cloth/Mod Menu integration reads and writes these fields.
 *
 * <p>Survival and creative each get their own instance because the user
 * typically reserves different slots per mode: in survival many slots are
 * dedicated (pickaxe, food, rockets), while in creative few or none are.
 */
public final class ModeConfig {

    /**
     * Reserved hotbar slots Pick Block may use, stored as 0-based indices
     * (0-8). An empty array means "reserve nothing" -- Pick Block falls back
     * to vanilla behavior for this mode.
     */
    public int[] reservedSlots;

    /** How to choose which reserved slot to overwrite. */
    public OrderingPolicy orderingPolicy;

    public ModeConfig(int[] reservedSlots, OrderingPolicy orderingPolicy) {
        this.reservedSlots = reservedSlots;
        this.orderingPolicy = orderingPolicy;
    }

    /**
     * Survival default: reserve nothing, so Pick Block behaves like vanilla
     * until the player opts in. Hotbar layouts are personal; the mod doesn't
     * presume which slots anyone dedicates to what.
     */
    public static ModeConfig defaultSurvival() {
        return new ModeConfig(new int[] {}, OrderingPolicy.LRU);
    }

    /** Creative default: reserve nothing (vanilla), same as survival. */
    public static ModeConfig defaultCreative() {
        return new ModeConfig(new int[] {}, OrderingPolicy.LRU);
    }
}
