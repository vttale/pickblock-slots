// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Exhaustive tests for the pure-Java pick decision logic. */
class SlotChooserTest {

    private static final int NOT_IN_HOTBAR = -1;

    /** Shorthand for the placement outcome, to keep assertions short. */
    private static PickOutcome place(int slot) {
        return PickOutcome.placeIntoReserved(slot);
    }

    /** Shorthand for the select-existing outcome. */
    private static PickOutcome select(int slot) {
        return PickOutcome.selectExisting(slot);
    }

    private static SlotChooser lru(int... reserved) {
        return new SlotChooser(OrderingPolicy.LRU, reserved);
    }

    private static SlotChooser slotOrder(int... reserved) {
        return new SlotChooser(OrderingPolicy.SLOT_ORDER, reserved);
    }

    // ---- Case 1: picked item already in a reserved slot ----

    @Test
    void pickedItemInReservedSlot_selectsInPlace() {
        SlotChooser c = lru(8);
        assertEquals(select(8), c.choose(8));
    }

    @Test
    void pickedItemInReservedSlot_marksItMostRecentlyUsed() {
        SlotChooser c = lru(7, 8);
        // Initially usageOrder = [7, 8]; LRU target would be 8.
        // Selecting reserved slot 7 makes it MRU; front stays [7, 8].
        c.choose(7);
        // Now a placement should overwrite the LRU, which is 8.
        assertEquals(place(8), c.choose(NOT_IN_HOTBAR));
    }

    // ---- Case 2: picked item already in a non-reserved hotbar slot ----

    @Test
    void pickedItemInNonReservedHotbarSlot_selectsInPlace_noClobber() {
        SlotChooser c = lru(8);
        assertEquals(select(1), c.choose(1)); // slot 1 not reserved
    }

    @Test
    void case2_doesNotDisturbLruState() {
        SlotChooser c = lru(7, 8);
        c.choose(3); // non-reserved hotbar hit; must not touch usage order
        assertEquals(Arrays.asList(7, 8), c.usageOrderView());
        // Placement still overwrites original LRU (8).
        assertEquals(place(8), c.choose(NOT_IN_HOTBAR));
    }

    // ---- Case 3: item not in hotbar, single reserved slot ----

    @Test
    void singleReservedSlot_alwaysPlacesThere() {
        SlotChooser c = lru(8);
        assertEquals(place(8), c.choose(NOT_IN_HOTBAR));
        assertEquals(place(8), c.choose(NOT_IN_HOTBAR));
    }

    @Test
    void singleReservedSlot_lruAndSlotOrderAgree() {
        SlotChooser a = lru(5);
        SlotChooser b = slotOrder(5);
        for (int i = 0; i < 3; i++) {
            assertEquals(a.choose(NOT_IN_HOTBAR), b.choose(NOT_IN_HOTBAR));
        }
    }

    // ---- Case 3: LRU behavior across multiple slots ----

    @Test
    void lru_overwritesLeastRecentlyUsed() {
        SlotChooser c = lru(6, 7, 8);
        // usageOrder starts [6, 7, 8] (as reserved order). LRU = 8.
        assertEquals(place(8), c.choose(NOT_IN_HOTBAR)); // -> [8, 6, 7]
        assertEquals(place(7), c.choose(NOT_IN_HOTBAR)); // -> [7, 8, 6]
        assertEquals(place(6), c.choose(NOT_IN_HOTBAR)); // -> [6, 7, 8]
        assertEquals(place(8), c.choose(NOT_IN_HOTBAR)); // wraps
    }

    @Test
    void lru_selectingReservedSlotAffectsNextPlacement() {
        SlotChooser c = lru(6, 7, 8);
        // Player re-picks an item already sitting in reserved slot 8.
        c.choose(8); // marks 8 MRU -> [8, 6, 7]; LRU now 7
        assertEquals(place(7), c.choose(NOT_IN_HOTBAR));
    }

    // ---- Case 3: SLOT_ORDER behavior ----

    @Test
    void slotOrder_rotatesAscendingAndWraps() {
        SlotChooser c = slotOrder(6, 7, 8);
        assertEquals(place(6), c.choose(NOT_IN_HOTBAR));
        assertEquals(place(7), c.choose(NOT_IN_HOTBAR));
        assertEquals(place(8), c.choose(NOT_IN_HOTBAR));
        assertEquals(place(6), c.choose(NOT_IN_HOTBAR)); // wrap
    }

    @Test
    void slotOrder_firstPlacementIsLowestSlot() {
        SlotChooser c = slotOrder(3, 5);
        assertEquals(place(3), c.choose(NOT_IN_HOTBAR));
    }

    // ---- Configuration handling ----

    @Test
    void reservedSlots_sanitizedDedupedSortedBounded() {
        SlotChooser c = lru(8, 8, -1, 9, 100, 3);
        assertArrayEqualsUnordered(new int[] {3, 8}, c.reservedSlots());
    }

    @Test
    void emptyReservedSet_placementThrows_selectStillWorks() {
        SlotChooser c = lru();
        assertFalse(c.hasReservedSlots());
        // A placement requirement must throw so the mixin knows to fall back
        // to vanilla.
        assertThrows(
                IllegalStateException.class,
                () -> c.choose(NOT_IN_HOTBAR));
        // But selecting an existing hotbar item is still fine.
        assertEquals(select(2), c.choose(2));
    }

    @Test
    void reconfigure_preservesLruForSurvivingSlots() {
        SlotChooser c = lru(6, 7, 8);
        c.choose(NOT_IN_HOTBAR); // overwrite 8 -> [8, 6, 7]
        // Reconfigure keeping {7, 8}; surviving order among them stays [8, 7].
        c.setReservedSlots(new int[] {7, 8});
        assertEquals(Arrays.asList(8, 7), c.usageOrderView());
        // LRU is 7, so next placement hits 7.
        assertEquals(place(7), c.choose(NOT_IN_HOTBAR));
    }

    @Test
    void reconfigure_newSlotsAppendedAsLeastRecentlyUsed() {
        SlotChooser c = lru(8);
        c.choose(NOT_IN_HOTBAR); // usage [8]
        // 5 is new -> appended as LRU, giving [8, 5].
        c.setReservedSlots(new int[] {5, 8});
        // Newly added slot 5 should be overwritten first.
        assertEquals(place(5), c.choose(NOT_IN_HOTBAR));
    }

    @Test
    void changingPolicyAtRuntimeTakesEffect() {
        SlotChooser c = lru(6, 7, 8);
        assertEquals(place(8), c.choose(NOT_IN_HOTBAR)); // LRU
        c.setPolicy(OrderingPolicy.SLOT_ORDER);
        // Last used was 8; next ascending wraps to 6.
        assertEquals(place(6), c.choose(NOT_IN_HOTBAR));
    }

    @Test
    void nullPolicyDefaultsToLru() {
        SlotChooser c = new SlotChooser(null, new int[] {8});
        assertEquals(OrderingPolicy.LRU, c.policy());
    }

    private static void assertArrayEqualsUnordered(
            int[] expected, int[] actual) {
        int[] a = expected.clone();
        int[] b = actual.clone();
        Arrays.sort(a);
        Arrays.sort(b);
        assertTrue(
                Arrays.equals(a, b),
                "expected " + Arrays.toString(a)
                        + " but was " + Arrays.toString(b));
    }
}
