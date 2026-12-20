package com.vftech.fluxopro.notification.service;

import com.vftech.fluxopro.money.dto.MoneyAtRiskResponse;
import com.vftech.fluxopro.money.service.MoneyAtRiskService;
import com.vftech.fluxopro.notification.entity.SentEmail;
import com.vftech.fluxopro.notification.repository.SentEmailRepository;
import com.vftech.fluxopro.today.dto.TodayResponse;
import com.vftech.fluxopro.today.service.TodayService;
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
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DailyDigestMailerTest {

    private static final UUID COMPANY = UUID.randomUUID();
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-04T11:00:00Z"), ZoneOffset.UTC);

    @Mock JavaMailSender mail;
    @Mock UserRepository users;
    @Mock SentEmailRepository sentEmails;
    @Mock TodayService todayService;
    @Mock MoneyAtRiskService money;
    @Mock User user;

    DailyDigestMailer mailer;

    @BeforeEach
    void setUp() {
        mailer = new DailyDigestMailer(mail, users, sentEmails, todayService, money, CLOCK,
                "no-reply@fluxopro.local", "http://localhost:4200");
        when(user.getId()).thenReturn(UUID.randomUUID());
        when(user.getName()).thenReturn("Ana");
        when(user.getEmail()).thenReturn("ana@empresa.com");
        when(user.getRole()).thenReturn(Role.SELLER);
        when(user.isEmailNotifications()).thenReturn(true);
    }

    private TodayResponse.Item item(String customer, String title) {
        TodayResponse.Item item = mock(TodayResponse.Item.class);
        when(item.customerName()).thenReturn(customer);
        when(item.title()).thenReturn(title);
        when(item.nextStepNote()).thenReturn("ligar");
        when(item.amount()).thenReturn(new BigDecimal("1500.00"));
        return item;
    }

    private static MoneyAtRiskResponse noRisk() {
        return new MoneyAtRiskResponse(BigDecimal.ZERO, 0, 0,
                MoneyAtRiskResponse.Reason.empty(),
                MoneyAtRiskResponse.Reason.empty(),
                MoneyAtRiskResponse.Reason.empty());
    }

    @Test
    void sendsDigestWhenThereIsSomethingToDo() {
        TodayResponse.Item overdue = item("Clínica Sol", "Implante");
        TodayResponse response = new TodayResponse(
                LocalDate.of(2026, 12, 4), List.of(overdue), List.of(), List.of());
        when(todayService.build(COMPANY, user.getId(), false)).thenReturn(response);

        MoneyAtRiskResponse risk = new MoneyAtRiskResponse(new BigDecimal("4500.00"), 3, 1,
                new MoneyAtRiskResponse.Reason(1, new BigDecimal("1500.00")),
                new MoneyAtRiskResponse.Reason(1, new BigDecimal("1000.00")),
                new MoneyAtRiskResponse.Reason(1, new BigDecimal("2000.00")));
        when(money.build(COMPANY, user.getId(), false)).thenReturn(risk);

        assertThat(mailer.sendTo(COMPANY, user)).isTrue();

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(sent.capture());
        assertThat(sent.getValue().getSubject()).contains("1 atrasada");
        assertThat(sent.getValue().getText())
                .contains("Clínica Sol")
                .contains("Dinheiro em risco")
                .contains("/hoje");
        verify(sentEmails).save(any(SentEmail.class));
    }

    @Test
    void sendsWhenOnlyMoneyAtRiskExists() {
        TodayResponse empty = new TodayResponse(LocalDate.of(2026, 12, 4), List.of(), List.of(), List.of());
        when(todayService.build(COMPANY, user.getId(), false)).thenReturn(empty);
        MoneyAtRiskResponse risk = new MoneyAtRiskResponse(new BigDecimal("20000.00"), 1, 0,
                new MoneyAtRiskResponse.Reason(1, new BigDecimal("20000.00")),
                MoneyAtRiskResponse.Reason.empty(),
                MoneyAtRiskResponse.Reason.empty());
        when(money.build(COMPANY, user.getId(), false)).thenReturn(risk);

        assertThat(mailer.sendTo(COMPANY, user)).isTrue();

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(sent.capture());
        assertThat(sent.getValue().getSubject()).contains("em risco");
    }

    @Test
    void doesNotSendWhenThereIsNothingToShow() {
        when(todayService.build(COMPANY, user.getId(), false)).thenReturn(
                new TodayResponse(LocalDate.of(2026, 12, 4), List.of(), List.of(), List.of()));
        when(money.build(COMPANY, user.getId(), false)).thenReturn(noRisk());

        assertThat(mailer.sendTo(COMPANY, user)).isFalse();

        verify(mail, never()).send(any(SimpleMailMessage.class));
        verify(sentEmails, never()).save(any());
    }

    @Test
    void doesNotSendTwiceInTheSameDay() {
        when(sentEmails.existsByEventIdAndUserId(any(), any())).thenReturn(true);

        assertThat(mailer.sendTo(COMPANY, user)).isFalse();

        verifyNoInteractions(todayService);
        verifyNoInteractions(money);
        verify(mail, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void eventIdIsStablePerUserAndDay() {
        UUID id = UUID.randomUUID();
        assertThat(DailyDigestMailer.digestEventId(id, LocalDate.of(2026, 12, 4)))
                .isEqualTo(DailyDigestMailer.digestEventId(id, LocalDate.of(2026, 12, 4)))
                .isNotEqualTo(DailyDigestMailer.digestEventId(id, LocalDate.of(2026, 12, 5)));
    }

    private TodayResponse.Item overdueItem(String customer, String title, long days, String seller) {
        TodayResponse.Item item = item(customer, title);
        when(item.daysOverdue()).thenReturn(days);
        when(item.ownerName()).thenReturn(seller);
        return item;
    }

    private String sentText(boolean owner, TodayResponse.Item... items) {
        TodayResponse response = new TodayResponse(
                LocalDate.of(2026, 12, 4), List.of(items), List.of(), List.of());
        when(todayService.build(COMPANY, user.getId(), owner)).thenReturn(response);
        when(money.build(COMPANY, user.getId(), owner)).thenReturn(noRisk());

        assertThat(mailer.sendTo(COMPANY, user)).isTrue();

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(sent.capture());
        return sent.getValue().getText();
    }

    @Test
    void showsDaysOverdueAndHidesSellerFromTheSeller() {
        String text = sentText(false, overdueItem("Clínica Sol", "Implante", 12, "Marina"));

        assertThat(text)
                .contains("(atrasada há 12 dias)")
                .doesNotContain("Marina");
    }

    @Test
    void showsSellerNameToTheOwner() {
        when(user.getRole()).thenReturn(Role.OWNER);

        String text = sentText(true, overdueItem("Clínica Sol", "Implante", 12, "Marina"));

        assertThat(text).contains("· Marina");
    }

    @Test
    void usesSingularForOneDayOverdue() {
        String text = sentText(false, overdueItem("Clínica Sol", "Implante", 1, "Marina"));

        assertThat(text).contains("(atrasada há 1 dia)");
    }

    @Test
    void doesNotSendToUsersWhoTurnedEmailsOff() {
        when(user.isEmailNotifications()).thenReturn(false);

        assertThat(mailer.sendTo(COMPANY, user)).isFalse();

        verifyNoInteractions(todayService);
        verifyNoInteractions(money);
        verify(mail, never()).send(any(SimpleMailMessage.class));
        verify(sentEmails, never()).save(any());
    }
}
