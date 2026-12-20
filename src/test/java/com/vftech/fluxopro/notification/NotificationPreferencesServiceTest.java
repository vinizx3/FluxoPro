package com.vftech.fluxopro.notification;

import com.vftech.fluxopro.auth.NotificationPreferences;
import com.vftech.fluxopro.auth.NotificationPreferencesService;
import com.vftech.fluxopro.user.entity.Role;
import com.vftech.fluxopro.user.entity.User;
import com.vftech.fluxopro.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationPreferencesServiceTest {

    @Mock
    UserRepository users;
    @InjectMocks
    NotificationPreferencesService service;

    @Test
    void savesTheChoice() {
        UUID id = UUID.randomUUID();
        User user = new User(null, "Ana", "ana@x.com", "hash", Role.OWNER);
        when(users.findById(id)).thenReturn(Optional.of(user));

        NotificationPreferences result = service.update(id, new NotificationPreferences(false));

        assertThat(result.emailNotifications()).isFalse();
        assertThat(user.isEmailNotifications()).isFalse();
    }
}