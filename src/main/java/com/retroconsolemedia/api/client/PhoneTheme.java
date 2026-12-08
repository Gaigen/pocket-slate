package com.retroconsolemedia.api.client;

/** Semantic ARGB colours for an app, the launcher and the display rendered in the player's hand. */
public record PhoneTheme(Surface content, Surface home, Surface display, Control primary) {
    public static final PhoneTheme DEFAULT = new PhoneTheme(
            new Surface(0xFFF3E8D6, 0xFFFFF6E8, 0xFFE9DAC5, 0xFF362C26, 0xFF6D5B4D),
            new Surface(0x282F261E, 0xFF554B3C, 0xEE3F392E, 0xFFFFF3DF, 0xFFD8CBB2),
            new Surface(0xFF322B24, 0xFF40342D, 0xFF49382F, 0xFFF9E8C3, 0xFFD8BC96),
            new Control(0xFF80503A, 0xFF995D41, 0xFFFFF6E8, 0xFF995A3E));

    /**
     * Background, face of a card or field, subdued surface, main text and secondary text.
     * The launcher background is a scrim drawn over the selected wallpaper.
     */
    public record Surface(int background, int card, int subdued, int text, int mutedText) {}

    /** Primary button fill, hover fill, text on the button and focus indicator. */
    public record Control(int fill, int hover, int text, int focus) {}
}
