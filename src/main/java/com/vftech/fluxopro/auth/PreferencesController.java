package com.vftech.fluxopro.auth;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class PreferencesController {

    private final NotificationPreferencesService service;

    public PreferencesController(NotificationPreferencesService service) {
        this.service = service;
    }

    @GetMapping("/me/preferences")
    public NotificationPreferences get(@AuthenticationPrincipal Jwt jwt) {
        return service.get(UUID.fromString(jwt.getSubject()));
    }

    @PutMapping("/me/preferences")
    public NotificationPreferences update(@AuthenticationPrincipal Jwt jwt,
                                          @RequestBody NotificationPreferences body) {
        return service.update(UUID.fromString(jwt.getSubject()), body);
    }
}
