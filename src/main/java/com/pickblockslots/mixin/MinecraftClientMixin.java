package com.pickblockslots.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Steers Pick Block toward the configured reserved hotbar slots.
 *
 * <p><b>IMPORTANT -- mappings not yet verified for 26.2.</b> The method
 * targets below are written against current Yarn conventions and MUST be
 * checked against the real 26.2 mappings before this will compile/inject. Each
 * target is marked TODO(26.2). See STATUS.md for the verification checklist.
 *
 * <p>Plan (from DESIGN.md):
 * <ul>
 *   <li>Redirect the {@code getSwappableHotbarSlot()} call inside
 *       {@code addPickBlock} to return our chosen reserved slot. Fixes
 *       creative and the "already in hotbar" cases, which resolve
 *       client-side.</li>
 *   <li>Redirect the {@code interactionManager.pickFromInventory(int)} call so
 *       the survival "item in inventory, not hotbar" case is performed as a
 *       hotbar SWAP click ({@code ClickSlotC2SPacket} +
 *       {@code SlotActionType.SWAP}) into the reserved slot, instead of
 *       relying on the server's own destination choice.</li>
 * </ul>
 *
 * <p>Both redirects funnel through
 * {@link com.pickblockslots.client.PickBlockSlotsClient#chooser(boolean)},
 * passing whether the player is in creative, so the LRU/slot-order decision
 * lives in one tested place and each mode keeps its own reserved set and
 * rotation state. When the reserved set is empty, defer to vanilla.
 *
 * <p>The concrete {@code @Redirect}/{@code @WrapOperation} handlers are
 * omitted here on purpose: writing them against unverified descriptors would
 * produce confidently-wrong code. This class currently only establishes the
 * injection point; the handler bodies are the first thing to add once 26.2
 * Yarn mappings are pinned in gradle.properties.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

    // TODO(26.2): verify these Yarn names/descriptors, then add handlers:
    //
    //   @Redirect(
    //       method = "doItemPick",   // MinecraftClient#doItemPick()V
    //       at = @At(value = "INVOKE",
    //               target = "Lnet/minecraft/entity/player/PlayerInventory;"
    //                      + "getSwappableHotbarSlot()I"))
    //   private int pickblockslots$chooseReservedSlot(PlayerInventory inv) {
    //       ...
    //   }
    //
    //   @Redirect(
    //       method = "doItemPick",
    //       at = @At(value = "INVOKE",
    //               target = "Lnet/minecraft/client/network/"
    //                      + "ClientPlayerInteractionManager;"
    //                      + "pickFromInventory(I)V"))
    //   private void pickblockslots$pickViaSwap(
    //           ClientPlayerInteractionManager mgr, int sourceSlot) {
    //       ...
    //   }
    //
    // Handler logic sketch:
    //   boolean creative = client.interactionManager.hasCreativeInventory();
    //   var chooser = PickBlockSlotsClient.chooser(creative);
    //   if (!chooser.hasReservedSlots()) return vanilla();   // fall back
    //   int existing = scanHotbarForMatch(pickedStack);      // -1 if absent
    //   PickOutcome o = chooser.choose(existing);
    //   switch (o.kind()) {
    //     case SELECT_EXISTING      -> inventory.selectedSlot = o.slot();
    //     case PLACE_INTO_RESERVED  -> creative ? clickCreativeStack(...)
    //                                            : swapInto(o.slot());
    //   }
}
