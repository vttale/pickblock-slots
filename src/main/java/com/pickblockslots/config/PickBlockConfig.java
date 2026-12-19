// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.config;

/**
 * Top-level config holder for pickblock-slots. Holds a separate
 * {@link ModeConfig} for survival and creative, since the user reserves
 * different slots in each mode (see {@link ModeConfig}). Kept free of Cloth
 * Config types so the core mod can compile and run without the optional config
 * UI; the Cloth/Mod Menu integration (see {@code client} package) reads and
 * writes these fields.
 *
 * <p>Persistence is intentionally simple and not yet wired -- see STATUS.md.
 */
public final class PickBlockConfig {

    /** Settings used when the player is in survival (or adventure) mode. */
    public ModeConfig survival = ModeConfig.defaultSurvival();

    /** Settings used when the player is in creative mode. */
    public ModeConfig creative = ModeConfig.defaultCreative();

    /** Return the settings for the given mode. */
    public ModeConfig forMode(boolean isCreative) {
        return isCreative ? creative : survival;
    }
}
