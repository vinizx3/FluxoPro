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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class DailyDigestMailer {

    private static final Logger log = LoggerFactory.getLogger(DailyDigestMailer.class);
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final int MAX_LISTED = 5;

    private final JavaMailSender mail;
    private final UserRepository users;
    private final SentEmailRepository sentEmails;
    private final TodayService todayService;
    private final Clock clock;
    private final String from;
    private final String frontendUrl;
    private final MoneyAtRiskService moneyAtRisk;

    public DailyDigestMailer(JavaMailSender mail, UserRepository users, SentEmailRepository sentEmails, TodayService todayService, MoneyAtRiskService moneyAtRisk, Clock clock, @Value("${app.mail.from}") String from, @Value("${app.frontend-url:http://localhost:4200}") String frontendUrl) {
        this.mail = mail;
        this.users = users;
        this.sentEmails = sentEmails;
        this.todayService = todayService;
        this.clock = clock;
        this.from = from;
        this.frontendUrl = frontendUrl;
        this.moneyAtRisk = moneyAtRisk;
    }

    public int sendForCompany(UUID companyId) {
        int sent = 0;
        for (User user : users.findByCompanyIdAndActiveTrue(companyId)) {
            try {
                if (sendTo(companyId, user)) {
                    sent++;
                }
            } catch (RuntimeException e) {
                log.error("Daily digest failed for user {}", user.getId(), e);
            }
        }
        return sent;
    }

    boolean sendTo(UUID companyId, User user) {
        if (!user.isEmailNotifications()) {
            return false;
        }
        LocalDate day = LocalDate.now(clock.withZone(ZONE));
        UUID eventId = digestEventId(user.getId(), day);
        if (sentEmails.existsByEventIdAndUserId(eventId, user.getId())) {
            return false;
        }

        boolean owner = user.getRole() == Role.OWNER;
        TodayResponse today = todayService.build(companyId, user.getId(), owner);
        MoneyAtRiskResponse risk = moneyAtRisk.build(companyId, user.getId(), owner);
        boolean nothingToDo = today.overdue().isEmpty() && today.dueToday().isEmpty()
                && today.withoutNextStep().isEmpty();
        if (nothingToDo && risk.totalCount() == 0) {
            return false;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(user.getEmail());
        message.setSubject(subject(today, risk));
        message.setText(body(user, today, risk));
        mail.send(message);
        sentEmails.save(new SentEmail(eventId, user.getId(), Instant.now(clock)));
        return true;
    }

    static UUID digestEventId(UUID userId, LocalDate day) {
        return UUID.nameUUIDFromBytes(("digest:" + userId + ":" + day).getBytes(StandardCharsets.UTF_8));
    }

    private static String subject(TodayResponse today, MoneyAtRiskResponse risk) {
        List<String> parts = new ArrayList<>();
        int overdue = today.overdue().size();
        int due = today.dueToday().size();
        int without = today.withoutNextStep().size();
        if (overdue > 0) parts.add(overdue + (overdue == 1 ? " atrasada" : " atrasadas"));
        if (due > 0) parts.add(due + " para hoje");
        if (without > 0) parts.add(without + " sem próximo passo");
        if (parts.isEmpty()) {
            return "Seu dia no FluxoPro: " + money(risk.totalAmount()) + " em risco";
        }
        return "Seu dia no FluxoPro: " + String.join(" · ", parts);
    }

    private String body(User user, TodayResponse today, MoneyAtRiskResponse risk) {
        boolean showSeller = user.getRole() == Role.OWNER;
        StringBuilder sb = new StringBuilder("Bom dia, ").append(user.getName()).append("!\n\n");

        if (risk.totalCount() > 0) {
            sb.append("Dinheiro em risco: ").append(money(risk.totalAmount()))
                    .append(" em ").append(plural(risk.totalCount(), "negociação", "negociações")).append('\n');
            riskLine(sb, "sem movimento", risk.stalled());
            riskLine(sb, "com ação atrasada", risk.overdue());
            riskLine(sb, "sem próximo passo", risk.noNextStep());
            if (risk.withoutAmountCount() > 0) {
                sb.append("(").append(risk.withoutAmountCount()).append(" sem valor informado)\n");
            }
            sb.append('\n');
        }
        section(sb, "Atrasadas", today.overdue(), true, showSeller);
        section(sb, "Para hoje", today.dueToday(), false, showSeller);
        sb.append("Abra sua lista do dia: ").append(frontendUrl).append("/hoje");
        return sb.toString();
    }


    private static void riskLine(StringBuilder sb, String label, MoneyAtRiskResponse.Reason reason) {
        if (reason.count() > 0) {
            sb.append("- ").append(label).append(": ").append(money(reason.amount()))
                    .append(" (").append(reason.count()).append(")\n");
        }
    }

    private static void section(StringBuilder sb, String title, List<TodayResponse.Item> items, boolean showOverdueDays, boolean showSeller) {
        if (items.isEmpty()) {
            return;
        }
        sb.append(title).append(" (").append(items.size()).append("):\n");
        items.stream().limit(MAX_LISTED).forEach(i -> {
            sb.append("- ").append(i.customerName()).append(" · ").append(i.title());
            if (i.nextStepNote() != null && !i.nextStepNote().isBlank()) {
                sb.append(" · ").append(i.nextStepNote());
            }
            if (showOverdueDays) {
                long days = i.daysOverdue();
                if (days > 0) {
                    sb.append(" (atrasada há ").append(plural(days, "dia", "dias")).append(')');
                }
            }
            if (showSeller && i.ownerName() != null && !i.ownerName().isBlank()) {
                sb.append(" · ").append(i.ownerName());
            }
            sb.append('\n');
        });
        if (items.size() > MAX_LISTED) {
            sb.append("... e mais ").append(items.size() - MAX_LISTED).append('\n');
        }
        sb.append('\n');
    }

    private static String plural(long n, String singular, String plural) {
        return n + " " + (n == 1 ? singular : plural);
    }

    private static String money(BigDecimal amount) {
        return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(amount);
    }
}
