package com.vftech.fluxopro.notification.service;

import com.vftech.fluxopro.money.dto.MoneyAtRiskResponse;
import com.vftech.fluxopro.money.dto.MoneyRecoveredResponse;
import com.vftech.fluxopro.money.service.MoneyAtRiskService;
import com.vftech.fluxopro.money.service.MoneyRecoveredService;
import com.vftech.fluxopro.notification.entity.SentEmail;
import com.vftech.fluxopro.notification.repository.SentEmailRepository;
import com.vftech.fluxopro.user.entity.Role;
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
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MonthlyRecoveryMailerTest {

    private static final UUID COMPANY = UUID.randomUUID();
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-01T11:00:00Z"), ZoneOffset.UTC);

    @Mock
    JavaMailSender mail;
    @Mock
    UserRepository users;
    @Mock
    SentEmailRepository sentEmails;
    @Mock
    MoneyRecoveredService recovered;
    @Mock
    MoneyAtRiskService moneyAtRisk;
    @Mock
    User owner;
    @Mock User seller;

    MonthlyRecoveryMailer mailer;

    @BeforeEach
    void setUp() {
        mailer = new MonthlyRecoveryMailer(mail, users, sentEmails, recovered, moneyAtRisk, CLOCK,
                "no-reply@fluxopro.local", "http://localhost:4200");
        when(owner.getId()).thenReturn(UUID.randomUUID());
        when(owner.getName()).thenReturn("Vinicius");
        when(owner.getEmail()).thenReturn("dono@empresa.com");
        when(owner.getRole()).thenReturn(Role.OWNER);
        when(owner.isEmailNotifications()).thenReturn(true);
        when(seller.getId()).thenReturn(UUID.randomUUID());
        when(seller.getRole()).thenReturn(Role.SELLER);
        when(moneyAtRisk.build(eq(COMPANY), any(), eq(true))).thenReturn(noRisk());
    }

    private static MoneyAtRiskResponse noRisk() {
        return new MoneyAtRiskResponse(BigDecimal.ZERO, 0, 0,
                MoneyAtRiskResponse.Reason.empty(),
                MoneyAtRiskResponse.Reason.empty(),
                MoneyAtRiskResponse.Reason.empty());
    }

    private static MoneyRecoveredResponse.Bucket bucket(int count, String amount) {
        return new MoneyRecoveredResponse.Bucket(count, new BigDecimal(amount), 0);
    }

    private void givenResult(MoneyRecoveredResponse.Bucket won, MoneyRecoveredResponse.Bucket advanced) {
        when(recovered.build(COMPANY, owner.getId(), true, MonthlyRecoveryMailer.PERIOD_DAYS))
                .thenReturn(new MoneyRecoveredResponse(MonthlyRecoveryMailer.PERIOD_DAYS, won, advanced));
    }

    @Test
    void sendsWhenSomethingWasRecovered() {
        givenResult(bucket(2, "191000.00"), bucket(1, "38000.00"));

        assertThat(mailer.sendTo(COMPANY, owner)).isTrue();

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(sent.capture());
        assertThat(sent.getValue().getSubject()).contains("recuperados");
        assertThat(sent.getValue().getText())
                .contains("2 negociações")
                .contains("foram ganhas")
                .contains("Outra negociação mudou")
                .contains("estimativa")
                .contains("/painel");
        verify(sentEmails).save(any(SentEmail.class));
    }

    @Test
    void usesSingularWhenOnlyOneWasWon() {
        givenResult(bucket(1, "10000.00"), bucket(0, "0"));

        assertThat(mailer.sendTo(COMPANY, owner)).isTrue();

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(sent.capture());
        assertThat(sent.getValue().getText())
                .contains("1 negociação que o FluxoPro alertou como parada foi ganha")
                .doesNotContain("Outra negociação");
    }

    @Test
    void doesNotSendWhenNothingWasWon() {
        givenResult(bucket(0, "0"), bucket(3, "50000.00"));

        assertThat(mailer.sendTo(COMPANY, owner)).isFalse();

        verify(mail, never()).send(any(SimpleMailMessage.class));
        verify(sentEmails, never()).save(any());
    }

    @Test
    void doesNotSendTwiceInTheSameMonth() {
        when(sentEmails.existsByEventIdAndUserId(any(), any())).thenReturn(true);

        assertThat(mailer.sendTo(COMPANY, owner)).isFalse();

        verifyNoInteractions(recovered);
        verify(mail, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendsOnlyToOwners() {
        givenResult(bucket(1, "10000.00"), bucket(0, "0"));
        when(users.findByCompanyIdAndActiveTrue(COMPANY)).thenReturn(List.of(owner, seller));
        UUID sellerId = seller.getId();

        assertThat(mailer.sendForCompany(COMPANY)).isEqualTo(1);

        verify(mail, times(1)).send(any(SimpleMailMessage.class));
        verify(recovered, never()).build(eq(COMPANY), eq(sellerId), anyBoolean(), anyInt());
    }

    @Test
    void eventIdIsStablePerUserAndMonth() {
        UUID id = UUID.randomUUID();
        assertThat(MonthlyRecoveryMailer.monthlyEventId(id, YearMonth.of(2026, 12)))
                .isEqualTo(MonthlyRecoveryMailer.monthlyEventId(id, YearMonth.of(2026, 12)))
                .isNotEqualTo(MonthlyRecoveryMailer.monthlyEventId(id, YearMonth.of(2027, 1)));
    }

    @Test
    void doesNotSendToOwnerWhoTurnedEmailsOff() {
        givenResult(bucket(1, "10000.00"), bucket(0, "0"));
        when(owner.isEmailNotifications()).thenReturn(false);

        assertThat(mailer.sendTo(COMPANY, owner)).isFalse();

        verifyNoInteractions(recovered);
        verify(mail, never()).send(any(SimpleMailMessage.class));
    }
}
