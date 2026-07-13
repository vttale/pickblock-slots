package com.pickblockslots.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Mod Menu entrypoint: supplies the Cloth Config screen for the mod's config
 * button. Registered via the {@code modmenu} entrypoint in fabric.mod.json, so
 * it is only loaded when Mod Menu is present.
 */
public final class ModMenuIntegration implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return ConfigScreenBuilder::create;
    }
}
