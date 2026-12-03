package com.vftech.fluxopro.money.service;

import com.vftech.fluxopro.money.dto.MoneyAtRiskResponse;
import com.vftech.fluxopro.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.math.BigDecimal;
import java.sql.Types;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class MoneyAtRiskServiceIntegrationTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Autowired
    MoneyAtRiskService service;

    @Autowired
    JdbcClient jdbc;

    @Test
    void classifiesByReasonAndCountsEachOpportunityOnce() {
        UUID company = newCompany();
        UUID owner = newUser(company, "OWNER");
        UUID customer = newCustomer(company);

        opp(company, customer, owner, "LEAD", TODAY.plusDays(1), 10, "1000.00");
        opp(company, customer, owner, "PROPOSAL", TODAY.minusDays(1), 10, "2000.00");
        opp(company, customer, owner, "LEAD", TODAY.minusDays(1), 0, "3000.00");
        opp(company, customer, owner, "LEAD", null, 0, "4000.00");
        opp(company, customer, owner, "LEAD", TODAY.plusDays(3), 0, "5000.00");
        opp(company, customer, owner, "WON", null, 0, "9999.00");

        MoneyAtRiskResponse risk = service.build(company, owner, true);

        assertThat(risk.stalled().count()).isEqualTo(2);
        assertThat(risk.stalled().amount()).isEqualByComparingTo("3000.00");
        assertThat(risk.overdue().count()).isEqualTo(1);
        assertThat(risk.overdue().amount()).isEqualByComparingTo("3000.00");
        assertThat(risk.noNextStep().count()).isEqualTo(1);
        assertThat(risk.noNextStep().amount()).isEqualByComparingTo("4000.00");
        assertThat(risk.totalCount()).isEqualTo(4);
        assertThat(risk.totalAmount()).isEqualByComparingTo("10000.00");
    }

    @Test
    void sellerSeesOnlyOwnMoneyAndOwnerSeesAll() {
        UUID company = newCompany();
        UUID owner = newUser(company, "OWNER");
        UUID seller = newUser(company, "SELLER");
        UUID customer = newCustomer(company);
        opp(company, customer, owner, "LEAD", null, 0, "1000.00");
        opp(company, customer, seller, "LEAD", null, 0, "2000.00");

        assertThat(service.build(company, seller, false).totalAmount()).isEqualByComparingTo("2000.00");
        assertThat(service.build(company, owner, true).totalAmount()).isEqualByComparingTo("3000.00");
    }

    @Test
    void neverCountsAnotherCompany() {
        UUID mine = newCompany();
        UUID myOwner = newUser(mine, "OWNER");
        UUID other = newCompany();
        UUID otherOwner = newUser(other, "OWNER");
        opp(other, newCustomer(other), otherOwner, "LEAD", null, 0, "7000.00");

        MoneyAtRiskResponse risk = service.build(mine, myOwner, true);

        assertThat(risk.totalCount()).isZero();
        assertThat(risk.totalAmount()).isEqualByComparingTo("0");
    }

    @Test
    void opportunityWithoutAmountIsCountedButAddsNothing() {
        UUID company = newCompany();
        UUID owner = newUser(company, "OWNER");
        opp(company, newCustomer(company), owner, "LEAD", null, 0, null);

        MoneyAtRiskResponse risk = service.build(company, owner, true);

        assertThat(risk.totalCount()).isEqualTo(1);
        assertThat(risk.withoutAmountCount()).isEqualTo(1);
        assertThat(risk.totalAmount()).isEqualByComparingTo("0");
    }

    private void opp(UUID company, UUID customer, UUID owner, String status, LocalDate nextStepAt, int daysSinceActivity, String amount) {
        jdbc.sql("""
                        INSERT INTO opportunity (company_id, customer_id, owner_id, title, status, amount,last_activity_at, next_step_at)
                        VALUES (:company, :customer, :owner, 'Teste', :status, :amount,
                                now() - make_interval(days => :ago), :next)
                        """)
                .param("company", company)
                .param("customer", customer)
                .param("owner", owner)
                .param("status", status)
                .param("amount", amount == null ? null : new BigDecimal(amount), Types.NUMERIC)
                .param("ago", daysSinceActivity)
                .param("next", nextStepAt, Types.DATE)
                .update();
    }

    private UUID newCompany() {
        return jdbc.sql("INSERT INTO company (name) VALUES (:name) RETURNING id")
                .param("name", "Empresa " + UUID.randomUUID())
                .query(UUID.class).single();
    }

    private UUID newUser(UUID company, String role) {
        return jdbc.sql("""
                        INSERT INTO users (company_id, name, email, password_hash, role)
                        VALUES (:company, :name, :email, 'not-a-real-hash', :role) RETURNING id
                        """)
                .param("company", company)
                .param("name", role + " de teste")
                .param("email", role.toLowerCase() + "-" + UUID.randomUUID() + "@teste.local")
                .param("role", role)
                .query(UUID.class).single();
    }

    private UUID newCustomer(UUID company) {
        return jdbc.sql("INSERT INTO customer (company_id, name) VALUES (:company, 'Cliente de teste') RETURNING id")
                .param("company", company)
                .query(UUID.class).single();
    }
}
