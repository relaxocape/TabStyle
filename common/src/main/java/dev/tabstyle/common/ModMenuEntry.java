package dev.tabstyle.common;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

import java.lang.reflect.Proxy;

/**
 * Puts the menu behind Mod Menu's settings button. OneConfig reads the same entry point for its mod cards. Screens
 * have a different class name on every Minecraft version, so the factory is built at run time.
 */
public final class ModMenuEntry implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return (ConfigScreenFactory<?>) Proxy.newProxyInstance(ModMenuEntry.class.getClassLoader(),
                new Class<?>[]{ConfigScreenFactory.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "create":
                            return TabStyle.entry() == null ? null : TabStyle.entry().menuScreen(args[0]);
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "equals":
                            return proxy == args[0];
                        case "toString":
                            return "TabStyle menu";
                        default:
                            return null;
                    }
                });
    }
}
