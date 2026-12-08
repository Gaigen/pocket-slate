package example.phoneaddon.neoforge;

import com.retroconsolemedia.api.neoforge.RegisterPhoneModulesEvent;
import example.phoneaddon.ExamplePhoneModule;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(value = "phone_addon_example", dist = Dist.CLIENT)
public final class ExamplePhoneAddon {
    public ExamplePhoneAddon(IEventBus modBus) {
        modBus.addListener((RegisterPhoneModulesEvent event) ->
                event.register("phone_addon_example", ExamplePhoneModule::new));
    }
}
