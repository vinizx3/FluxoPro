package com.vftech.fluxopro.auth;

import com.vftech.fluxopro.user.entity.User;
import com.vftech.fluxopro.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class NotificationPreferencesService {

    private final UserRepository users;

    public NotificationPreferencesService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public NotificationPreferences get(UUID userId) {
        return new NotificationPreferences(find(userId).isEmailNotifications());
    }

    @Transactional
    public NotificationPreferences update(UUID userId, NotificationPreferences prefs) {
        User user = find(userId);
        user.setEmailNotifications(prefs.emailNotifications());
        return new NotificationPreferences(user.isEmailNotifications());
    }

    private User find(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
