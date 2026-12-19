// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.client;

import com.pickblockslots.logic.PickOutcome;
import com.pickblockslots.logic.SlotChooser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Approach A (see DESIGN.md): perform Pick Block entirely client-side so the
 * picked item lands in a configured reserved hotbar slot, rather than letting
 * the 26.2 server pick the destination.
 *
 * <p>All Minecraft state is read through {@link Minecraft#getInstance()} (its
 * {@code hitResult}, {@code level}, {@code player}, and {@code gameMode}
 * fields are public in 26.2), so the mixin can stay a thin cancel-and-delegate
 * shim.
 *
 * <p>Returns {@code true} when it fully handled the pick (the caller must then
 * cancel vanilla), or {@code false} to let vanilla proceed unchanged -- e.g.
 * no reserved slots configured, nothing targeted, or an empty result stack.
 */
public final class PickPerformer {

    /**
     * Reserved slot (0-8) a deferred data-block pick should be redirected to,
     * or -1 if none pending. Set when a Ctrl+pick of a block-entity block is
     * handed to vanilla (whose server round-trip fills the item's data that
     * the client doesn't have); consumed by the mixin on
     * {@code handleSetHeldSlot} when the server reports where it landed. See
     * DESIGN.md Approach A + the data-block fallback to B.
     */
    private static int pendingDataPickSlot = -1;

    private PickPerformer() {
    }

    /** True if a Ctrl+data pick is awaiting the server's slot response. */
    public static boolean hasPendingDataPick() {
        return pendingDataPickSlot >= 0;
    }

    /** The reserved slot a pending data pick should be moved into. */
    public static int consumePendingDataPickSlot() {
        int slot = pendingDataPickSlot;
        pendingDataPickSlot = -1;
        return slot;
    }

    /**
     * Try to handle the current pick. Mirrors the dispatch in
     * {@code Minecraft.pickBlockOrEntity()}: block hits use
     * {@code Block.getCloneItemStack}, entity hits the entity variant.
     */
    public static boolean tryPick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        MultiPlayerGameMode gameMode = mc.gameMode;
        HitResult hit = mc.hitResult;
        if (player == null || level == null || gameMode == null
                || hit == null || hit.getType() == HitResult.Type.MISS) {
            return false;
        }

        // A new pick supersedes any data pick still awaiting the server (it
        // should always have answered by now; this just guarantees a stale
        // request can never hijack an unrelated later held-slot update).
        pendingDataPickSlot = -1;

        boolean creative = player.isCreative();
        SlotChooser chooser = PickBlockSlotsClient.chooser(creative);
        if (!chooser.hasReservedSlots()) {
            return false; // no reservation for this mode -> vanilla behavior
        }

        // includeData mirrors vanilla Ctrl+pick (copy block entity / NBT):
        // Minecraft.pickBlockOrEntity() reads hasControlDown() for this.
        boolean includeData = mc.hasControlDown();

        // Ctrl+pick of a block-entity block (chest, shulker, spawner...): the
        // data to copy lives server-side and is NOT reliably on the client, so
        // we can't build the correct stack here. Fall back to vanilla's
        // server round-trip (Approach B for this case only): stash the
        // reserved slot, let vanilla pick, then the handleSetHeldSlot mixin
        // moves the server-filled item into the reserved slot. Placements
        // only: if the item is already in a hotbar slot, our normal path
        // selects it instead of deferring.
        // Creative only: the server copies block data solely for players
        // with infinite materials; in survival a Ctrl+pick is an ordinary
        // pick (and deferring would wait on a reply that never comes).
        if (creative && includeData && hit instanceof BlockHitResult blockHit
                && level.getBlockState(blockHit.getBlockPos())
                        .hasBlockEntity()) {
            ItemStack preview = resolvePickedStack(mc, level, player, hit,
                    includeData);
            Inventory inventory = player.getInventory();
            if (preview != null && !preview.isEmpty()
                    && findHotbarSlot(inventory, preview) < 0) {
                pendingDataPickSlot = chooser.choose(-1).slot();
            }
            return false; // let vanilla perform the data-correct pick
        }

        ItemStack picked = resolvePickedStack(mc, level, player, hit,
                includeData);
        if (picked == null || picked.isEmpty()) {
            return false; // nothing meaningful to pick -> let vanilla try
        }

        Inventory inv = player.getInventory();
        int existing = findHotbarSlot(inv, picked);

        // Survival can only *place* an item it can obtain -- the SWAP needs
        // the stack to already be somewhere in the inventory. If a placement
        // would be required (item not already in the hotbar) but the item
        // isn't carried, do nothing: don't advance the rotation (choose()
        // mutates LRU/slot-order state) and don't change the selected slot.
        // Let vanilla handle it. Creative always succeeds (infinite items).
        if (!creative && existing < 0
                && inv.findSlotMatchingItem(picked) < 0) {
            return false;
        }

        PickOutcome outcome = chooser.choose(existing);

        switch (outcome.kind()) {
            case SELECT_EXISTING:
                inv.setSelectedSlot(outcome.slot());
                return true;
            case PLACE_INTO_RESERVED:
                placeIntoReserved(mc, gameMode, player, inv, picked,
                        outcome.slot(), creative);
                return true;
            default:
                return false;
        }
    }

    /**
     * Complete a deferred Ctrl+data-block pick. Called from the
     * {@code handleSetHeldSlot} mixin after vanilla's server round-trip has
     * placed the data-correct item into {@code serverSlot} and selected it.
     * Moves that item into the reserved slot and selects it, so the result
     * matches a normal reserved-slot pick. If the reserved slot IS the slot
     * the server chose, nothing to move -- just leave it selected.
     */
    public static void completeDataPick(int serverSlot, int reservedSlot) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        MultiPlayerGameMode gameMode = mc.gameMode;
        if (player == null || gameMode == null) {
            return;
        }
        if (serverSlot < 0 || serverSlot >= SlotChooser.HOTBAR_SIZE
                || reservedSlot < 0
                || reservedSlot >= SlotChooser.HOTBAR_SIZE
                || serverSlot == reservedSlot) {
            return;
        }
        // Already in a reserved slot (e.g. re-picking a data chest that's in
        // the hotbar -- the client-side preview lacks the contents, so it
        // didn't match and we booked a placement): stay put instead of
        // bouncing between reserved slots. choose() on it marks it as just
        // used, same as a normal select-existing pick.
        SlotChooser chooser =
                PickBlockSlotsClient.chooser(player.isCreative());
        for (int slot : chooser.reservedSlots()) {
            if (slot == serverSlot) {
                chooser.choose(serverSlot);
                return;
            }
        }
        Inventory inv = player.getInventory();
        // SWAP the server-chosen hotbar slot into the reserved slot. SWAP's
        // button is the destination hotbar index; the source is the slot the
        // server just filled (a hotbar slot -> container index 36-44).
        int containerSlot = inventoryToContainerSlot(serverSlot);
        gameMode.handleContainerInput(player.inventoryMenu.containerId,
                containerSlot, reservedSlot, ContainerInput.SWAP, player);
        inv.setSelectedSlot(reservedSlot);
    }

    /** Compute the stack this pick would yield, or null if none. */
    private static ItemStack resolvePickedStack(Minecraft mc,
            ClientLevel level, LocalPlayer player, HitResult hit,
            boolean includeData) {
        if (hit instanceof BlockHitResult blockHit) {
            return level.getBlockState(blockHit.getBlockPos())
                    .getCloneItemStack(level, blockHit.getBlockPos(),
                            includeData);
        }
        if (hit instanceof EntityHitResult entityHit) {
            Entity entity = entityHit.getEntity();
            return entity.getPickResult();
        }
        return null;
    }

    /**
     * Find a hotbar slot (0-8) already holding a stack matching
     * {@code picked}, or -1 if none. Only the hotbar is scanned because cases
     * 1/2 in
     * {@link SlotChooser} are about selecting an already-present hotbar item.
     */
    private static int findHotbarSlot(Inventory inv, ItemStack picked) {
        for (int slot = 0; slot < SlotChooser.HOTBAR_SIZE; slot++) {
            if (ItemStack.isSameItemSameComponents(inv.getItem(slot),
                    picked)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * Realize a PLACE_INTO_RESERVED outcome for the given slot. Selection is
     * set only after a placement actually happens, so a no-op pick never
     * changes the held slot. (tryPick already guarantees survival placements
     * have an obtainable item, so the survival branch always places.)
     */
    private static void placeIntoReserved(Minecraft mc,
            MultiPlayerGameMode gameMode, LocalPlayer player, Inventory inv,
            ItemStack picked, int reservedSlot, boolean creative) {
        if (creative) {
            // If the picked item is already in the main inventory, SWAP that
            // stack in (same as survival, and as vanilla creative pick does)
            // instead of conjuring a fresh copy -- otherwise every re-pick
            // leaves another stray stack of the same item behind. The
            // displaced occupant lands in the slot the item came from.
            // (tryPick already ruled out the hotbar, so any match is 9-35.)
            int source = findSmallestStack(inv, picked);
            ItemStack occupant = inv.getItem(reservedSlot);
            boolean displaces = !occupant.isEmpty()
                    && !ItemStack.isSameItemSameComponents(occupant, picked);

            // Wherever the occupant goes, prefer folding it into a matching
            // stack the player already has (so picks never fragment stacks).
            int merge = displaces
                    ? findMergeSlot(inv, occupant, reservedSlot) : -1;

            if (source >= 0 && merge < 0) {
                // Plain swap: occupant lands where the item came from.
                swapIntoReserved(gameMode, player, inv, source, reservedSlot);
                return;
            }

            ItemStack placed = picked.copy();
            if (merge >= 0) {
                ItemStack merged = inv.getItem(merge).copy();
                merged.grow(occupant.getCount());
                creativeSet(gameMode, inv, merge, merged);
            } else if (displaces) {
                // Fresh placement, nothing to merge into: relocate the
                // occupant to a free slot (as vanilla does). If the inventory
                // is completely full, overwrite -- also what vanilla does.
                int free = inv.getFreeSlot();
                if (free >= 0) {
                    creativeSet(gameMode, inv, free, occupant.copy());
                }
            }
            if (source >= 0) {
                // Move the existing stack (not a fresh copy) into the
                // reserved slot and vacate its old spot.
                placed = inv.getItem(source).copy();
                creativeSet(gameMode, inv, source, ItemStack.EMPTY);
            }
            creativeSet(gameMode, inv, reservedSlot, placed);
            inv.setSelectedSlot(reservedSlot);
            return;
        }

        // Survival: swap the item into the reserved slot via a SWAP container
        // action (same protocol as hovering the item and pressing the reserved
        // slot's number key). Defensive guard: source should always be found
        // here (tryPick checked), but if not, do nothing rather than select an
        // empty slot.
        int source = findSmallestStack(inv, picked);
        if (source < 0) {
            return;
        }
        swapIntoReserved(gameMode, player, inv, source, reservedSlot);
    }

    /**
     * Creative-mode set of one inventory slot: update the local inventory
     * (the game-mode call only sends the packet, it does not touch local
     * state), then tell the server. handleCreativeModeItemAdd passes its slot
     * straight into ServerboundSetCreativeModeSlotPacket as the *menu* slot,
     * so it must be the container index (hotbar 36-44), not 0-8. An empty
     * stack clears the slot.
     */
    private static void creativeSet(MultiPlayerGameMode gameMode,
            Inventory inv, int slot, ItemStack stack) {
        inv.setItem(slot, stack.copy());
        gameMode.handleCreativeModeItemAdd(stack.copy(),
                inventoryToContainerSlot(slot));
    }

    /** SWAP inventory slot {@code source} into the reserved hotbar slot. */
    private static void swapIntoReserved(MultiPlayerGameMode gameMode,
            LocalPlayer player, Inventory inv, int source, int reservedSlot) {
        gameMode.handleContainerInput(player.inventoryMenu.containerId,
                inventoryToContainerSlot(source), reservedSlot,
                ContainerInput.SWAP, player);
        inv.setSelectedSlot(reservedSlot);
    }

    /**
     * Find the inventory slot (0-35) holding the SMALLEST stack matching
     * {@code picked}, or -1 if none (ties: lowest slot index). Pulling the
     * smallest partial stack into the hotbar frees inventory space soonest
     * and leaves fewer partial stacks behind -- the same choice hand-refill
     * mods make. Callers have already ruled out the hotbar, so in practice
     * this lands in 9-35.
     */
    private static int findSmallestStack(Inventory inv, ItemStack picked) {
        int best = -1;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack candidate = inv.getItem(slot);
            if (ItemStack.isSameItemSameComponents(candidate, picked)
                    && (best < 0 || candidate.getCount()
                            < inv.getItem(best).getCount())) {
                best = slot;
            }
        }
        return best;
    }

    /**
     * Find an inventory slot (0-35, excluding {@code exclude}) holding a stack
     * of the same item as {@code stack} with room for ALL of it, or -1. Used
     * to fold a displaced item back into a stack the player already has,
     * rather than spreading it across a new slot.
     */
    private static int findMergeSlot(Inventory inv, ItemStack stack,
            int exclude) {
        for (int slot = 0; slot < 36; slot++) {
            if (slot == exclude) {
                continue;
            }
            ItemStack candidate = inv.getItem(slot);
            if (ItemStack.isSameItemSameComponents(candidate, stack)
                    && candidate.getCount() + stack.getCount()
                            <= candidate.getMaxStackSize()) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * Map an {@link Inventory} slot index to its slot index in the player's
     * {@code inventoryMenu}. The player inventory menu lays out slots as:
     * 0 result, 1-4 craft, 5-8 armor, 9-35 main inventory, 36-44 hotbar,
     * 45 offhand. Inventory indices 0-8 are the hotbar (menu 36-44) and 9-35
     * are the main inventory (same menu indices).
     */
    private static int inventoryToContainerSlot(int inventorySlot) {
        if (inventorySlot >= 0 && inventorySlot < SlotChooser.HOTBAR_SIZE) {
            return 36 + inventorySlot;
        }
        return inventorySlot; // main inventory indices coincide (9-35)
    }
}
