package tn.essths.rh.candidature.util;

/** Reads a setting from -Dkey=value first, then from the environment, then falls back to a default. */
public final class Config {

    private Config() {
    }

    public static String get(String key, String defaultValue) {
        String value = System.getProperty(key);
        if (value == null || value.isBlank()) {
            value = System.getenv(key);
        }
        return (value == null || value.isBlank()) ? defaultValue : value.trim();
    }
}
