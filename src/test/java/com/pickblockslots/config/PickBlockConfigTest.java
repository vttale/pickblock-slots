// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.pickblockslots.logic.OrderingPolicy;
import org.junit.jupiter.api.Test;

/** Tests for the per-mode config defaults and mode lookup. */
class PickBlockConfigTest {

    @Test
    void survivalDefaultReservesNothing() {
        ModeConfig m = ModeConfig.defaultSurvival();
        assertArrayEquals(new int[] {}, m.reservedSlots);
        assertEquals(OrderingPolicy.LRU, m.orderingPolicy);
    }

    @Test
    void creativeDefaultReservesNothing() {
        ModeConfig m = ModeConfig.defaultCreative();
        assertEquals(0, m.reservedSlots.length);
        assertEquals(OrderingPolicy.LRU, m.orderingPolicy);
    }

    @Test
    void forModeReturnsTheMatchingModeConfig() {
        PickBlockConfig config = new PickBlockConfig();
        assertSame(config.creative, config.forMode(true));
        assertSame(config.survival, config.forMode(false));
    }
}
