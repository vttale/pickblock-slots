// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.client;

import com.pickblockslots.config.ModeConfig;
import com.pickblockslots.config.PickBlockConfig;
import com.pickblockslots.config.SlotRange;
import com.pickblockslots.logic.OrderingPolicy;
import java.util.Optional;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Builds the Cloth Config screen for pickblock-slots. Isolated in its own
 * class so the Cloth Config types are only loaded when the optional mod is
 * present -- {@link ModMenuIntegration} only references this when Cloth Config
 * is on the classpath.
 *
 * <p>Layout: a single category with two expandable sub-categories, "Survival
 * Mode" and "Creative Mode", rather than separate category tabs (whose
 * selected-tab-dimmed styling read as disabled). Reserved slots are entered as
 * a print-style range string ("1-4,9", slots 1-9) and stored internally as
 * 0-8; {@link SlotRange} handles the conversion and validation.
 */
public final class ConfigScreenBuilder {

    private ConfigScreenBuilder() {
    }

    public static Screen create(Screen parent) {
        PickBlockConfig config = PickBlockSlotsClient.config();

        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.literal("Pick Block Slots"))
                .setSavingRunnable(PickBlockSlotsClient::save);

        ConfigEntryBuilder entries = builder.entryBuilder();
        ConfigCategory category = builder.getOrCreateCategory(
                Component.literal("Reserved Slots"));

        category.addEntry(modeSubCategory(
                entries, "Survival Mode", config.survival,
                ModeConfig.defaultSurvival()));
        category.addEntry(modeSubCategory(
                entries, "Creative Mode", config.creative,
                ModeConfig.defaultCreative()));

        return builder.build();
    }

    /** A sub-category (Survival or Creative) with its two settings. */
    private static me.shedaniel.clothconfig2.gui.entries.SubCategoryListEntry
            modeSubCategory(ConfigEntryBuilder entries, String name,
            ModeConfig mode, ModeConfig defaults) {
        SubCategoryBuilder sub = entries
                .startSubCategory(Component.literal(name))
                .setExpanded(true);

        // Reserved slots as a range string, e.g. "1-4,9". Invalid input is
        // rejected via the error supplier so Cloth won't save it; the save
        // consumer re-parses to the internal 0-8 set.
        sub.add(entries
                .startStrField(Component.literal("Reserved slots"),
                        SlotRange.format(mode.reservedSlots))
                .setDefaultValue(SlotRange.format(defaults.reservedSlots))
                .setTooltip(
                        Component.literal(
                                "Hotbar slots (1-9) Pick Block may use."),
                        Component.literal(
                                "Use commas and ranges, e.g. \"1-4,9\"."),
                        Component.literal(
                                "Leave empty for normal vanilla behavior."))
                .setErrorSupplier(ConfigScreenBuilder::validateRange)
                .setSaveConsumer(text -> {
                    int[] parsed = SlotRange.parse(text);
                    if (parsed != null) {
                        mode.reservedSlots = parsed;
                    }
                })
                .build());

        // Ordering policy, with friendly names instead of the enum constants.
        sub.add(entries
                .startEnumSelector(Component.literal("Ordering policy"),
                        OrderingPolicy.class, mode.orderingPolicy)
                .setDefaultValue(defaults.orderingPolicy)
                .setEnumNameProvider(value ->
                        Component.literal(
                                ((OrderingPolicy) value).displayName()))
                .setTooltip(
                        Component.literal(
                                "Which reserved slot to overwrite when more "
                                        + "than one is reserved:"),
                        Component.literal(
                                "Least Recently Used: overwrite the slot you "
                                        + "picked into longest ago, so your "
                                        + "most recent picks survive."),
                        Component.literal(
                                "Slot Order: cycle through the reserved slots "
                                        + "in order, low to high."))
                .setSaveConsumer(value -> mode.orderingPolicy = value)
                .build());

        return sub.build();
    }

    /** Error supplier: empty (no error) when the range string parses. */
    private static Optional<Component> validateRange(String text) {
        if (SlotRange.isValid(text)) {
            return Optional.empty();
        }
        return Optional.of(Component.literal(
                "Enter slots 1-9 as a list/ranges, e.g. \"1-4,9\"."));
    }
}
