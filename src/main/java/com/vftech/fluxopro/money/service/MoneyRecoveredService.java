package com.vftech.fluxopro.money.service;

import com.vftech.fluxopro.common.security.AuthenticatedUser;
import com.vftech.fluxopro.money.dto.MoneyRecoveredResponse;
import com.vftech.fluxopro.opportunity.entity.OpportunityStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.vftech.fluxopro.money.dto.MoneyRecoveredResponse.Bucket;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
public class MoneyRecoveredService {

    public static final int WINDOW_DAYS = 30;

    private static final String SQL = """
            SELECT outcome, count(*) AS cnt,
                   coalesce(sum(amount), 0) AS total,
                   count(*) FILTER (WHERE amount IS NULL) AS without_amount
            FROM (
                SELECT o.amount,
                       CASE WHEN o.status = 'WON' THEN 'WON' ELSE 'ADVANCED' END AS outcome
                FROM opportunity o
                WHERE o.company_id = :company
                  AND o.status_changed_at >= CAST(:since AS timestamptz)
                  AND (o.status = 'WON' OR o.status IN (:open))
                  %s
                  AND EXISTS (
                      SELECT 1 FROM notification n
                      WHERE n.opportunity_id = o.id
                        AND n.company_id = o.company_id
                        AND n.type = 'STALLED_OPPORTUNITY'
                        AND n.created_at <= o.status_changed_at
                        AND o.status_changed_at < n.created_at + make_interval(days => CAST(:window AS int))
                  )
            ) recovered
            GROUP BY outcome
            """;

    private final JdbcClient jdbc;
    private final Clock clock;

    public MoneyRecoveredService(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MoneyRecoveredResponse build(AuthenticatedUser user, int days) {
        return build(user.companyId(), user.id(), user.isOwner(), days);
    }

    @Transactional(readOnly = true)
    public MoneyRecoveredResponse build(UUID companyId, UUID userId, boolean owner, int days) {
        int period = Math.min(365, Math.max(7, days));
        OffsetDateTime since = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).minusDays(period);
        List<String> open = OpportunityStatus.openStatuses().stream().map(Enum::name).toList();

        JdbcClient.StatementSpec spec = jdbc.sql(SQL.formatted(owner ? "" : "AND o.owner_id = :owner"))
                .param("company", companyId)
                .param("since", since)
                .param("open", open)
                .param("window", WINDOW_DAYS);
        if (!owner) {
            spec = spec.param("owner", userId);
        }
        List<Row> rows = spec.query((rs, i) -> new Row(
                rs.getString("outcome"), rs.getInt("cnt"),
                rs.getBigDecimal("total"), rs.getInt("without_amount"))).list();

        return new MoneyRecoveredResponse(period, bucket(rows, "WON"), bucket(rows, "ADVANCED"));
    }

    private static Bucket bucket(List<Row> rows, String outcome) {
        return rows.stream().filter(r -> r.outcome().equals(outcome)).findFirst().map(r -> new Bucket(r.count(), r.total(), r.withoutAmount())).orElse(Bucket.empty());
    }

    private record Row(String outcome, int count, BigDecimal total, int withoutAmount) {
    }
}