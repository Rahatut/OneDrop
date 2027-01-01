package com.LesMiserables.OneDrop.health;

import java.util.Optional;

/** Which uploads are accepted. The type is read from the content, not from what the browser claims. */
public final class FileRules {
    public static final int MAX_BYTES = 5 * 1024 * 1024;
    public static final int MAX_FILES = 5;

    private FileRules() {
    }

    public static Optional<String> detectType(byte[] data) {
        if (startsWith(data, '%', 'P', 'D', 'F')) {
            return Optional.of("application/pdf");
        }
        if (startsWith(data, 0x89, 'P', 'N', 'G')) {
            return Optional.of("image/png");
        }
        if (startsWith(data, 0xFF, 0xD8, 0xFF)) {
            return Optional.of("image/jpeg");
        }
        return Optional.empty();
    }

    /** Drops any folder part and control characters, and keeps the name short. */
    public static String safeName(String name) {
        String base = name == null ? "" : name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        base = base.replaceAll("[\\p{Cntrl}\"]", "").trim();
        if (base.isEmpty()) {
            return "report";
        }
        return base.length() > 100 ? base.substring(base.length() - 100) : base;
    }

    private static boolean startsWith(byte[] data, int... prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != (byte) prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
