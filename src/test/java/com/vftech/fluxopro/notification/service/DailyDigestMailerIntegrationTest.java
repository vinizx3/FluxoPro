package com.vftech.fluxopro.notification.service;

import com.vftech.fluxopro.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.sql.Types;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@IntegrationTest
class DailyDigestMailerIntegrationTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Autowired
    DailyDigestMailer digest;

    @Autowired
    JdbcClient jdbc;

    @MockitoBean
    JavaMailSenderImpl mail;

    @Test
    void eachUserGetsADigestWithOnlyWhatTheyShouldSee() {
        UUID company = newCompany();
        UUID owner = newUser(company, "OWNER");
        UUID seller = newUser(company, "SELLER");
        UUID customer = newCustomer(company);
        newOpportunity(company, customer, owner, "Do dono", "LEAD", TODAY.minusDays(2));
        newOpportunity(company, customer, seller, "Do vendedor", "LEAD", TODAY.minusDays(1));

        int sent = digest.sendForCompany(company);

        assertThat(sent).isEqualTo(2);
        List<SimpleMailMessage> messages = sentMessages(2);
        SimpleMailMessage toSeller = messageTo(messages, emailOf(seller));
        SimpleMailMessage toOwner = messageTo(messages, emailOf(owner));
        assertThat(toSeller.getText()).contains("Do vendedor").doesNotContain("Do dono");
        assertThat(toOwner.getText()).contains("Do dono").contains("Do vendedor");
        assertThat(toSeller.getSubject()).contains("1 atrasada");
        assertThat(toOwner.getSubject()).contains("2 atrasadas");
        assertThat(sentEmailRows(owner, seller)).isEqualTo(2);
    }

    @Test
    void runningTwiceInTheSameDayDoesNotResend() {
        UUID company = newCompany();
        UUID owner = newUser(company, "OWNER");
        UUID customer = newCustomer(company);
        newOpportunity(company, customer, owner, "Atrasada", "LEAD", TODAY.minusDays(1));

        assertThat(digest.sendForCompany(company)).isEqualTo(1);
        assertThat(digest.sendForCompany(company)).isZero();

        verify(mail, times(1)).send(any(SimpleMailMessage.class));
        assertThat(sentEmailRows(owner)).isEqualTo(1);
    }

    @Test
    void sendsNothingWhenThereIsNothingToDo() {
        UUID company = newCompany();
        UUID owner = newUser(company, "OWNER");
        UUID customer = newCustomer(company);
        newOpportunity(company, customer, owner, "Ja ganha", "WON", null);
        newOpportunity(company, customer, owner, "Futura", "NEGOTIATION", TODAY.plusDays(5));

        assertThat(digest.sendForCompany(company)).isZero();

        verify(mail, never()).send(any(SimpleMailMessage.class));
        assertThat(sentEmailRows(owner)).isZero();
    }

    @Test
    void inactiveUsersDoNotReceiveTheDigest() {
        UUID company = newCompany();
        UUID owner = newUser(company, "OWNER");
        UUID seller = newUser(company, "SELLER");
        UUID customer = newCustomer(company);
        newOpportunity(company, customer, owner, "Do dono", "LEAD", TODAY.minusDays(1));
        newOpportunity(company, customer, seller, "Do vendedor", "LEAD", TODAY.minusDays(1));
        jdbc.sql("UPDATE users SET active = false WHERE id = :id").param("id", seller).update();

        assertThat(digest.sendForCompany(company)).isEqualTo(1);

        SimpleMailMessage only = sentMessages(1).get(0);
        assertThat(only.getTo()).containsExactly(emailOf(owner));
    }

    @Test
    void oneRecipientFailingDoesNotStopTheOthers() {
        UUID company = newCompany();
        UUID owner = newUser(company, "OWNER");
        UUID seller = newUser(company, "SELLER");
        UUID customer = newCustomer(company);
        newOpportunity(company, customer, owner, "Do dono", "LEAD", TODAY.minusDays(1));
        newOpportunity(company, customer, seller, "Do vendedor", "LEAD", TODAY.minusDays(1));
        String sellerEmail = emailOf(seller);
        doThrow(new MailSendException("smtp fora do ar"))
                .when(mail)
                .send(ArgumentMatchers.<SimpleMailMessage>argThat(m -> m.getTo()[0].equals(sellerEmail)));

        int sent = digest.sendForCompany(company);

        assertThat(sent).isEqualTo(1);
        assertThat(sentEmailRows(owner)).isEqualTo(1);
        assertThat(sentEmailRows(seller)).isZero();
    }

    private List<SimpleMailMessage> sentMessages(int expected) {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail, times(expected)).send(captor.capture());
        return captor.getAllValues();
    }

    private static SimpleMailMessage messageTo(List<SimpleMailMessage> messages, String email) {
        return messages.stream()
                .filter(m -> m.getTo() != null && m.getTo()[0].equals(email))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Nenhum e-mail para " + email));
    }

    private String emailOf(UUID user) {
        return jdbc.sql("SELECT email FROM users WHERE id = :id").param("id", user)
                .query(String.class).single();
    }

    private long sentEmailRows(UUID... users) {
        return jdbc.sql("SELECT count(*) FROM sent_email WHERE user_id IN (:ids)")
                .param("ids", List.of(users))
                .query(Long.class).single();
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

    private void newOpportunity(UUID company, UUID customer, UUID owner, String title, String status, LocalDate nextStepAt) {
        jdbc.sql("""
                        INSERT INTO opportunity (company_id, customer_id, owner_id, title, status,last_activity_at, next_step_at)
                        VALUES (:company, :customer, :owner, :title, :status, now(), :next)
                        """)
                .param("company", company)
                .param("customer", customer)
                .param("owner", owner)
                .param("title", title)
                .param("status", status)
                .param("next", nextStepAt, Types.DATE)
                .update();
    }
}