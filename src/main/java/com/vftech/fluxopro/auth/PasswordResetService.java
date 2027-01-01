package com.vftech.fluxopro.auth;

import com.vftech.fluxopro.notification.service.PasswordResetMailer;
import com.vftech.fluxopro.password.entity.PasswordResetToken;
import com.vftech.fluxopro.password.repository.PasswordResetTokenRepository;
import com.vftech.fluxopro.user.entity.User;
import com.vftech.fluxopro.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.Executor;

@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    static final Duration VALIDITY = Duration.ofMinutes(30);
    private static final Duration MIN_INTERVAL = Duration.ofMinutes(1);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetMailer mailer;
    private final Executor mailExecutor;
    private final Clock clock;

    public PasswordResetService(UserRepository users, PasswordResetTokenRepository tokens, PasswordEncoder passwordEncoder, PasswordResetMailer mailer, @Qualifier("applicationTaskExecutor") Executor mailExecutor, Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.mailExecutor = mailExecutor;
        this.clock = clock;
    }

    @Transactional
    public void requestReset(String email) {
        users.findByEmail(normalize(email)).filter(User::isActive).ifPresent(user -> {
            Instant now = Instant.now(clock);
            if (tokens.existsByUserIdAndCreatedAtAfter(user.getId(), now.minus(MIN_INTERVAL))) {
                return;
            }
            tokens.invalidateOpenTokens(user.getId(), now);
            String rawToken = newToken();
            tokens.save(new PasswordResetToken(user.getId(), hash(rawToken), now.plus(VALIDITY)));
            mailExecutor.execute(() -> send(user, rawToken));
        });
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        Instant now = Instant.now(clock);
        String hash = hash(rawToken);
        if (tokens.consume(hash, now) != 1) {
            throw invalidToken();
        }
        PasswordResetToken token = tokens.findByTokenHash(hash).orElseThrow(PasswordResetService::invalidToken);
        User user = users.findById(token.getUserId()).filter(User::isActive)
                .orElseThrow(PasswordResetService::invalidToken);

        user.changePasswordHash(passwordEncoder.encode(newPassword));
        tokens.invalidateOpenTokens(user.getId(), now);
    }

    private void send(User user, String rawToken) {
        try {
            mailer.send(user.getEmail(), user.getName(), rawToken);
        } catch (RuntimeException e) {
            log.error("Password reset e-mail failed for user {}", user.getId(), e);
        }
    }

    private static ResponseStatusException invalidToken() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired token");
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
