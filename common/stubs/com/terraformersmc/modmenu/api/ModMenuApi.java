package com.terraformersmc.modmenu.api;

/** Compile-time stand-in for Mod Menu's interface. Not packaged; the real one comes with Mod Menu. */
public interface ModMenuApi {
    default ConfigScreenFactory<?> getModConfigScreenFactory() {
        return null;
    }
}
