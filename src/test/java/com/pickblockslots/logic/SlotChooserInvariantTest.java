// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Property-style test: no matter what sequence of picks and reconfigures runs,
 * the chooser's internal usageOrder must always remain exactly a permutation
 * of the current reserved set. If that invariant ever breaks, LRU selection
 * would silently target a wrong or stale slot, so it is worth asserting
 * directly.
 *
 * <p>Uses a fixed pseudo-random sequence (a linear congruential generator with
 * a hard-coded seed) rather than a live RNG, so the test is fully
 * deterministic and reproducible.
 */
class SlotChooserInvariantTest {

    /** Deterministic LCG so runs are reproducible without Math.random(). */
    private static final class Lcg {
        private long state;

        Lcg(long seed) {
            this.state = seed;
        }

        int nextInt(int bound) {
            // Numerical Recipes LCG constants.
            state = (state * 1664525L + 1013904223L) & 0xFFFFFFFFL;
            return (int) ((state >>> 8) % bound);
        }
    }

    private static void assertUsageIsPermutationOfReserved(SlotChooser c) {
        int[] reserved = c.reservedSlots();
        List<Integer> usage = c.usageOrderView();

        // Same size.
        assertEquals(
                reserved.length,
                usage.size(),
                "usageOrder size must match reserved set size");

        // Same elements, no duplicates.
        Set<Integer> reservedSet = new HashSet<>();
        for (int r : reserved) {
            reservedSet.add(r);
        }
        Set<Integer> usageSet = new HashSet<>(usage);
        assertEquals(
                usage.size(),
                usageSet.size(),
                "usageOrder must not contain duplicates");
        assertEquals(
                reservedSet,
                usageSet,
                "usageOrder must contain exactly the reserved slots");
    }

    @Test
    void invariantHoldsAcrossRandomPicksAndReconfigures() {
        Lcg rng = new Lcg(0xC0FFEEL);
        SlotChooser c = new SlotChooser(OrderingPolicy.LRU, new int[] {8});

        for (int step = 0; step < 5000; step++) {
            int action = rng.nextInt(3);
            if (action == 0) {
                // Pick something not in the hotbar (placement), but only when
                // slots are reserved -- an empty set legitimately throws.
                if (c.hasReservedSlots()) {
                    c.choose(-1);
                }
            } else if (action == 1) {
                // Pick an item that happens to sit in some hotbar slot.
                c.choose(rng.nextInt(SlotChooser.HOTBAR_SIZE));
            } else {
                // Reconfigure to a fresh random reserved set (possibly empty),
                // sometimes flipping the ordering policy too.
                int size = rng.nextInt(SlotChooser.HOTBAR_SIZE + 1);
                List<Integer> pick = new ArrayList<>();
                for (int i = 0; i < SlotChooser.HOTBAR_SIZE; i++) {
                    pick.add(i);
                }
                // Shuffle deterministically, then take the first `size`.
                for (int i = pick.size() - 1; i > 0; i--) {
                    int j = rng.nextInt(i + 1);
                    int tmp = pick.get(i);
                    pick.set(i, pick.get(j));
                    pick.set(j, tmp);
                }
                int[] slots = new int[size];
                for (int i = 0; i < size; i++) {
                    slots[i] = pick.get(i);
                }
                c.setReservedSlots(slots);
                if (rng.nextInt(2) == 0) {
                    c.setPolicy(
                            rng.nextInt(2) == 0
                                    ? OrderingPolicy.LRU
                                    : OrderingPolicy.SLOT_ORDER);
                }
            }
            assertUsageIsPermutationOfReserved(c);
        }
    }

    @Test
    void reservedSlotsAlwaysSortedAndBounded() {
        SlotChooser c = new SlotChooser(
                OrderingPolicy.LRU, new int[] {5, 1, 8, 1, -3, 42, 0});
        int[] r = c.reservedSlots();
        // Ascending and within [0, HOTBAR_SIZE).
        for (int i = 0; i < r.length; i++) {
            assertTrue(r[i] >= 0 && r[i] < SlotChooser.HOTBAR_SIZE);
            if (i > 0) {
                assertTrue(r[i - 1] < r[i], "must be strictly ascending");
            }
        }
        assertEquals(Arrays.asList(0, 1, 5, 8), toList(r));
    }

    private static List<Integer> toList(int[] a) {
        List<Integer> out = new ArrayList<>();
        for (int v : a) {
            out.add(v);
        }
        return out;
    }
}
