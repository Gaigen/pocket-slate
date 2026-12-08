package com.retroconsolemedia.api.client;

@FunctionalInterface
public interface PhoneWidgetRegistrar {
    /** Registers a home-screen widget under a unique, namespaced ID. */
    void register(PhoneWidget widget);
}
