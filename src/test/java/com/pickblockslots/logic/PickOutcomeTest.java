// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

/**
 * Direct contract tests for {@link PickOutcome}. The chooser tests rely on
 * equals/hashCode indirectly through assertEquals; these pin the contract so a
 * regression there surfaces here rather than as confusing chooser failures.
 */
class PickOutcomeTest {

    @Test
    void sameKindAndSlotAreEqualAndShareHashCode() {
        PickOutcome a = PickOutcome.selectExisting(4);
        PickOutcome b = PickOutcome.selectExisting(4);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void differentSlotNotEqual() {
        assertNotEquals(
                PickOutcome.selectExisting(4),
                PickOutcome.selectExisting(5));
    }

    @Test
    void differentKindNotEqual() {
        // Same slot, different kind, must not be equal.
        assertNotEquals(
                PickOutcome.selectExisting(4),
                PickOutcome.placeIntoReserved(4));
    }

    @Test
    void accessorsReturnConstructedValues() {
        PickOutcome o = PickOutcome.placeIntoReserved(7);
        assertEquals(PickOutcome.Kind.PLACE_INTO_RESERVED, o.kind());
        assertEquals(7, o.slot());
    }

    @Test
    void notEqualToNullOrOtherType() {
        PickOutcome o = PickOutcome.selectExisting(0);
        assertNotEquals(o, null);
        assertNotEquals(o, "not a PickOutcome");
    }
}
