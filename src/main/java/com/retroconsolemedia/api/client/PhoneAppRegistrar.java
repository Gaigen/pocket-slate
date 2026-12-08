package com.retroconsolemedia.api.client;

@FunctionalInterface
public interface PhoneAppRegistrar {
    /** Registers an app under a unique, namespaced ID. */
    void register(PhoneApp app);
}
