package com.vftech.fluxopro.money.service;

import com.vftech.fluxopro.money.dto.MoneyRecoveredResponse;
import com.vftech.fluxopro.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class MoneyRecoveredServiceIntegrationTest {

    @Autowired
    MoneyRecoveredService service;

    @Autowired
    JdbcClient jdbc;

    @Test
    void wonAfterAnAlertCountsAsRecovered() {
        Fixture f = fixture();
        UUID won = opp(f, "WON", "10000.00", 2);
        alert(f, won, 5);

        MoneyRecoveredResponse r = service.build(f.company, f.owner, true, 30);

        assertThat(r.won().count()).isEqualTo(1);
        assertThat(r.won().amount()).isEqualByComparingTo("10000.00");
        assertThat(r.advanced().count()).isZero();
    }

    @Test
    void openOpportunityThatMovedAfterAnAlertCountsAsAdvanced() {
        Fixture f = fixture();
        UUID moved = opp(f, "PROPOSAL", "4000.00", 2);
        alert(f, moved, 5);

        MoneyRecoveredResponse r = service.build(f.company, f.owner, true, 30);

        assertThat(r.advanced().count()).isEqualTo(1);
        assertThat(r.advanced().amount()).isEqualByComparingTo("4000.00");
        assertThat(r.won().count()).isZero();
    }

    @Test
    void movementBeforeTheAlertDoesNotCount() {
        Fixture f = fixture();
        UUID won = opp(f, "WON", "10000.00", 5);
        alert(f, won, 2);
        assertThat(service.build(f.company, f.owner, true, 30).won().count()).isZero();
    }

    @Test
    void alertOlderThanTheWindowDoesNotCount() {
        Fixture f = fixture();
        UUID won = opp(f, "WON", "10000.00", 2);
        alert(f, won, 60);

        assertThat(service.build(f.company, f.owner, true, 90).won().count()).isZero();
    }

    @Test
    void wonWithoutAnyAlertDoesNotCount() {
        Fixture f = fixture();
        opp(f, "WON", "10000.00", 2);

        assertThat(service.build(f.company, f.owner, true, 30).won().count()).isZero();
    }

    @Test
    void twoAlertsOnTheSameOpportunityCountOnce() {
        Fixture f = fixture();
        UUID won = opp(f, "WON", "10000.00", 1);
        alert(f, won, 10);
        alert(f, won, 4);

        MoneyRecoveredResponse r = service.build(f.company, f.owner, true, 30);

        assertThat(r.won().count()).isEqualTo(1);
        assertThat(r.won().amount()).isEqualByComparingTo("10000.00");
    }

    @Test
    void reportingPeriodFiltersByWhenItMoved() {
        Fixture f = fixture();
        UUID won = opp(f, "WON", "10000.00", 45);
        alert(f, won, 50);

        assertThat(service.build(f.company, f.owner, true, 30).won().count()).isZero();
        assertThat(service.build(f.company, f.owner, true, 90).won().count()).isEqualTo(1);
    }

    @Test
    void sellerSeesOnlyOwnAndOtherCompaniesAreIgnored() {
        Fixture f = fixture();
        UUID seller = newUser(f.company, "SELLER");
        UUID mine = opp(f, f.owner, "WON", "1000.00", 2);
        UUID theirs = opp(f, seller, "WON", "2000.00", 2);
        alert(f, mine, 5);
        alert(f, theirs, 5);
        Fixture other = fixture();
        alert(other, opp(other, "WON", "9000.00", 2), 5);

        assertThat(service.build(f.company, seller, false, 30).won().amount()).isEqualByComparingTo("2000.00");
        assertThat(service.build(f.company, f.owner, true, 30).won().amount()).isEqualByComparingTo("3000.00");
    }

    private record Fixture(UUID company, UUID owner, UUID customer) {
    }

    private Fixture fixture() {
        UUID company = newCompany();
        return new Fixture(company, newUser(company, "OWNER"), newCustomer(company));
    }

    private UUID opp(Fixture f, String status, String amount, int changedDaysAgo) {
        return opp(f, f.owner, status, amount, changedDaysAgo);
    }

    private UUID opp(Fixture f, UUID owner, String status, String amount, int changedDaysAgo) {
        return jdbc.sql("""
                        INSERT INTO opportunity (company_id, customer_id, owner_id, title, status, amount, status_changed_at, last_activity_at)
                        VALUES (:company, :customer, :owner, 'Teste', :status, :amount, now() - make_interval(days => :ago), now() - make_interval(days => :ago))
                        RETURNING id
                        """)
                .param("company", f.company)
                .param("customer", f.customer)
                .param("owner", owner)
                .param("status", status)
                .param("amount", new BigDecimal(amount))
                .param("ago", changedDaysAgo)
                .query(UUID.class).single();
    }

    private void alert(Fixture f, UUID opportunity, int createdDaysAgo) {
        jdbc.sql("""
                        INSERT INTO notification (id, company_id, user_id, type, opportunity_id, stalled_since, created_at)
                        VALUES (gen_random_uuid(), :company, :user, 'STALLED_OPPORTUNITY', :opp, now() - make_interval(days => :ago + 10), now() - make_interval(days => :ago))
                        """)
                .param("company", f.company)
                .param("user", f.owner)
                .param("opp", opportunity)
                .param("ago", createdDaysAgo)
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
