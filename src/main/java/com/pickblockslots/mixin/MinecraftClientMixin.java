// SPDX-License-Identifier: BSD-3-Clause
// Copyright (c) 2026, David C Lawrence
// Authors: David C Lawrence and Claude (Anthropic)

package com.pickblockslots.mixin;

import com.pickblockslots.client.PickPerformer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Steers Pick Block toward the configured reserved hotbar slots (Approach A in
 * DESIGN.md), targeting MC 26.2 / MojMap.
 *
 * <p>In 26.2 the pick is server-authoritative: the client's pick handlers do
 * nothing but send a {@code ServerboundPickItemFrom{Block,Entity}Packet}, and
 * the server chooses the destination hotbar slot. So there is no client-side
 * slot chooser to redirect. Instead this mixin cancels the vanilla pick at the
 * head of {@link Minecraft#pickBlockOrEntity()} and delegates to
 * {@link PickPerformer}, which performs the whole pick client-side into a
 * reserved slot (still 100% client-side, works on any vanilla server).
 *
 * <p>Kept intentionally thin: all game state is public on {@link Minecraft} in
 * 26.2, so the helper reads it via {@code Minecraft.getInstance()} and no
 * {@code @Shadow} is needed here.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftClientMixin {

    @Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
    private void pickblockslots$redirectPick(CallbackInfo ci) {
        if (PickPerformer.tryPick()) {
            ci.cancel();
        }
    }
}
