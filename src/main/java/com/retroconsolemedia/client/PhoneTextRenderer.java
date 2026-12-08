package com.retroconsolemedia.client;

public final class PhoneTextRenderer {
    private static boolean flat;

    private PhoneTextRenderer() {}

    public static boolean shadow(boolean requested) {
        return requested && !flat;
    }

    static void withoutShadow(Runnable render) {
        boolean previous = flat;
        flat = true;
        try {
            render.run();
        } finally {
            flat = previous;
        }
    }
}
