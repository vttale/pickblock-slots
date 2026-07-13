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

    private PickPerformer() {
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

        boolean creative = player.isCreative();
        SlotChooser chooser = PickBlockSlotsClient.chooser(creative);
        if (!chooser.hasReservedSlots()) {
            return false; // no reservation for this mode -> vanilla behavior
        }

        // includeData mirrors vanilla Ctrl+pick (copy block entity / NBT):
        // Minecraft.pickBlockOrEntity() reads hasControlDown() for this.
        boolean includeData = mc.hasControlDown();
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
            // Creative: update the local inventory (the game-mode call below
            // only sends the packet, it does not touch local state), then tell
            // the server. handleCreativeModeItemAdd passes its slot argument
            // straight into ServerboundSetCreativeModeSlotPacket as the *menu*
            // slot, so it must be the container index (36-44), not 0-8.
            inv.setItem(reservedSlot, picked.copy());
            gameMode.handleCreativeModeItemAdd(picked.copy(),
                    inventoryToContainerSlot(reservedSlot));
            inv.setSelectedSlot(reservedSlot);
            return;
        }

        // Survival: swap the item into the reserved slot via a SWAP container
        // action (same protocol as hovering the item and pressing the reserved
        // slot's number key). Defensive guard: source should always be found
        // here (tryPick checked), but if not, do nothing rather than select an
        // empty slot.
        int source = inv.findSlotMatchingItem(picked);
        if (source < 0) {
            return;
        }
        int containerSlot = inventoryToContainerSlot(source);
        gameMode.handleContainerInput(player.inventoryMenu.containerId,
                containerSlot, reservedSlot, ContainerInput.SWAP, player);
        inv.setSelectedSlot(reservedSlot);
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
