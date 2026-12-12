package example.phoneaddon.forge;

import com.retroconsolemedia.api.forge.RegisterPhoneModulesEvent;
import example.phoneaddon.ExamplePhoneModule;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.common.Mod;

@Mod("phone_addon_example")
public final class ExamplePhoneAddon {
    public ExamplePhoneAddon(FMLJavaModLoadingContext context) {
        context.getModEventBus().addListener((RegisterPhoneModulesEvent event) ->
                event.register("phone_addon_example", ExamplePhoneModule::new));
    }
}
