package com.vftech.fluxopro.money.service;

import com.vftech.fluxopro.common.security.AuthenticatedUser;
import com.vftech.fluxopro.money.dto.MoneyAtRiskResponse;
import com.vftech.fluxopro.opportunity.entity.OpportunityStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.vftech.fluxopro.money.dto.MoneyAtRiskResponse.Reason;



import java.math.BigDecimal;
import java.sql.Types;
import java.time.*;
import java.util.List;
import java.util.UUID;

@Service
public class MoneyAtRiskService {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    // Each opportunity falls in exactly one bucket, by priority: stalled > overdue > no next step.
    private static final String SQL = """
            SELECT reason, count(*) AS cnt,
                   coalesce(sum(amount), 0) AS total,
                   count(*) FILTER (WHERE amount IS NULL) AS without_amount
            FROM (
                SELECT o.amount,
                       CASE
                           WHEN o.last_activity_at < CAST(:now AS timestamptz) - make_interval(days => c.stalled_after_days)
                               THEN 'STALLED'
                           WHEN o.next_step_at IS NOT NULL AND o.next_step_at < CAST(:today AS date)
                               THEN 'OVERDUE'
                           WHEN o.next_step_at IS NULL
                               THEN 'NO_NEXT_STEP'
                       END AS reason
                FROM opportunity o
                JOIN company c ON c.id = o.company_id
                WHERE o.company_id = :company
                  AND o.archived_at IS NULL
                  AND o.status IN (:open)
                  %s
            ) classified
            WHERE reason IS NOT NULL
            GROUP BY reason
            """;

    private final JdbcClient jdbc;
    private final Clock clock;

    public MoneyAtRiskService(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MoneyAtRiskResponse build(AuthenticatedUser user) {
        return build(user.companyId(), user.id(), user.isOwner());
    }

    @Transactional(readOnly = true)
    public MoneyAtRiskResponse build(UUID companyId, UUID userId, boolean owner) {
        OffsetDateTime now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        List<String> open = OpportunityStatus.openStatuses().stream().map(Enum::name).toList();

        JdbcClient.StatementSpec spec = jdbc.sql(SQL.formatted(owner ? "" : "AND o.owner_id = :owner"))
                .param("now", now)
                .param("today", today, Types.DATE)
                .param("company", companyId)
                .param("open", open);
        if (!owner) {
            spec = spec.param("owner", userId);
        }
        List<Row> rows = spec.query((rs, i) -> new Row(
                rs.getString("reason"), rs.getInt("cnt"),
                rs.getBigDecimal("total"), rs.getInt("without_amount"))).list();

        Reason stalled = reason(rows, "STALLED");
        Reason overdue = reason(rows, "OVERDUE");
        Reason noStep = reason(rows, "NO_NEXT_STEP");
        return new MoneyAtRiskResponse(
                stalled.amount().add(overdue.amount()).add(noStep.amount()),
                stalled.count() + overdue.count() + noStep.count(),
                rows.stream().mapToInt(Row::withoutAmount).sum(),
                stalled, overdue, noStep);
    }

    private static Reason reason(List<Row> rows, String name) {
        return rows.stream().filter(r -> r.reason().equals(name)).findFirst()
                .map(r -> new Reason(r.count(), r.total()))
                .orElse(Reason.empty());
    }

    private record Row(String reason, int count, BigDecimal total, int withoutAmount) {
    }
}
