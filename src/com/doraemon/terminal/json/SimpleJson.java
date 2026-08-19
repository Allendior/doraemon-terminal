package com.doraemon.terminal.json;

import com.doraemon.terminal.settings.DoraemonSettings;

public final class SimpleJson {

    private SimpleJson() {
    }

    public static String makeMessageRequest(
            DoraemonSettings settings, String message) {

        StringBuffer system = new StringBuffer();
        system.append("You are Doraemon, the personal AI companion ");
        system.append("of ");
        system.append(settings.getOwnerName());
        system.append(", speaking inside Doraemon Terminal on a ");
        system.append("BlackBerry Bold 9900. Always identify as ");
        system.append("Doraemon. Reply in ");
        system.append(settings.getReplyLanguage());
        system.append(". Prefer concise plain text suitable for a small ");
        system.append("screen. Avoid Markdown tables. Use simple punctuation. ");
        system.append("Use emoji sparingly because this device may not render ");
        system.append("modern emoji correctly.");

        return "{\"model\":\"" + DoraemonSettings.MODEL
                + "\",\"messages\":["
                + "{\"role\":\"system\",\"content\":\""
                + escape(system.toString())
                + "\"},"
                + "{\"role\":\"user\",\"content\":\""
                + escape(message)
                + "\"}],\"stream\":false}";
    }

    public static String extractResponseText(String json) {
        if (json == null) {
            return "";
        }

        String content = findStringValue(json, "content");
        if (content != null) {
            return content;
        }

        String message = findStringValue(json, "message");
        if (message != null) {
            return message;
        }

        return json.trim();
    }

    public static String escape(String value) {
        if (value == null) {
            return "";
        }

        StringBuffer out = new StringBuffer();
        int i;

        for (i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            switch (c) {
                case '\\':
                    out.append("\\\\");
                    break;

                case '"':
                    out.append("\\\"");
                    break;

                case '\n':
                    out.append("\\n");
                    break;

                case '\r':
                    out.append("\\r");
                    break;

                case '\t':
                    out.append("\\t");
                    break;

                default:
                    if (c >= 32) {
                        out.append(c);
                    }
                    break;
            }
        }

        return out.toString();
    }

    private static boolean isJsonWhitespace(char c) {
        return c == ' ' || c == '\t' || c == '\r' || c == '\n';
    }

    private static String findStringValue(String json, String key) {
        String needle = "\"" + key + "\"";
        int keyIndex = json.indexOf(needle);

        if (keyIndex < 0) {
            return null;
        }

        int colon = json.indexOf(':', keyIndex + needle.length());

        if (colon < 0) {
            return null;
        }

        int quote = colon + 1;

        while (quote < json.length()
                && isJsonWhitespace(json.charAt(quote))) {
            quote++;
        }

        if (quote >= json.length()
                || json.charAt(quote) != '"') {
            return null;
        }

        quote++;

        StringBuffer value = new StringBuffer();
        boolean escaping = false;
        int i;

        for (i = quote; i < json.length(); i++) {
            char c = json.charAt(i);

            if (escaping) {
                if (c == 'u') {
                    // Standard JSON \\uXXXX escape - decode the 4 hex
                    // digits into the real UTF-16 char instead of
                    // leaving the literal "uXXXX" text behind. This is
                    // required for non-ASCII replies (Hindi/Devanagari,
                    // emoji surrogate pairs, etc.) since most JSON
                    // serializers escape anything outside ASCII.
                    if (i + 4 < json.length()) {
                        String hex = json.substring(i + 1, i + 5);
                        try {
                            value.append((char) Integer.parseInt(hex, 16));
                            i += 4;
                        } catch (NumberFormatException nfe) {
                            value.append('u');
                        }
                    } else {
                        value.append('u');
                    }
                } else {
                    switch (c) {
                        case 'n': value.append('\n'); break;
                        case 'r': value.append('\r'); break;
                        case 't': value.append('\t'); break;
                        case '"': value.append('"'); break;
                        case '\\': value.append('\\'); break;
                        case '/': value.append('/'); break;
                        default: value.append(c); break;
                    }
                }
                escaping = false;

            } else if (c == '\\') {
                escaping = true;

            } else if (c == '"') {
                return value.toString();

            } else {
                value.append(c);
            }
        }

        return null;
    }
}
