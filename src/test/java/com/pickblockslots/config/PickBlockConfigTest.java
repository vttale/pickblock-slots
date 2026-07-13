package com.pickblockslots.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.pickblockslots.logic.OrderingPolicy;
import org.junit.jupiter.api.Test;

/** Tests for the per-mode config defaults and mode lookup. */
class PickBlockConfigTest {

    @Test
    void survivalDefaultReservesRightmostSlot() {
        ModeConfig m = ModeConfig.defaultSurvival();
        assertArrayEquals(new int[] {8}, m.reservedSlots);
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
