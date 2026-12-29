package com.LesMiserables.OneDrop.common;

import com.LesMiserables.OneDrop.common.error.ApiException;

public final class Phone {
    private Phone() {
    }

    /** Removes spacing, so the same number cannot be registered twice in two formats. */
    public static String normalize(String raw) {
        String phone = raw == null ? "" : raw.replaceAll("[\\s\\-()]", "");
        if (!phone.matches("\\+?\\d{7,15}")) {
            throw ApiException.badRequest("Enter a phone number with 7 to 15 digits");
        }
        return phone;
    }
}
