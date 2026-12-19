// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.mixin;

import com.pickblockslots.client.PickPerformer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Completes a deferred Ctrl+pick of a data-bearing block (Approach B fallback,
 * see DESIGN.md / {@link PickPerformer}). Such picks are handed to vanilla so
 * the server fills the block-entity data the client lacks; the server then
 * reports the destination via {@link ClientboundSetHeldSlotPacket}. We let
 * vanilla apply that selection, then move the now-data-correct item into the
 * reserved slot.
 *
 * <p>Injected at TAIL so the vanilla handler has already selected the
 * server-chosen slot before we read and redirect it. Only acts when a data
 * pick is actually pending, so normal held-slot updates are untouched.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    @Inject(method = "handleSetHeldSlot", at = @At("TAIL"))
    private void pickblockslots$redirectDataPick(
            ClientboundSetHeldSlotPacket packet, CallbackInfo ci) {
        if (PickPerformer.hasPendingDataPick()) {
            int reserved = PickPerformer.consumePendingDataPickSlot();
            PickPerformer.completeDataPick(packet.slot(), reserved);
        }
    }
}
