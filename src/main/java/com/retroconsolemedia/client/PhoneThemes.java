package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneTheme;
import com.retroconsolemedia.api.client.PhoneTheme.Control;
import com.retroconsolemedia.api.client.PhoneTheme.Surface;
import net.minecraft.network.chat.Component;

import java.util.Locale;

enum PhoneThemes {
    PAPER(PhoneTheme.DEFAULT),
    GRAPHITE(new PhoneTheme(
            new Surface(0xFF242B35, 0xFF313C4A, 0xFF3B495A, 0xFFF0F4FA, 0xFFC0CCDB),
            new Surface(0x68203248, 0xFF3D4B5D, 0xEE2E3948, 0xFFF0F4FA, 0xFFC4D1E2),
            new Surface(0xFF1D2634, 0xFF293748, 0xFF304156, 0xFFE4F0FF, 0xFFB4CCEB),
            new Control(0xFFAAC9F0, 0xFFC1DAFA, 0xFF1C2A3B, 0xFFBCD7F9))),
    FOREST(new PhoneTheme(
            new Surface(0xFF202F28, 0xFF31443A, 0xFF3C5447, 0xFFF0F2E0, 0xFFC4D2BC),
            new Surface(0x51202F29, 0xFF40574B, 0xEE2D4237, 0xFFF0F2E0, 0xFFD1DEC8),
            new Surface(0xFF1C2A24, 0xFF2A3B31, 0xFF33483B, 0xFFECF2DE, 0xFFBFD8BD),
            new Control(0xFFA8D1AD, 0xFFBFE4C3, 0xFF223829, 0xFFC0E2C3)));

    final PhoneTheme palette;

    PhoneThemes(PhoneTheme palette) {
        this.palette = palette;
    }

    Component title() {
        return Component.translatable("screen.retroconsole_media.theme." + name().toLowerCase(Locale.ROOT));
    }
}
