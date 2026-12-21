package com.terraformersmc.modmenu.api;

/** Compile-time stand-in. The real parameter and result are Minecraft screens. */
@FunctionalInterface
public interface ConfigScreenFactory<S> {
    S create(Object parent);
}
