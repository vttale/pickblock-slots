package com.pickblockslots.client;

import com.pickblockslots.config.ModeConfig;
import com.pickblockslots.config.PickBlockConfig;
import com.pickblockslots.logic.OrderingPolicy;
import com.pickblockslots.logic.SlotChooser;
import java.util.ArrayList;
import java.util.List;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Builds the Cloth Config screen for pickblock-slots. Isolated in its own
 * class so that the Cloth Config types are only loaded when the optional mod
 * is present -- {@link ModMenuIntegration} only references this when Cloth
 * Config is on the classpath.
 *
 * <p>Reserved slots are shown to the user as 1-9 (hotbar keys) but stored
 * internally as 0-8; this class does the +/-1 conversion at the boundary.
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

        addModeCategory(builder, entries, "Survival", config.survival);
        addModeCategory(builder, entries, "Creative", config.creative);

        return builder.build();
    }

    /** One category (Survival or Creative) with its two settings. */
    private static void addModeCategory(ConfigBuilder builder,
            ConfigEntryBuilder entries, String name, ModeConfig mode) {
        ConfigCategory category =
                builder.getOrCreateCategory(Component.literal(name));

        // Reserved slots, shown as 1-9. Save consumer converts back to 0-8,
        // sanitizes, and writes into the mode config.
        category.addEntry(entries
                .startIntList(Component.literal("Reserved slots (1-9)"),
                        toDisplayList(mode.reservedSlots))
                .setDefaultValue(toDisplayList(mode.reservedSlots))
                .setTooltip(Component.literal(
                        "Hotbar slots Pick Block may use, 1-9. Empty means "
                                + "vanilla behavior for this mode."))
                .setSaveConsumer(list ->
                        mode.reservedSlots = fromDisplayList(list))
                .build());

        // Ordering policy.
        category.addEntry(entries
                .startEnumSelector(Component.literal("Ordering policy"),
                        OrderingPolicy.class, mode.orderingPolicy)
                .setDefaultValue(mode.orderingPolicy)
                .setTooltip(Component.literal(
                        "How to choose which reserved slot to overwrite when "
                                + "more than one is reserved."))
                .setSaveConsumer(value -> mode.orderingPolicy = value)
                .build());
    }

    /** 0-8 internal indices -> 1-9 display values. */
    private static List<Integer> toDisplayList(int[] slots) {
        List<Integer> out = new ArrayList<>();
        for (int s : slots) {
            out.add(s + 1);
        }
        return out;
    }

    /**
     * 1-9 display values -> sanitized 0-8 internal indices: shift down, keep
     * only values in [0, HOTBAR_SIZE), dedupe, ascending.
     */
    private static int[] fromDisplayList(List<Integer> display) {
        boolean[] seen = new boolean[SlotChooser.HOTBAR_SIZE];
        for (Integer v : display) {
            if (v == null) {
                continue;
            }
            int idx = v - 1;
            if (idx >= 0 && idx < SlotChooser.HOTBAR_SIZE) {
                seen[idx] = true;
            }
        }
        int count = 0;
        for (boolean b : seen) {
            if (b) {
                count++;
            }
        }
        int[] result = new int[count];
        int i = 0;
        for (int s = 0; s < SlotChooser.HOTBAR_SIZE; s++) {
            if (seen[s]) {
                result[i++] = s;
            }
        }
        return result;
    }
}
