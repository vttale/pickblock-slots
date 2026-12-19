// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * The brain of pickblock-slots: decides, for a single Pick Block action, which
 * hotbar slot the picked item should end up in.
 *
 * <p>Deliberately free of any Minecraft API so it can be exhaustively unit
 * tested. The mixin layer feeds it the current hotbar state and turns the
 * returned {@link PickOutcome} into a concrete game action.
 *
 * <p>Decision logic (see DESIGN.md):
 * <ol>
 *   <li>Picked item already in a reserved slot -> SELECT that slot.</li>
 *   <li>Picked item already in a non-reserved hotbar slot -> SELECT it in
 *       place (respect intentional placements; never clobber).</li>
 *   <li>Otherwise -> PLACE into a reserved slot chosen by the ordering policy,
 *       and make it active.</li>
 * </ol>
 *
 * <p>LRU state is tracked here: every time a reserved slot is chosen or
 * selected it is marked most-recently-used, so the chooser survives across
 * many picks within a session. The chooser is single-threaded (called from the
 * client/render thread) so it is intentionally not synchronized.
 */
public final class SlotChooser {

    /** Number of hotbar slots in vanilla Minecraft. */
    public static final int HOTBAR_SIZE = 9;

    private OrderingPolicy policy;

    /**
     * Reserved slot indices, ascending, deduplicated, each in
     * [0, HOTBAR_SIZE).
     */
    private int[] reserved;

    /**
     * Reserved slots ordered most-recently-used first, for LRU selection.
     * Always a permutation of {@link #reserved}.
     */
    private final List<Integer> usageOrder = new ArrayList<>();

    /**
     * SLOT_ORDER cursor: the reserved slot most recently *placed into*, or -1
     * if none placed yet this session. Kept separate from {@link #usageOrder}
     * (which is seeded with every reserved slot on configure, so it can't tell
     * "placed" from "merely reserved"). The first SLOT_ORDER placement must be
     * the lowest reserved slot, which -1 gives us.
     */
    private int lastPlaced = -1;

    public SlotChooser(OrderingPolicy policy, int[] reservedSlots) {
        this.policy = policy == null ? OrderingPolicy.LRU : policy;
        setReservedSlots(reservedSlots);
    }

    /**
     * Decide what to do for a pick.
     *
     * @param pickedSlotInHotbar the hotbar slot (0-8) already containing an
     *        item that matches the picked item, or -1 if the picked item is
     *        not currently in the hotbar. The mixin computes this by scanning
     *        the hotbar for a stack matching the pick target.
     * @return the action the caller should perform
     * @throws IllegalStateException if no slots are reserved and a placement
     *         is required; callers should guard against an empty reserved set
     *         (the mod treats "no reserved slots" as "fall back to vanilla").
     */
    public PickOutcome choose(int pickedSlotInHotbar) {
        // Cases 1 & 2: the item is already somewhere in the hotbar. Select it
        // in place.
        if (pickedSlotInHotbar >= 0 && pickedSlotInHotbar < HOTBAR_SIZE) {
            if (isReserved(pickedSlotInHotbar)) {
                // Case 1: touching a reserved slot counts as using it.
                markUsed(pickedSlotInHotbar);
            }
            // Case 2: non-reserved hotbar slot -- select in place, no LRU
            // update.
            return PickOutcome.selectExisting(pickedSlotInHotbar);
        }

        // Case 3: must place into a reserved slot.
        if (reserved.length == 0) {
            throw new IllegalStateException(
                    "choose() requires a placement but no slots are "
                            + "reserved; callers must fall back to vanilla "
                            + "when reserved set is empty");
        }
        int target = pickTargetForPlacement();
        markUsed(target);
        lastPlaced = target;
        return PickOutcome.placeIntoReserved(target);
    }

    /**
     * Choose which reserved slot to overwrite for a placement, per policy.
     * LRU takes the tail of {@link #usageOrder} (least-recently used);
     * SLOT_ORDER advances past {@link #lastPlaced} in ascending index order.
     */
    private int pickTargetForPlacement() {
        if (policy == OrderingPolicy.SLOT_ORDER) {
            // First reserved slot strictly greater than the last placed; wrap
            // to the lowest. lastPlaced == -1 (nothing placed) yields the
            // lowest slot.
            for (int slot : reserved) {
                if (slot > lastPlaced) {
                    return slot;
                }
            }
            return reserved[0];
        }
        // LRU: least-recently-used is the tail of usageOrder. usageOrder
        // always contains every reserved slot, so this is safe when
        // reserved.length > 0.
        return usageOrder.get(usageOrder.size() - 1);
    }

    /** Mark a slot most-recently-used (move to front of usageOrder). */
    private void markUsed(int slot) {
        usageOrder.remove(Integer.valueOf(slot));
        usageOrder.add(0, slot);
    }

    private boolean isReserved(int slot) {
        for (int r : reserved) {
            if (r == slot) return true;
        }
        return false;
    }

    // ---- configuration mutators (called when config changes) ----

    public void setPolicy(OrderingPolicy policy) {
        this.policy = policy == null ? OrderingPolicy.LRU : policy;
    }

    /**
     * Update the reserved set. Input is sanitized: values outside
     * [0, HOTBAR_SIZE) are dropped and duplicates removed; result is sorted
     * ascending. LRU history is preserved for slots that remain reserved, with
     * newly-added slots appended as least-recently-used so an existing slot is
     * overwritten first.
     */
    public void setReservedSlots(int[] slots) {
        // Sanitize: dedupe, bound, sort ascending.
        boolean[] seen = new boolean[HOTBAR_SIZE];
        int count = 0;
        if (slots != null) {
            for (int s : slots) {
                if (s >= 0 && s < HOTBAR_SIZE && !seen[s]) {
                    seen[s] = true;
                    count++;
                }
            }
        }
        int[] clean = new int[count];
        int idx = 0;
        for (int s = 0; s < HOTBAR_SIZE; s++) {
            if (seen[s]) clean[idx++] = s;
        }
        this.reserved = clean;

        // Rebuild usageOrder: keep prior ordering for surviving slots
        // (most-recent first), then append any newly-reserved slots as
        // least-recently-used.
        List<Integer> rebuilt = new ArrayList<>();
        for (Integer s : usageOrder) {
            if (s >= 0 && s < HOTBAR_SIZE && seen[s]) {
                rebuilt.add(s);
                seen[s] = false; // consumed
            }
        }
        for (int s = 0; s < HOTBAR_SIZE; s++) {
            if (seen[s]) rebuilt.add(s);
        }
        usageOrder.clear();
        usageOrder.addAll(rebuilt);
    }

    // ---- accessors (mostly for tests / debugging) ----

    public OrderingPolicy policy() {
        return policy;
    }

    public int[] reservedSlots() {
        return reserved.clone();
    }

    public boolean hasReservedSlots() {
        return reserved.length > 0;
    }

    /** Reserved slots most-recently-used first; copy, for tests. */
    public List<Integer> usageOrderView() {
        return new ArrayList<>(usageOrder);
    }
}
