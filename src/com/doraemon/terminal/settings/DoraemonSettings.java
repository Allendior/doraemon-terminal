package com.doraemon.terminal.settings;

public final class DoraemonSettings {

    public static final String DEFAULT_OWNER_NAME = "Allen Dior";
    public static final String DEFAULT_HOST = "192.168.0.196";
    public static final int DEFAULT_PORT = 8642;
    public static final String DEFAULT_PATH = "/v1/chat/completions";
    public static final String DEFAULT_API_KEY = "doraemon-bold-9900";
    public static final String DEFAULT_LANGUAGE = "English";
    public static final String MODEL = "hermes-agent";

    private final String ownerName;
    private final String host;
    private final int port;
    private final String path;
    private final String apiKey;
    private final String replyLanguage;

    public DoraemonSettings(String ownerName,
            String host,
            int port,
            String path,
            String apiKey,
            String replyLanguage) {

        this.ownerName = normalizeOwner(ownerName);
        this.host = normalizeHost(host);
        this.port = port;
        this.path = normalizePath(path);
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.replyLanguage = normalizeLanguage(replyLanguage);
    }

    public static DoraemonSettings defaults() {
        return new DoraemonSettings(
                DEFAULT_OWNER_NAME,
                DEFAULT_HOST,
                DEFAULT_PORT,
                DEFAULT_PATH,
                DEFAULT_API_KEY,
                DEFAULT_LANGUAGE);
    }

    public String getOwnerName() {
        return ownerName;
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public String getPath() {
        return path;
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getReplyLanguage() {
        return replyLanguage;
    }

    public String getHttpUrl() {
        return "http://" + host + ":" + port + path;
    }

    public String getBlackBerryConnectionUrl() {
        return getHttpUrl() + ";interface=wifi";
    }

    public String getHealthUrl() {
        return "http://" + host + ":" + port + "/health";
    }

    public String getBlackBerryHealthUrl() {
        return getHealthUrl() + ";interface=wifi";
    }

    public String getConnectionLabel() {
        return host + ":" + port;
    }

    private static String normalizeOwner(String value) {
        if (value == null || value.trim().length() == 0) {
            return DEFAULT_OWNER_NAME;
        }
        return value.trim();
    }

    private static String normalizeLanguage(String value) {
        if (value == null || value.trim().length() == 0) {
            return DEFAULT_LANGUAGE;
        }
        return value.trim();
    }

    private static String normalizeHost(String value) {
        if (value == null) {
            return DEFAULT_HOST;
        }

        String v = value.trim();

        if (v.startsWith("http://")) {
            v = v.substring(7);
        } else if (v.startsWith("https://")) {
            v = v.substring(8);
        }

        int slash = v.indexOf('/');
        if (slash >= 0) {
            v = v.substring(0, slash);
        }

        int colon = v.indexOf(':');
        if (colon >= 0) {
            v = v.substring(0, colon);
        }

        if (v.length() == 0) {
            return DEFAULT_HOST;
        }

        return v;
    }

    private static String normalizePath(String value) {
        if (value == null || value.trim().length() == 0) {
            return DEFAULT_PATH;
        }

        String v = value.trim();
        if (!v.startsWith("/")) {
            v = "/" + v;
        }
        return v;
    }
}
