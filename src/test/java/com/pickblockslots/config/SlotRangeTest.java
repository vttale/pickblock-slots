// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tests for the "1-4,9" range parser/formatter. */
class SlotRangeTest {

    // ---- parse: valid ----

    @Test
    void parseSingleValues() {
        assertArrayEquals(new int[] {8}, SlotRange.parse("9"));
        assertArrayEquals(new int[] {0}, SlotRange.parse("1"));
    }

    @Test
    void parseRange() {
        assertArrayEquals(new int[] {0, 1, 2, 3}, SlotRange.parse("1-4"));
    }

    @Test
    void parseMixedRangeAndSingles() {
        assertArrayEquals(
                new int[] {0, 1, 2, 3, 8}, SlotRange.parse("1-4,9"));
    }

    @Test
    void parseIsWhitespaceTolerant() {
        assertArrayEquals(
                new int[] {0, 1, 2, 3, 8}, SlotRange.parse("  1 - 4 , 9 "));
    }

    @Test
    void parseDedupesAndSorts() {
        assertArrayEquals(
                new int[] {0, 1, 2, 8}, SlotRange.parse("9,3,1-2,2,1"));
    }

    @Test
    void parseSingleElementRange() {
        assertArrayEquals(new int[] {4}, SlotRange.parse("5-5"));
    }

    @Test
    void parseFullRange() {
        assertArrayEquals(
                new int[] {0, 1, 2, 3, 4, 5, 6, 7, 8},
                SlotRange.parse("1-9"));
    }

    @Test
    void parseEmptyIsEmptySet() {
        assertArrayEquals(new int[0], SlotRange.parse(""));
        assertArrayEquals(new int[0], SlotRange.parse("   "));
    }

    // ---- parse: invalid -> null ----

    @Test
    void parseNullInputIsNull() {
        assertNull(SlotRange.parse(null));
    }

    @Test
    void parseOutOfRangeIsNull() {
        assertNull(SlotRange.parse("0"));   // below 1
        assertNull(SlotRange.parse("10"));  // above 9
        assertNull(SlotRange.parse("1-10"));
    }

    @Test
    void parseReversedRangeIsNull() {
        assertNull(SlotRange.parse("5-3"));
    }

    @Test
    void parseGarbageIsNull() {
        assertNull(SlotRange.parse("abc"));
        assertNull(SlotRange.parse("1-"));
        assertNull(SlotRange.parse("-4"));
        assertNull(SlotRange.parse("1,,3"));
        assertNull(SlotRange.parse("1,"));
        assertNull(SlotRange.parse("1..3"));
        assertNull(SlotRange.parse("1-2-3"));
    }

    // ---- format ----

    @Test
    void formatCollapsesRuns() {
        assertEquals("1-4,9", SlotRange.format(new int[] {0, 1, 2, 3, 8}));
    }

    @Test
    void formatSingles() {
        assertEquals("9", SlotRange.format(new int[] {8}));
        assertEquals("1,3,5", SlotRange.format(new int[] {0, 2, 4}));
    }

    @Test
    void formatEmpty() {
        assertEquals("", SlotRange.format(new int[0]));
        assertEquals("", SlotRange.format(null));
    }

    @Test
    void formatSanitizesOutOfRange() {
        assertEquals("2", SlotRange.format(new int[] {1, -5, 42}));
    }

    @Test
    void formatIsRoundTripStableWithParse() {
        String[] canonical = {"", "9", "1-4,9", "1-9", "2,4,6,8"};
        for (String s : canonical) {
            assertEquals(s, SlotRange.format(SlotRange.parse(s)),
                    "round trip for \"" + s + "\"");
        }
    }

    // ---- isValid ----

    @Test
    void isValidReflectsParse() {
        assertTrue(SlotRange.isValid("1-4,9"));
        assertTrue(SlotRange.isValid(""));
        assertFalse(SlotRange.isValid("0"));
        assertFalse(SlotRange.isValid("5-3"));
        assertFalse(SlotRange.isValid(null));
    }
}
