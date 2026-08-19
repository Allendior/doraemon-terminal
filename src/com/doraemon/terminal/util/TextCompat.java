package com.doraemon.terminal.util;

public final class TextCompat {

    private static final char VARIATION_SELECTOR_16 = 0xFE0F;

    private TextCompat() {
    }

    public static String forDisplay(String value) {
        if (value == null) {
            return "";
        }

        StringBuffer out = new StringBuffer();
        int i;

        for (i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            // Most modern emoji (faces, animals, objects) arrive as
            // UTF-16 surrogate pairs (outside the Basic Multilingual
            // Plane).
            if (c >= 0xD800 && c <= 0xDBFF
                    && i + 1 < value.length()) {

                char next = value.charAt(i + 1);

                if (next >= 0xDC00 && next <= 0xDFFF) {
                    out.append("[emoji]");
                    i++;
                    continue;
                }
            }

            // Older emoji/symbols (stars, checks, hearts, weather, card
            // suits, dingbats) are single BMP code points and slip past
            // the surrogate-pair check above. The Bold 9900's font
            // generally lacks glyphs for these too, so fall back the
            // same way.
            if (isBmpSymbol(c)) {
                out.append("[emoji]");

                // Swallow a trailing variation selector (U+FE0F) some
                // servers append to request the colorful rendering -
                // it has no glyph on this device either.
                if (i + 1 < value.length()
                        && value.charAt(i + 1) == VARIATION_SELECTOR_16) {
                    i++;
                }

                continue;
            }

            // Normalize punctuation that older BlackBerry fonts sometimes
            // display inconsistently. Escaped as \\uXXXX rather than
            // literal characters to avoid any source-file encoding risk
            // when this gets compiled by the old BlackBerry toolchain.
            if (c == 0x2018 || c == 0x2019) {
                out.append('\'');
            } else if (c == 0x201C || c == 0x201D) {
                out.append('"');
            } else if (c == 0x2013 || c == 0x2014) {
                out.append('-');
            } else if (c == 0x2026) {
                out.append("...");
            } else {
                out.append(c);
            }
        }

        return out.toString();
    }

    private static boolean isBmpSymbol(char c) {
        // Miscellaneous Symbols (weather, stars, hearts, card suits).
        if (c >= 0x2600 && c <= 0x27BF) {
            return true;
        }

        // Dingbats overlap continues into arrows/technical territory
        // that also carries common emoji (heavy check mark, sparkles).
        if (c >= 0x2B00 && c <= 0x2BFF) {
            return true;
        }

        // Misc technical block picks up a few stray emoji (hourglass).
        if (c == 0x231A || c == 0x231B) {
            return true;
        }

        return false;
    }
}
