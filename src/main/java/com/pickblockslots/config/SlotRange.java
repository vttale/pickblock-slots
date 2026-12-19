// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.config;

import com.pickblockslots.logic.SlotChooser;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses and formats hotbar slot sets using the print-dialog range syntax the
 * config UI exposes: comma-separated tokens, each a single slot ({@code 9}) or
 * an inclusive range ({@code 1-4}), e.g. {@code "1-4,9"}. Slots are 1-9 in
 * this user-facing string but 0-8 internally (see {@link SlotChooser}).
 *
 * <p>Pure Java, no Minecraft dependency, so it is unit-tested directly.
 * Parsing is lenient about whitespace and ordering; {@link #format} always
 * produces a canonical, collapsed string.
 */
public final class SlotRange {

    /** Lowest / highest slot as shown to the user (1-9). */
    public static final int MIN_DISPLAY = 1;
    public static final int MAX_DISPLAY = SlotChooser.HOTBAR_SIZE; // 9

    private SlotRange() {
    }

    /**
     * Parse a range string into sanitized internal slot indices (0-8), sorted
     * ascending with duplicates removed. Any token that is not a valid slot or
     * range in [1, 9] causes the whole parse to fail.
     *
     * @return the parsed 0-8 indices, or {@code null} if the string is invalid
     *         (so callers can reject the edit and keep the previous value). An
     *         empty or blank string parses to an empty array (valid: "reserve
     *         nothing").
     */
    public static int[] parse(String input) {
        if (input == null) {
            return null;
        }
        String trimmed = input.trim();
        boolean[] seen = new boolean[SlotChooser.HOTBAR_SIZE];
        if (trimmed.isEmpty()) {
            return new int[0];
        }
        // Limit -1 keeps trailing empty tokens, so "1," and "1,,3" both yield
        // an empty token and are correctly rejected below (default split drops
        // trailing empties, which would let "1," slip through as just "1").
        for (String rawToken : trimmed.split(",", -1)) {
            String token = rawToken.trim();
            if (token.isEmpty()) {
                return null; // e.g. trailing/double comma "1,,3" or "1,"
            }
            int dash = token.indexOf('-');
            if (dash < 0) {
                Integer v = parseDisplay(token);
                if (v == null) {
                    return null;
                }
                seen[v - 1] = true;
            } else {
                Integer lo = parseDisplay(token.substring(0, dash).trim());
                Integer hi = parseDisplay(token.substring(dash + 1).trim());
                if (lo == null || hi == null || lo > hi) {
                    return null;
                }
                for (int d = lo; d <= hi; d++) {
                    seen[d - 1] = true;
                }
            }
        }
        return collect(seen);
    }

    /**
     * Format internal slot indices (0-8) as a canonical range string, e.g.
     * {@code [0,1,2,3,8] -> "1-4,9"}. Input is sanitized first, so an empty or
     * out-of-range set yields {@code ""}.
     */
    public static String format(int[] internalSlots) {
        boolean[] seen = new boolean[SlotChooser.HOTBAR_SIZE];
        if (internalSlots != null) {
            for (int s : internalSlots) {
                if (s >= 0 && s < SlotChooser.HOTBAR_SIZE) {
                    seen[s] = true;
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        int run = -1; // start display value of the current run, or -1
        for (int d = MIN_DISPLAY; d <= MAX_DISPLAY + 1; d++) {
            boolean present = d <= MAX_DISPLAY && seen[d - 1];
            if (present && run < 0) {
                run = d;
            } else if (!present && run >= 0) {
                appendRun(sb, run, d - 1);
                run = -1;
            }
        }
        return sb.toString();
    }

    /** Convenience: parse then check validity without keeping the result. */
    public static boolean isValid(String input) {
        return parse(input) != null;
    }

    private static void appendRun(StringBuilder sb, int lo, int hi) {
        if (sb.length() > 0) {
            sb.append(',');
        }
        if (lo == hi) {
            sb.append(lo);
        } else {
            sb.append(lo).append('-').append(hi);
        }
    }

    /** Parse a single display token as an int in [1, 9], or null. */
    private static Integer parseDisplay(String token) {
        if (token.isEmpty()) {
            return null;
        }
        for (int i = 0; i < token.length(); i++) {
            if (!Character.isDigit(token.charAt(i))) {
                return null;
            }
        }
        int value;
        try {
            value = Integer.parseInt(token);
        } catch (NumberFormatException e) {
            return null;
        }
        if (value < MIN_DISPLAY || value > MAX_DISPLAY) {
            return null;
        }
        return value;
    }

    private static int[] collect(boolean[] seen) {
        List<Integer> out = new ArrayList<>();
        for (int s = 0; s < seen.length; s++) {
            if (seen[s]) {
                out.add(s);
            }
        }
        int[] result = new int[out.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = out.get(i);
        }
        return result;
    }
}
