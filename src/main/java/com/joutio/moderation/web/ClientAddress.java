package com.joutio.moderation.web;

import jakarta.servlet.http.HttpServletRequest;

/** D'où vient une demande sans compte, derrière le proxy du cluster. */
final class ClientAddress {

    private ClientAddress() {}

    static String of(HttpServletRequest http) {
        String forwarded = http.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? http.getRemoteAddr() : forwarded.split(",")[0].strip();
    }
}
