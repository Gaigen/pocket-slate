package com.retroconsolemedia.api.forge;

import com.retroconsolemedia.api.client.PhoneModule;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.event.IModBusEvent;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Posted on each Forge mod's mod bus on the client during phone setup. */
public final class RegisterPhoneModulesEvent extends Event implements IModBusEvent {
    private final BiConsumer<String, Supplier<? extends PhoneModule>> registration;

    public RegisterPhoneModulesEvent(BiConsumer<String, Supplier<? extends PhoneModule>> registration) {
        this.registration = registration;
    }

    public void register(String provider, Supplier<? extends PhoneModule> module) {
        registration.accept(Objects.requireNonNull(provider, "provider"), Objects.requireNonNull(module, "module"));
    }
}
