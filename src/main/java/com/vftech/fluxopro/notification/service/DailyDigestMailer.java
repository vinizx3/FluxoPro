package com.vftech.fluxopro.notification.service;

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

    public DailyDigestMailer(JavaMailSender mail, UserRepository users, SentEmailRepository sentEmails, TodayService todayService, Clock clock, @Value("${app.mail.from}") String from, @Value("${app.frontend-url:http://localhost:4200}") String frontendUrl) {
        this.mail = mail;
        this.users = users;
        this.sentEmails = sentEmails;
        this.todayService = todayService;
        this.clock = clock;
        this.from = from;
        this.frontendUrl = frontendUrl;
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
        LocalDate day = LocalDate.now(clock.withZone(ZONE));
        UUID eventId = digestEventId(user.getId(), day);
        if (sentEmails.existsByEventIdAndUserId(eventId, user.getId())) {
            return false;
        }

        TodayResponse today = todayService.build(companyId, user.getId(), user.getRole() == Role.OWNER);
        if (today.overdue().isEmpty() && today.dueToday().isEmpty() && today.withoutNextStep().isEmpty()) {
            return false;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(user.getEmail());
        message.setSubject(subject(today));
        message.setText(body(user, today));
        mail.send(message);
        sentEmails.save(new SentEmail(eventId, user.getId(), Instant.now(clock)));
        return true;
    }

    static UUID digestEventId(UUID userId, LocalDate day) {
        return UUID.nameUUIDFromBytes(("digest:" + userId + ":" + day).getBytes(StandardCharsets.UTF_8));
    }

    private static String subject(TodayResponse today) {
        List<String> parts = new ArrayList<>();
        int overdue = today.overdue().size();
        int due = today.dueToday().size();
        int without = today.withoutNextStep().size();
        if (overdue > 0) parts.add(overdue + (overdue == 1 ? " atrasada" : " atrasadas"));
        if (due > 0) parts.add(due + " para hoje");
        if (without > 0) parts.add(without + " sem próximo passo");
        return "Seu dia no FluxoPro: " + String.join(" · ", parts);
    }

    private String body(User user, TodayResponse today) {
        StringBuilder sb = new StringBuilder("Bom dia, ").append(user.getName()).append("!\n\n");

        BigDecimal atStake = total(today.overdue()).add(total(today.dueToday()));
        if (atStake.signum() > 0) {
            sb.append("Valor das negociações que pedem ação hoje: ").append(money(atStake)).append("\n\n");
        }
        section(sb, "Atrasadas", today.overdue());
        section(sb, "Para hoje", today.dueToday());

        int without = today.withoutNextStep().size();
        if (without > 0) {
            sb.append("Sem próximo passo: ").append(without)
                    .append(" negociação(ões), somando ").append(money(total(today.withoutNextStep())))
                    .append(".\n\n");
        }
        sb.append("Abra sua lista do dia: ").append(frontendUrl).append("/hoje");
        return sb.toString();
    }

    private static void section(StringBuilder sb, String title, List<TodayResponse.Item> items) {
        if (items.isEmpty()) {
            return;
        }
        sb.append(title).append(" (").append(items.size()).append("):\n");
        items.stream().limit(MAX_LISTED).forEach(i -> {
            sb.append("- ").append(i.customerName()).append(" · ").append(i.title());
            if (i.nextStepNote() != null && !i.nextStepNote().isBlank()) {
                sb.append(" · ").append(i.nextStepNote());
            }
            sb.append('\n');
        });
        if (items.size() > MAX_LISTED) {
            sb.append("... e mais ").append(items.size() - MAX_LISTED).append('\n');
        }
        sb.append('\n');
    }

    private static BigDecimal total(List<TodayResponse.Item> items) {
        return items.stream().map(TodayResponse.Item::amount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String money(BigDecimal amount) {
        return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(amount);
    }
}
