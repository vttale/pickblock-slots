package com.pickblockslots.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Steers Pick Block toward the configured reserved hotbar slots.
 *
 * <p>Targets MC 26.2, which uses official Mojang mappings (MojMap) -- there is
 * no Yarn/intermediary layer. The names below were read from the actual 26.2
 * client jar; see the mapping table in the handler sketch. Handler bodies are
 * not written yet: this class only establishes the injection point.
 *
 * <p>26.2 pick flow (from the client jar, MojMap):
 * <ul>
 *   <li>{@code Minecraft.pickBlockOrEntity()} is the entry point (was the
 *       Yarn {@code doItemPick}). It calls {@code pick(float)} and then routes
 *       to the game-mode handlers below.</li>
 *   <li>{@code MultiPlayerGameMode.handlePickItemFromBlock(BlockPos, boolean)}
 *       and {@code handlePickItemFromEntity(Entity, boolean)} do the actual
 *       pick. NOTE: this is a real API change from the design's assumed
 *       {@code pickFromInventory(int)} -- the destination-slot logic now lives
 *       inside these handlers and the server-bound packets
 *       {@code ServerboundPickItemFromBlockPacket} /
 *       {@code ...FromEntityPacket}.</li>
 *   <li>{@code Inventory.getSuitableHotbarSlot()} is the vanilla
 *       destination-slot chooser (was Yarn {@code getSwappableHotbarSlot}).
 *       Redirecting this is still the cleanest way to force our reserved
 *       slot.</li>
 *   <li>Slot selection: {@code Inventory.getSelectedSlot()} /
 *       {@code setSelectedSlot(int)} (the field is {@code selected}).</li>
 * </ul>
 *
 * <p>Both redirects funnel through
 * {@link com.pickblockslots.client.PickBlockSlotsClient#chooser(boolean)},
 * passing whether the player is in creative, so the LRU/slot-order decision
 * lives in one tested place and each mode keeps its own reserved set and
 * rotation state. When the reserved set is empty, defer to vanilla.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftClientMixin {

    // Yarn (design) -> real MojMap 26.2 name, verified from the client jar:
    //   MinecraftClient            -> net.minecraft.client.Minecraft
    //   doItemPick                 -> pickBlockOrEntity()  [+ pick(float)]
    //   PlayerInventory            -> world.entity.player.Inventory
    //   getSwappableHotbarSlot     -> Inventory.getSuitableHotbarSlot()
    //   inventory.selectedSlot     -> Inventory.get/setSelectedSlot(int)
    //   interactionManager         -> MultiPlayerGameMode
    //   pickFromInventory(int)     -> (gone) handlePickItemFromBlock/Entity
    //
    // TODO(26.2): the pick path changed shape vs the design. Re-derive the
    // injection points against handlePickItemFromBlock/Entity and the
    // ServerboundPickItem* packets, then add handlers:
    //
    //   @Redirect(
    //       method = "...",   // within the pick handler
    //       at = @At(value = "INVOKE",
    //               target = "Lnet/minecraft/world/entity/player/Inventory;"
    //                      + "getSuitableHotbarSlot()I"))
    //   private int pickblockslots$chooseReservedSlot(Inventory inv) {
    //       ...
    //   }
    //
    // Handler logic sketch (unchanged in spirit):
    //   boolean creative = <player is in creative>;
    //   var chooser = PickBlockSlotsClient.chooser(creative);
    //   if (!chooser.hasReservedSlots()) return vanilla();   // fall back
    //   int existing = scanHotbarForMatch(pickedStack);      // -1 if absent
    //   PickOutcome o = chooser.choose(existing);
    //   switch (o.kind()) {
    //     case SELECT_EXISTING      -> inventory.setSelectedSlot(o.slot());
    //     case PLACE_INTO_RESERVED  -> creative ? creativeSet(...)
    //                                            : swapInto(o.slot());
    //   }
}
