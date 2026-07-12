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

    // ---- Case 1: picked item already in a reserved slot ----

    @Test
    void pickedItemInReservedSlot_selectsInPlace() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {8});
        PickOutcome o = c.choose(8);
        assertEquals(PickOutcome.selectExisting(8), o);
    }

    @Test
    void pickedItemInReservedSlot_marksItMostRecentlyUsed() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {7, 8});
        // Initially usageOrder = [7, 8]; LRU target would be 8.
        c.choose(7); // selecting reserved slot 7 makes it MRU → [7, 8] unchanged front
        // Now a placement should overwrite the LRU, which is 8.
        PickOutcome o = c.choose(NOT_IN_HOTBAR);
        assertEquals(PickOutcome.placeIntoReserved(8), o);
    }

    // ---- Case 2: picked item already in a non-reserved hotbar slot ----

    @Test
    void pickedItemInNonReservedHotbarSlot_selectsInPlace_noClobber() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {8});
        PickOutcome o = c.choose(1); // slot 1 not reserved
        assertEquals(PickOutcome.selectExisting(1), o);
    }

    @Test
    void case2_doesNotDisturbLruState() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {7, 8});
        c.choose(3); // non-reserved hotbar hit; must not touch usage order
        assertEquals(Arrays.asList(7, 8), c.usageOrderView());
        // Placement still overwrites original LRU (8).
        assertEquals(PickOutcome.placeIntoReserved(8), c.choose(NOT_IN_HOTBAR));
    }

    // ---- Case 3: item not in hotbar, single reserved slot ----

    @Test
    void singleReservedSlot_alwaysPlacesThere() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {8});
        assertEquals(PickOutcome.placeIntoReserved(8), c.choose(NOT_IN_HOTBAR));
        assertEquals(PickOutcome.placeIntoReserved(8), c.choose(NOT_IN_HOTBAR));
    }

    @Test
    void singleReservedSlot_lruAndSlotOrderAgree() {
        SlotChooser lru = new SlotChooser(OrderingPolicy.LRU, new int[] {5});
        SlotChooser so = new SlotChooser(OrderingPolicy.SLOT_ORDER, new int[] {5});
        for (int i = 0; i < 3; i++) {
            assertEquals(lru.choose(NOT_IN_HOTBAR), so.choose(NOT_IN_HOTBAR));
        }
    }

    // ---- Case 3: LRU behavior across multiple slots ----

    @Test
    void lru_overwritesLeastRecentlyUsed() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {7, 8, 9 - 1});
        // reserved sanitized to {7, 8}; add another for a 3-slot test instead:
        c = new SlotChooser(OrderingPolicy.LRU, new int[] {6, 7, 8});
        // usageOrder starts [6, 7, 8] (as reserved order). LRU = 8.
        assertEquals(PickOutcome.placeIntoReserved(8), c.choose(NOT_IN_HOTBAR)); // -> [8,6,7]
        assertEquals(PickOutcome.placeIntoReserved(7), c.choose(NOT_IN_HOTBAR)); // -> [7,8,6]
        assertEquals(PickOutcome.placeIntoReserved(6), c.choose(NOT_IN_HOTBAR)); // -> [6,7,8]
        assertEquals(PickOutcome.placeIntoReserved(8), c.choose(NOT_IN_HOTBAR)); // wraps
    }

    @Test
    void lru_selectingReservedSlotAffectsNextPlacement() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {6, 7, 8});
        // Player re-picks an item already sitting in reserved slot 8.
        c.choose(8); // marks 8 MRU → [8, 6, 7]; LRU now 7
        assertEquals(PickOutcome.placeIntoReserved(7), c.choose(NOT_IN_HOTBAR));
    }

    // ---- Case 3: SLOT_ORDER behavior ----

    @Test
    void slotOrder_rotatesAscendingAndWraps() {
        SlotChooser c = new SlotChooser(OrderingPolicy.SLOT_ORDER, new int[] {6, 7, 8});
        assertEquals(PickOutcome.placeIntoReserved(6), c.choose(NOT_IN_HOTBAR));
        assertEquals(PickOutcome.placeIntoReserved(7), c.choose(NOT_IN_HOTBAR));
        assertEquals(PickOutcome.placeIntoReserved(8), c.choose(NOT_IN_HOTBAR));
        assertEquals(PickOutcome.placeIntoReserved(6), c.choose(NOT_IN_HOTBAR)); // wrap
    }

    @Test
    void slotOrder_firstPlacementIsLowestSlot() {
        SlotChooser c = new SlotChooser(OrderingPolicy.SLOT_ORDER, new int[] {3, 5});
        assertEquals(PickOutcome.placeIntoReserved(3), c.choose(NOT_IN_HOTBAR));
    }

    // ---- Configuration handling ----

    @Test
    void reservedSlots_sanitizedDedupedSortedBounded() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {8, 8, -1, 9, 100, 3});
        assertArrayEqualsUnordered(new int[] {3, 8}, c.reservedSlots());
    }

    @Test
    void emptyReservedSet_placementThrows_selectStillWorks() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {});
        assertFalse(c.hasReservedSlots());
        // A placement requirement must throw so the mixin knows to fall back to vanilla.
        assertThrows(IllegalStateException.class, () -> c.choose(NOT_IN_HOTBAR));
        // But selecting an existing hotbar item is still fine.
        assertEquals(PickOutcome.selectExisting(2), c.choose(2));
    }

    @Test
    void reconfigure_preservesLruForSurvivingSlots() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {6, 7, 8});
        c.choose(NOT_IN_HOTBAR); // overwrite 8 → [8, 6, 7]
        // Reconfigure keeping {7, 8}; surviving order among them stays [8, 7].
        c.setReservedSlots(new int[] {7, 8});
        assertEquals(Arrays.asList(8, 7), c.usageOrderView());
        // LRU is 7, so next placement hits 7.
        assertEquals(PickOutcome.placeIntoReserved(7), c.choose(NOT_IN_HOTBAR));
    }

    @Test
    void reconfigure_newSlotsAppendedAsLeastRecentlyUsed() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {8});
        c.choose(NOT_IN_HOTBAR); // usage [8]
        c.setReservedSlots(new int[] {5, 8}); // 5 is new → appended LRU: [8, 5]
        // Newly added slot 5 should be overwritten first.
        assertEquals(PickOutcome.placeIntoReserved(5), c.choose(NOT_IN_HOTBAR));
    }

    @Test
    void changingPolicyAtRuntimeTakesEffect() {
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {6, 7, 8});
        assertEquals(PickOutcome.placeIntoReserved(8), c.choose(NOT_IN_HOTBAR)); // LRU
        c.setPolicy(OrderingPolicy.SLOT_ORDER);
        // Last used was 8; next ascending wraps to 6.
        assertEquals(PickOutcome.placeIntoReserved(6), c.choose(NOT_IN_HOTBAR));
    }

    @Test
    void nullPolicyDefaultsToLru() {
        SlotChooser c = new SlotChooser(null, new int[] {8});
        assertEquals(OrderingPolicy.LRU, c.policy());
    }

    private static void assertArrayEqualsUnordered(int[] expected, int[] actual) {
        int[] a = expected.clone();
        int[] b = actual.clone();
        Arrays.sort(a);
        Arrays.sort(b);
        assertTrue(Arrays.equals(a, b),
                "expected " + Arrays.toString(a) + " but was " + Arrays.toString(b));
    }
}
