package com.retroconsolemedia.api.client;

/** Fabric client entrypoint for supplying phone apps and widgets. */
@FunctionalInterface
public interface PhoneModule {
    String ENTRYPOINT = "retroconsole_media:phone_apps";

    void registerApps(PhoneAppRegistrar registrar);

    default void registerWidgets(PhoneWidgetRegistrar registrar) {}

    default void registerHeldApps(java.util.function.Consumer<PhoneHeldApp> registrar) {}
}
