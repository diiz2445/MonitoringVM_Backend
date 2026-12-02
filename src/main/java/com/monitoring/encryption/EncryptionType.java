package com.monitoring.encryption;

public enum EncryptionType {
    APP,
    PGCRYPTO;

    public static EncryptionType fromPath(String type) {
        if (type == null) throw new IllegalArgumentException("type required");
        return switch (type.toLowerCase()) {
            case "app" -> APP;
            case "pgcrypto" -> PGCRYPTO;
            default -> throw new IllegalArgumentException("Unknown type: " + type + " (use app|pgcrypto)");
        };
    }
}
