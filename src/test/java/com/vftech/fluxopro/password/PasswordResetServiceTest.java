package com.vftech.fluxopro.password;

import com.vftech.fluxopro.auth.PasswordResetService;
import com.vftech.fluxopro.notification.service.PasswordResetMailer;
import com.vftech.fluxopro.password.entity.PasswordResetToken;
import com.vftech.fluxopro.password.repository.PasswordResetTokenRepository;
import com.vftech.fluxopro.user.entity.User;
import com.vftech.fluxopro.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PasswordResetServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-13T15:00:00Z");

    @Mock
    UserRepository users;
    @Mock
    PasswordResetTokenRepository tokens;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    PasswordResetMailer mailer;
    @Mock
    User user;

    private final UUID userId = UUID.randomUUID();
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(users, tokens, passwordEncoder, mailer,
                Runnable::run, Clock.fixed(NOW, ZoneOffset.UTC));
        when(user.getId()).thenReturn(userId);
        when(user.getName()).thenReturn("Maria");
        when(user.getEmail()).thenReturn("maria@empresa.com");
        when(user.isActive()).thenReturn(true);
        when(users.findByEmail("maria@empresa.com")).thenReturn(Optional.of(user));
    }

    @Test
    void storesOnlyTheHashAndEmailsTheRawToken() {
        service.requestReset("  Maria@Empresa.com ");

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        ArgumentCaptor<String> rawToken = ArgumentCaptor.forClass(String.class);
        verify(tokens).save(saved.capture());
        verify(mailer).send(eq("maria@empresa.com"), eq("Maria"), rawToken.capture());
        verify(tokens).invalidateOpenTokens(userId, NOW);

        assertThat(saved.getValue().getUserId()).isEqualTo(userId);
        assertThat(saved.getValue().getTokenHash())
                .isEqualTo(PasswordResetService.hash(rawToken.getValue()))
                .isNotEqualTo(rawToken.getValue());
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    void doesNothingWhenTheEmailIsUnknown() {
        when(users.findByEmail("ninguem@empresa.com")).thenReturn(Optional.empty());

        service.requestReset("ninguem@empresa.com");

        verifyNoInteractions(tokens, mailer);
    }

    @Test
    void doesNothingForAnInactiveUser() {
        when(user.isActive()).thenReturn(false);

        service.requestReset("maria@empresa.com");

        verifyNoInteractions(tokens, mailer);
    }

    @Test
    void doesNotFailWhenTheEmailCannotBeSent() {
        doThrow(new RuntimeException("smtp down")).when(mailer).send(any(), any(), any());

        assertThatCode(() -> service.requestReset("maria@empresa.com")).doesNotThrowAnyException();
    }

    @Test
    void resetChangesThePasswordAndClosesOtherTokens() {
        String hash = PasswordResetService.hash("abc");
        when(tokens.consume(hash, NOW)).thenReturn(1);
        when(tokens.findByTokenHash(hash))
                .thenReturn(Optional.of(new PasswordResetToken(userId, hash, NOW.plusSeconds(60))));
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("nova-senha-123")).thenReturn("encoded");

        service.resetPassword("abc", "nova-senha-123");

        verify(user).changePasswordHash("encoded");
        verify(tokens).invalidateOpenTokens(userId, NOW);
    }

    @Test
    void rejectsAnUnknownExpiredOrUsedToken() {
        when(tokens.consume(PasswordResetService.hash("abc"), NOW)).thenReturn(0);

        assertThatThrownBy(() -> service.resetPassword("abc", "nova-senha-123"))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.BAD_REQUEST);

        verify(user, never()).changePasswordHash(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void doesNotSendAnotherEmailWithinAMinute() {
        when(tokens.existsByUserIdAndCreatedAtAfter(userId, NOW.minusSeconds(60))).thenReturn(true);

        service.requestReset("maria@empresa.com");

        verify(tokens, never()).save(any());
        verifyNoInteractions(mailer);
    }
}
