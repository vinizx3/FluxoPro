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
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;

@Service
public class MonthlyRecoveryMailer {

    private static final Logger log = LoggerFactory.getLogger(MonthlyRecoveryMailer.class);
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    static final int PERIOD_DAYS = 30;

    private final JavaMailSender mail;
    private final UserRepository users;
    private final SentEmailRepository sentEmails;
    private final MoneyRecoveredService recovered;
    private final MoneyAtRiskService moneyAtRisk;
    private final Clock clock;
    private final String from;
    private final String frontendUrl;

    public MonthlyRecoveryMailer(JavaMailSender mail, UserRepository users, SentEmailRepository sentEmails,
                                 MoneyRecoveredService recovered, MoneyAtRiskService moneyAtRisk, Clock clock,
                                 @Value("${app.mail.from}") String from,
                                 @Value("${app.frontend-url:http://localhost:4200}") String frontendUrl) {
        this.mail = mail;
        this.users = users;
        this.sentEmails = sentEmails;
        this.recovered = recovered;
        this.moneyAtRisk = moneyAtRisk;
        this.clock = clock;
        this.from = from;
        this.frontendUrl = frontendUrl;
    }

    public int sendForCompany(UUID companyId) {
        int sent = 0;
        for (User user : users.findByCompanyIdAndActiveTrue(companyId)) {
            if (user.getRole() != Role.OWNER) {
                continue;
            }
            try {
                if (sendTo(companyId, user)) {
                    sent++;
                }
            } catch (RuntimeException e) {
                log.error("Monthly recovery e-mail failed for user {}", user.getId(), e);
            }
        }
        return sent;
    }

    boolean sendTo(UUID companyId, User user) {
        YearMonth month = YearMonth.now(clock.withZone(ZONE));
        UUID eventId = monthlyEventId(user.getId(), month);
        if (sentEmails.existsByEventIdAndUserId(eventId, user.getId())) {
            return false;
        }

        MoneyRecoveredResponse result = recovered.build(companyId, user.getId(), true, PERIOD_DAYS);
        if (result.won().count() == 0) {
            return false;
        }
        MoneyAtRiskResponse risk = moneyAtRisk.build(companyId, user.getId(), true);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(user.getEmail());
        message.setSubject("FluxoPro: " + money(result.won().amount()) + " recuperados nos últimos "
                + PERIOD_DAYS + " dias");
        message.setText(body(user, result, risk));
        mail.send(message);
        sentEmails.save(new SentEmail(eventId, user.getId(), Instant.now(clock)));
        return true;
    }

    static UUID monthlyEventId(UUID userId, YearMonth month) {
        return UUID.nameUUIDFromBytes(("monthly:" + userId + ":" + month).getBytes(StandardCharsets.UTF_8));
    }

    private String body(User user, MoneyRecoveredResponse result, MoneyAtRiskResponse risk) {
        MoneyRecoveredResponse.Bucket won = result.won();
        MoneyRecoveredResponse.Bucket advanced = result.advanced();
        StringBuilder sb = new StringBuilder("Olá, ").append(user.getName()).append("!\n\n");

        sb.append("Nos últimos ").append(PERIOD_DAYS).append(" dias, ");
        if (won.count() == 1) {
            sb.append("1 negociação que o FluxoPro alertou como parada foi ganha");
        } else {
            sb.append(won.count()).append(" negociações que o FluxoPro alertou como paradas foram ganhas");
        }
        sb.append(", somando ").append(money(won.amount())).append(".\n");
        if (won.withoutAmountCount() > 0) {
            sb.append("(").append(won.withoutAmountCount()).append(" sem valor informado)\n");
        }

        if (advanced.count() > 0) {
            sb.append(advanced.count() == 1 ? "Outra negociação mudou" : "Outras " + advanced.count() + " mudaram")
                    .append(" de etapa depois do alerta e ")
                    .append(advanced.count() == 1 ? "segue" : "seguem")
                    .append(" em aberto (").append(money(advanced.amount())).append(").\n");
        }
        sb.append('\n');

        if (risk.totalCount() > 0) {
            sb.append("Dinheiro em risco hoje: ").append(money(risk.totalAmount()))
                    .append(" em ").append(risk.totalCount())
                    .append(risk.totalCount() == 1 ? " negociação" : " negociações").append(".\n\n");
        }

        sb.append("É uma estimativa: conta negociações ganhas até ").append(MoneyRecoveredService.WINDOW_DAYS).append(" dias depois de um alerta e não prova que o alerta foi a causa.\n\n");
        sb.append("Abra o painel: ").append(frontendUrl).append("/painel");
        return sb.toString();
    }

    private static String money(BigDecimal amount) {
        return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(amount);
    }
}
